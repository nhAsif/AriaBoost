package com.ariaboost.app.component.sdk

import kotlinx.serialization.Serializable

@Serializable
enum class SdkPermission(val label: String, val risky: Boolean = false, val warningText: String = "") {
    ADD("Add downloads"),
    VIEW("View downloads"),
    CONTROL("Pause / Resume / Remove"),
    OPEN_FILES("Open completed files"),
    DELETE_FILES(
        label = "Delete files",
        risky = true,
        warningText = "Allows this app to permanently delete downloaded files from storage.",
    ),
    OVERWRITE_FILES(
        label = "Overwrite files",
        risky = true,
        warningText = "Allows this app to overwrite existing files without prompting.",
    ),
    USE_CREDENTIALS(
        label = "Use sign-ins & cookies",
        risky = true,
        warningText = "Allows this app to reuse saved HTTP credentials and cookies.",
    ),
    ALL_DOWNLOADS(
        label = "Access all downloads (vs own only)",
        risky = true,
        warningText = "Allows this app to see and manage downloads created by you or other apps.",
    ),
}

enum class SignatureCheckResult {
    UNKNOWN_NEW_APP,
    MATCHED,
    CHANGED_SIGNATURE,
}

@Serializable
data class SdkAppRecord(
    val packageName: String,
    val appLabel: String = "",
    val sha256Signature: String,
    val enabled: Boolean = false,
    val signatureChanged: Boolean = false,
    val grantedPermissions: Set<SdkPermission> = emptySet(),
    val lastAccessEpochMs: Long = 0L,
)

@Serializable
data class SdkDownloadSummary(
    val id: String,
    val url: String,
    val fileName: String,
    val status: String,
    val completedBytes: Long,
    val totalBytes: Long,
    val speedBytesPerSec: Long,
    val ownerPackage: String = "",
)

data class SdkAuthorizationDecision(
    val allowed: Boolean,
    val reason: String,
    val signatureStatus: SignatureCheckResult,
)

object SdkContract {
    const val ACTION_BIND_DOWNLOADER_SDK = "com.ariaboost.app.action.BIND_DOWNLOADER_SDK"

    const val MSG_ADD_DOWNLOAD = 1
    const val MSG_PAUSE_DOWNLOAD = 2
    const val MSG_RESUME_DOWNLOAD = 3
    const val MSG_REMOVE_DOWNLOAD = 4
    const val MSG_LIST_DOWNLOADS = 5
    const val MSG_OPEN_DOWNLOAD = 6
    const val MSG_REGISTER_LISTENER = 10
    const val MSG_UNREGISTER_LISTENER = 11

    const val MSG_PROGRESS_UPDATE = 100
    const val MSG_RESULT = 101
    const val MSG_ERROR = 102

    const val KEY_URL = "url"
    const val KEY_FILE_NAME = "file_name"
    const val KEY_DOWNLOAD_ID = "download_id"
    const val KEY_DELETE_FILES = "delete_files"
    const val KEY_OVERWRITE = "overwrite"
    const val KEY_USE_CREDENTIALS = "use_credentials"
    const val KEY_STATUS = "status"
    const val KEY_PROGRESS_BYTES = "progress_bytes"
    const val KEY_TOTAL_BYTES = "total_bytes"
    const val KEY_SPEED_BPS = "speed_bps"
    const val KEY_ERROR_MESSAGE = "error_message"
    const val KEY_ITEMS_JSON = "items_json"
    const val KEY_FILE_URI = "file_uri"
}

object SdkPolicyEngine {
    fun evaluateSignature(
        existing: SdkAppRecord?,
        actualSha256: String,
    ): SignatureCheckResult {
        if (existing == null) return SignatureCheckResult.UNKNOWN_NEW_APP
        if (actualSha256.isBlank()) return SignatureCheckResult.CHANGED_SIGNATURE
        return if (existing.sha256Signature.equals(actualSha256, ignoreCase = true)) {
            SignatureCheckResult.MATCHED
        } else {
            SignatureCheckResult.CHANGED_SIGNATURE
        }
    }

    fun authorize(
        masterEnabled: Boolean,
        existing: SdkAppRecord?,
        actualSha256: String,
        requiredPermission: SdkPermission,
    ): SdkAuthorizationDecision {
        if (!masterEnabled) {
            return SdkAuthorizationDecision(
                allowed = false,
                reason = "External SDK access is disabled by user.",
                signatureStatus = evaluateSignature(existing, actualSha256),
            )
        }
        val sigStatus = evaluateSignature(existing, actualSha256)
        if (sigStatus == SignatureCheckResult.UNKNOWN_NEW_APP || existing == null) {
            return SdkAuthorizationDecision(
                allowed = false,
                reason = "App is not authorized. Grant access in AriaBoost SDK settings.",
                signatureStatus = sigStatus,
            )
        }
        if (sigStatus == SignatureCheckResult.CHANGED_SIGNATURE || existing.signatureChanged) {
            return SdkAuthorizationDecision(
                allowed = false,
                reason = "App changed (new signature). Re-authorization required.",
                signatureStatus = SignatureCheckResult.CHANGED_SIGNATURE,
            )
        }
        if (!existing.enabled) {
            return SdkAuthorizationDecision(
                allowed = false,
                reason = "Access is disabled for ${existing.packageName}.",
                signatureStatus = sigStatus,
            )
        }
        if (!existing.grantedPermissions.contains(requiredPermission)) {
            return SdkAuthorizationDecision(
                allowed = false,
                reason = "Missing permission: ${requiredPermission.label}.",
                signatureStatus = sigStatus,
            )
        }
        return SdkAuthorizationDecision(
            allowed = true,
            reason = "Authorized",
            signatureStatus = sigStatus,
        )
    }

    fun canAccessDownload(
        record: SdkAppRecord,
        ownerPackage: String,
    ): Boolean {
        if (record.grantedPermissions.contains(SdkPermission.ALL_DOWNLOADS)) return true
        return ownerPackage.isNotEmpty() && ownerPackage == record.packageName
    }
}
