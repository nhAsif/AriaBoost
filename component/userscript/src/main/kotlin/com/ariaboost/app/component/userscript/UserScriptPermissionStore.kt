package com.ariaboost.app.component.userscript

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Per-script host and @connect permission store with raw TLD rejection,
 * explicit @connect * / GM_cookie flags, and update permission escalation diff.
 */
class UserScriptPermissionStore(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val _permissions = MutableStateFlow(load())
    val permissions: StateFlow<Map<String, ScriptPermissionEntry>> = _permissions.asStateFlow()

    fun getForScript(scriptId: String): ScriptPermissionEntry =
        _permissions.value[scriptId] ?: ScriptPermissionEntry(scriptId)

    fun setConnectDecision(scriptId: String, host: String, decision: PermissionDecision): Boolean {
        val clean = host.trim().lowercase()
        if (clean != "*" && clean != "self" && clean != "localhost" && !UserScriptMetadataParser.isValidConnectHost(clean)) {
            return false
        }
        val current = getForScript(scriptId)
        val updated = current.copy(
            connectDecisions = current.connectDecisions + (clean to decision),
            wildcardConnectAccepted = if (clean == "*" && decision == PermissionDecision.ALLOW_ALWAYS) true else current.wildcardConnectAccepted,
        )
        put(scriptId, updated)
        return true
    }

    fun setHostDecision(scriptId: String, host: String, decision: PermissionDecision) {
        val clean = host.trim().lowercase()
        val current = getForScript(scriptId)
        put(scriptId, current.copy(hostDecisions = current.hostDecisions + (clean to decision)))
    }

    fun setCookieOptIn(scriptId: String, accepted: Boolean) {
        val current = getForScript(scriptId)
        put(scriptId, current.copy(cookieOptIn = accepted))
    }

    fun isConnectAllowed(
        metadata: UserScriptMetadata,
        scriptId: String,
        targetUrl: String,
        pageHost: String = "",
    ): Boolean {
        val targetHost = targetUrl.substringAfter("://", targetUrl)
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .lowercase()
        if (targetHost.isEmpty()) return false

        val entry = getForScript(scriptId)
        // Explicit user decision overrides metadata
        entry.connectDecisions[targetHost]?.let { return it != PermissionDecision.BLOCK }
        entry.connectDecisions["*"]?.let { if (it == PermissionDecision.BLOCK) return false }

        if (metadata.connects.any { it == "self" } && pageHost.isNotEmpty() && targetHost == pageHost.lowercase()) {
            return true
        }
        if (metadata.connects.any { it == "*" } && entry.wildcardConnectAccepted) {
            return true
        }
        return metadata.connects.any { rule ->
            rule != "*" && UserScriptMetadataParser.isValidConnectHost(rule) &&
                (targetHost == rule || targetHost.endsWith(".$rule"))
        }
    }

    fun canUseCookieApi(scriptId: String, isIncognito: Boolean): Boolean {
        if (isIncognito) return false
        return getForScript(scriptId).cookieOptIn
    }

    fun deleteScript(scriptId: String) {
        val next = _permissions.value - scriptId
        _permissions.value = next
        save(next)
    }

    fun clearAll() {
        _permissions.value = emptyMap()
        file.delete()
    }

    private fun put(scriptId: String, entry: ScriptPermissionEntry) {
        val next = _permissions.value + (scriptId to entry)
        _permissions.value = next
        save(next)
    }

    private fun load(): Map<String, ScriptPermissionEntry> =
        runCatching {
            if (!file.exists()) emptyMap()
            else json.decodeFromString<Map<String, ScriptPermissionEntry>>(file.readText())
        }.getOrDefault(emptyMap())

    private fun save(map: Map<String, ScriptPermissionEntry>) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(map))
        }
    }

    companion object {
        fun computeEscalationDiff(
            oldMeta: UserScriptMetadata,
            newMeta: UserScriptMetadata,
        ): PermissionEscalationDiff {
            val oldConnects = oldMeta.connects.map { it.lowercase() }.toSet()
            val addedConnects = newMeta.connects.filter { it.lowercase() !in oldConnects }

            val oldGrants = oldMeta.grants.map { it.lowercase() }.toSet()
            val addedGrants = newMeta.grants.filter { it.lowercase() !in oldGrants }

            val oldMatches = oldMeta.matches.toSet()
            val addedMatches = newMeta.matches.filter { it !in oldMatches }

            return PermissionEscalationDiff(
                addedConnects = addedConnects,
                addedGrants = addedGrants,
                addedMatches = addedMatches,
                addedCookieGrant = !oldMeta.requestsCookieApi && newMeta.requestsCookieApi,
                addedWildcardConnect = !oldMeta.requestsWildcardConnect && newMeta.requestsWildcardConnect,
            )
        }
    }
}
