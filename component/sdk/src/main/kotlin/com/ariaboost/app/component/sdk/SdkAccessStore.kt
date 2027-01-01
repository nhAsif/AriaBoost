package com.ariaboost.app.component.sdk

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest

class SdkAccessStore(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    private val _records = MutableStateFlow(loadRecords())
    val records: StateFlow<List<SdkAppRecord>> = _records.asStateFlow()

    var onAppRevoked: ((String) -> Unit)? = null

    fun getRecord(packageName: String): SdkAppRecord? =
        _records.value.firstOrNull { it.packageName == packageName }

    fun upsertRecord(record: SdkAppRecord) {
        val next = _records.value
            .filterNot { it.packageName == record.packageName }
            .plus(record)
            .sortedBy { it.appLabel.ifBlank { it.packageName }.lowercase() }
        saveRecords(next)
        if (!record.enabled || record.signatureChanged) {
            onAppRevoked?.invoke(record.packageName)
        }
    }

    fun setPermission(packageName: String, permission: SdkPermission, granted: Boolean) {
        val current = getRecord(packageName) ?: return
        val nextPerms = if (granted) {
            current.grantedPermissions + permission
        } else {
            current.grantedPermissions - permission
        }
        upsertRecord(current.copy(grantedPermissions = nextPerms))
        if (!granted) {
            onAppRevoked?.invoke(packageName)
        }
    }

    fun setAppEnabled(packageName: String, enabled: Boolean) {
        val current = getRecord(packageName) ?: return
        upsertRecord(current.copy(enabled = enabled))
        if (!enabled) {
            onAppRevoked?.invoke(packageName)
        }
    }

    fun flagSignatureChanged(packageName: String) {
        val current = getRecord(packageName) ?: return
        if (current.signatureChanged) return
        upsertRecord(
            current.copy(
                enabled = false,
                signatureChanged = true,
                grantedPermissions = emptySet(),
            ),
        )
        onAppRevoked?.invoke(packageName)
    }

    fun reauthorizeSignature(packageName: String, newSha256: String) {
        val current = getRecord(packageName) ?: return
        upsertRecord(
            current.copy(
                sha256Signature = newSha256,
                signatureChanged = false,
                enabled = true,
            ),
        )
    }

    fun removeRecord(packageName: String) {
        val next = _records.value.filterNot { it.packageName == packageName }
        saveRecords(next)
        onAppRevoked?.invoke(packageName)
    }

    fun recordAttemptIfUnknown(packageName: String, sha256: String) {
        if (getRecord(packageName) != null) return
        val label = runCatching {
            val ai = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(packageName)
        upsertRecord(
            SdkAppRecord(
                packageName = packageName,
                appLabel = label,
                sha256Signature = sha256,
                enabled = false,
                grantedPermissions = emptySet(),
                lastAccessEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    fun computeSigningSha256(packageName: String): String {
        return runCatching {
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES,
                )
                val signingInfo = info.signingInfo ?: return@runCatching ""
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners
                } else {
                    signingInfo.signingCertificateHistory
                }
            } else {
                @Suppress("DEPRECATION")
                val info = context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNATURES,
                )
                @Suppress("DEPRECATION")
                info.signatures
            }
            val certBytes = signatures?.firstOrNull()?.toByteArray() ?: return@runCatching ""
            val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        }.getOrDefault("")
    }

    private fun loadRecords(): List<SdkAppRecord> {
        val raw = prefs.getString(KEY_RECORDS_JSON, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<SdkAppRecord>>(raw) }.getOrDefault(emptyList())
    }

    private fun saveRecords(list: List<SdkAppRecord>) {
        _records.value = list
        val encoded = runCatching { json.encodeToString(list) }.getOrDefault("[]")
        prefs.edit().putString(KEY_RECORDS_JSON, encoded).apply()
    }

    companion object {
        private const val PREFS_NAME = "ariaboost_sdk_access"
        private const val KEY_RECORDS_JSON = "records_json"
    }
}
