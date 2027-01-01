package com.ariaboost.app.component.userscript

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class Updated(val script: InstalledUserScript) : UpdateCheckResult
    data class EscalationRequired(val pending: PendingScriptUpdate) : UpdateCheckResult
    data class Failed(val error: String) : UpdateCheckResult
}

/**
 * Checks remote @updateURL/@downloadURL for newer userscript versions.
 * Automatically pauses any update that introduces new @connect, @grant,
 * @match, @connect *, or GM_cookie permissions until the user approves it.
 */
object UserScriptUpdater {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun checkForUpdate(
        repository: UserScriptRepository,
        script: InstalledUserScript,
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val url = script.metadata.updateUrl
            .ifBlank { script.metadata.downloadUrl }
            .ifBlank { script.sourceUrl }
        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            return@withContext UpdateCheckResult.UpToDate
        }
        val fetched = runCatching {
            val req = Request.Builder().url(url).header("User-Agent", "AriaBoost/1.0").build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body.string()
            }
        }
        val newSource = fetched.getOrElse {
            return@withContext UpdateCheckResult.Failed(it.message ?: "Update fetch failed")
        }
        val newMeta = UserScriptMetadataParser.parse(newSource)
        if (UserScriptMetadataParser.compareVersions(newMeta.version, script.metadata.version) <= 0) {
            return@withContext UpdateCheckResult.UpToDate
        }
        val escalation = UserScriptPermissionStore.computeEscalationDiff(script.metadata, newMeta)
        if (escalation.hasEscalation) {
            return@withContext UpdateCheckResult.EscalationRequired(
                PendingScriptUpdate(
                    scriptId = script.id,
                    currentVersion = script.metadata.version,
                    newVersion = newMeta.version,
                    newSource = newSource,
                    newMetadata = newMeta,
                    escalation = escalation,
                ),
            )
        }
        val updated = repository.installFromSource(newSource, url)
        UpdateCheckResult.Updated(updated)
    }

    fun approveEscalation(
        repository: UserScriptRepository,
        pending: PendingScriptUpdate,
    ): InstalledUserScript = repository.installFromSource(pending.newSource)
}
