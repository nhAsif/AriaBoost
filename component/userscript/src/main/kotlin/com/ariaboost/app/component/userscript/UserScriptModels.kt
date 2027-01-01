package com.ariaboost.app.component.userscript

import kotlinx.serialization.Serializable

@Serializable
enum class UserScriptRunAt(val directive: String) {
    DOCUMENT_START("document-start"),
    DOCUMENT_END("document-end"),
    DOCUMENT_IDLE("document-idle"),
    CONTEXT_MENU("context-menu");

    companion object {
        fun fromDirective(value: String?): UserScriptRunAt = when (value?.trim()?.lowercase()) {
            "document-start" -> DOCUMENT_START
            "document-body", "document-end" -> DOCUMENT_END
            "context-menu" -> CONTEXT_MENU
            else -> DOCUMENT_IDLE
        }
    }
}

@Serializable
data class UserScriptMetadata(
    val name: String = "Unnamed Script",
    val namespace: String = "",
    val version: String = "1.0.0",
    val description: String = "",
    val author: String = "",
    val matches: List<String> = emptyList(),
    val includes: List<String> = emptyList(),
    val excludes: List<String> = emptyList(),
    val grants: List<String> = emptyList(),
    val connects: List<String> = emptyList(),
    val invalidConnects: List<String> = emptyList(),
    val runAt: UserScriptRunAt = UserScriptRunAt.DOCUMENT_IDLE,
    val requires: List<String> = emptyList(),
    val resources: Map<String, String> = emptyMap(),
    val updateUrl: String = "",
    val downloadUrl: String = "",
    val homepageUrl: String = "",
    val iconUrl: String = "",
) {
    val requestsWildcardConnect: Boolean
        get() = connects.any { it == "*" }

    val requestsCookieApi: Boolean
        get() = grants.any { it.equals("GM_cookie", ignoreCase = true) || it.equals("GM.cookie", ignoreCase = true) }

    val hasHighRiskPermissions: Boolean
        get() = requestsWildcardConnect || requestsCookieApi
}

@Serializable
data class InstalledUserScript(
    val id: String,
    val metadata: UserScriptMetadata,
    val enabled: Boolean = true,
    val sourceUrl: String = "",
    val dateAddedMs: Long = System.currentTimeMillis(),
    val dateUpdatedMs: Long = System.currentTimeMillis(),
    val executionCount: Long = 0L,
)

enum class UserScriptSortMode(val label: String) {
    NAME("Name"),
    DATE_ADDED("Date added"),
    DATE_UPDATED("Date updated"),
    EXECUTION_COUNT("Execution count"),
}

@Serializable
enum class PermissionDecision(val label: String) {
    ALLOW_ALWAYS("Allow always"),
    ALLOW_PAGE("Allow on this page"),
    BLOCK("Block"),
}

@Serializable
data class ScriptPermissionEntry(
    val scriptId: String,
    val connectDecisions: Map<String, PermissionDecision> = emptyMap(),
    val hostDecisions: Map<String, PermissionDecision> = emptyMap(),
    val cookieOptIn: Boolean = false,
    val wildcardConnectAccepted: Boolean = false,
)

data class PermissionEscalationDiff(
    val addedConnects: List<String>,
    val addedGrants: List<String>,
    val addedMatches: List<String>,
    val addedCookieGrant: Boolean,
    val addedWildcardConnect: Boolean,
) {
    val hasEscalation: Boolean
        get() = addedConnects.isNotEmpty() ||
            addedGrants.isNotEmpty() ||
            addedMatches.isNotEmpty() ||
            addedCookieGrant ||
            addedWildcardConnect
}

@Serializable
data class UserScriptLogEntry(
    val id: String,
    val scriptId: String,
    val scriptName: String,
    val level: String = "INFO",
    val message: String,
    val url: String = "",
    val timestampMs: Long = System.currentTimeMillis(),
)

data class UserScriptMenuCommand(
    val id: String,
    val scriptId: String,
    val scriptName: String,
    val title: String,
    val accessKey: String = "",
)

data class PendingScriptUpdate(
    val scriptId: String,
    val currentVersion: String,
    val newVersion: String,
    val newSource: String,
    val newMetadata: UserScriptMetadata,
    val escalation: PermissionEscalationDiff,
)
