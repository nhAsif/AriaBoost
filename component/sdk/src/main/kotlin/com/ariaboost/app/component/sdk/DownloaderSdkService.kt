package com.ariaboost.app.component.sdk

import android.app.Service
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Message
import android.os.Messenger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.concurrent.ConcurrentHashMap

interface DownloaderSdkDelegate {
    fun isMasterEnabled(): Boolean
    fun addDownload(
        callerPackage: String,
        url: String,
        fileName: String,
        overwrite: Boolean,
        useCredentials: Boolean,
    ): Result<String>

    fun pauseDownload(callerPackage: String, id: String, allowAll: Boolean): Boolean
    fun resumeDownload(callerPackage: String, id: String, allowAll: Boolean): Boolean
    fun removeDownload(callerPackage: String, id: String, deleteFiles: Boolean, allowAll: Boolean): Boolean
    fun listDownloads(callerPackage: String, allowAll: Boolean): List<SdkDownloadSummary>
    fun resolveOpenUri(callerPackage: String, id: String, allowAll: Boolean): Uri?
}

class DownloaderSdkService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val listeners = ConcurrentHashMap<String, MutableSet<Messenger>>()
    private val grantedUris = ConcurrentHashMap<String, MutableSet<Uri>>()
    private val json = Json { ignoreUnknownKeys = true }

    private val incomingHandler = object : Handler(Looper.getMainLooper()) {
        override fun handleMessage(msg: Message) {
            val uid = msg.sendingUid
            val callerPkg = packageManager.getPackagesForUid(uid)?.firstOrNull()
            if (callerPkg.isNullOrBlank()) {
                replyError(msg.replyTo, "Unable to identify calling package.")
                return
            }
            handleCommand(callerPkg, msg)
        }
    }

    private val messenger = Messenger(incomingHandler)

    override fun onBind(intent: Intent?): IBinder = messenger.binder

    override fun onCreate() {
        super.onCreate()
        activeInstance = this
    }

    override fun onDestroy() {
        if (activeInstance === this) activeInstance = null
        listeners.clear()
        revokeAllGrantedUris()
        serviceScope.cancel()
        super.onDestroy()
    }

    fun revokeForPackage(packageName: String) {
        listeners.remove(packageName)
        grantedUris.remove(packageName)?.forEach { uri ->
            runCatching {
                revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    fun revokeAll() {
        listeners.clear()
        revokeAllGrantedUris()
    }

    fun dispatchProgress(summary: SdkDownloadSummary) {
        val store = accessStoreProvider?.invoke() ?: return
        val delegate = delegateProvider?.invoke() ?: return
        if (!delegate.isMasterEnabled()) {
            revokeAll()
            return
        }
        val bundle = Bundle().apply {
            putString(SdkContract.KEY_DOWNLOAD_ID, summary.id)
            putString(SdkContract.KEY_FILE_NAME, summary.fileName)
            putString(SdkContract.KEY_STATUS, summary.status)
            putLong(SdkContract.KEY_PROGRESS_BYTES, summary.completedBytes)
            putLong(SdkContract.KEY_TOTAL_BYTES, summary.totalBytes)
            putLong(SdkContract.KEY_SPEED_BPS, summary.speedBytesPerSec)
        }
        listeners.forEach { (pkg, pkgListeners) ->
            val rec = store.getRecord(pkg) ?: return@forEach
            if (!rec.enabled || rec.signatureChanged || !rec.grantedPermissions.contains(SdkPermission.VIEW)) {
                revokeForPackage(pkg)
                return@forEach
            }
            if (!SdkPolicyEngine.canAccessDownload(rec, summary.ownerPackage)) return@forEach
            pkgListeners.toList().forEach { client ->
                val message = Message.obtain(null, SdkContract.MSG_PROGRESS_UPDATE).apply {
                    data = bundle
                }
                val ok = runCatching { client.send(message) }.isSuccess
                if (!ok) pkgListeners.remove(client)
            }
        }
    }

    private fun handleCommand(callerPkg: String, msg: Message) {
        val store = accessStoreProvider?.invoke()
        val delegate = delegateProvider?.invoke()
        if (store == null || delegate == null) {
            replyError(msg.replyTo, "SDK service is not initialized.")
            return
        }

        val requiredPerm = when (msg.what) {
            SdkContract.MSG_ADD_DOWNLOAD -> SdkPermission.ADD
            SdkContract.MSG_PAUSE_DOWNLOAD,
            SdkContract.MSG_RESUME_DOWNLOAD,
            -> SdkPermission.CONTROL
            SdkContract.MSG_REMOVE_DOWNLOAD -> {
                if (msg.data?.getBoolean(SdkContract.KEY_DELETE_FILES, false) == true) {
                    SdkPermission.DELETE_FILES
                } else {
                    SdkPermission.CONTROL
                }
            }
            SdkContract.MSG_LIST_DOWNLOADS,
            SdkContract.MSG_REGISTER_LISTENER,
            -> SdkPermission.VIEW
            SdkContract.MSG_UNREGISTER_LISTENER -> SdkPermission.VIEW
            SdkContract.MSG_OPEN_DOWNLOAD -> SdkPermission.OPEN_FILES
            else -> {
                replyError(msg.replyTo, "Unsupported SDK message: ${msg.what}")
                return
            }
        }

        val sha256 = store.computeSigningSha256(callerPkg)
        val existing = store.getRecord(callerPkg)
        if (existing == null && sha256.isNotBlank()) {
            store.recordAttemptIfUnknown(callerPkg, sha256)
        }

        val decision = SdkPolicyEngine.authorize(
            masterEnabled = delegate.isMasterEnabled(),
            existing = existing,
            actualSha256 = sha256,
            requiredPermission = requiredPerm,
        )
        if (decision.signatureStatus == SignatureCheckResult.CHANGED_SIGNATURE && existing != null) {
            store.flagSignatureChanged(callerPkg)
            revokeForPackage(callerPkg)
        }
        if (!decision.allowed) {
            replyError(msg.replyTo, decision.reason)
            return
        }

        val record = store.getRecord(callerPkg) ?: return
        val allowAll = record.grantedPermissions.contains(SdkPermission.ALL_DOWNLOADS)
        val data = msg.data ?: Bundle()
        val replyTo = msg.replyTo

        serviceScope.launch {
            when (msg.what) {
                SdkContract.MSG_ADD_DOWNLOAD -> {
                    val url = data.getString(SdkContract.KEY_URL).orEmpty()
                    val fileName = data.getString(SdkContract.KEY_FILE_NAME).orEmpty()
                    val overwrite = data.getBoolean(SdkContract.KEY_OVERWRITE, false) &&
                        record.grantedPermissions.contains(SdkPermission.OVERWRITE_FILES)
                    val useCreds = data.getBoolean(SdkContract.KEY_USE_CREDENTIALS, false) &&
                        record.grantedPermissions.contains(SdkPermission.USE_CREDENTIALS)
                    delegate.addDownload(callerPkg, url, fileName, overwrite, useCreds)
                        .onSuccess { id ->
                            replyOk(replyTo, Bundle().apply { putString(SdkContract.KEY_DOWNLOAD_ID, id) })
                        }
                        .onFailure { err ->
                            replyError(replyTo, err.message ?: "Failed to add download")
                        }
                }
                SdkContract.MSG_PAUSE_DOWNLOAD -> {
                    val id = data.getString(SdkContract.KEY_DOWNLOAD_ID).orEmpty()
                    if (delegate.pauseDownload(callerPkg, id, allowAll)) {
                        replyOk(replyTo, Bundle())
                    } else {
                        replyError(replyTo, "Download not found or access denied.")
                    }
                }
                SdkContract.MSG_RESUME_DOWNLOAD -> {
                    val id = data.getString(SdkContract.KEY_DOWNLOAD_ID).orEmpty()
                    if (delegate.resumeDownload(callerPkg, id, allowAll)) {
                        replyOk(replyTo, Bundle())
                    } else {
                        replyError(replyTo, "Download not found or access denied.")
                    }
                }
                SdkContract.MSG_REMOVE_DOWNLOAD -> {
                    val id = data.getString(SdkContract.KEY_DOWNLOAD_ID).orEmpty()
                    val deleteFiles = data.getBoolean(SdkContract.KEY_DELETE_FILES, false) &&
                        record.grantedPermissions.contains(SdkPermission.DELETE_FILES)
                    if (delegate.removeDownload(callerPkg, id, deleteFiles, allowAll)) {
                        replyOk(replyTo, Bundle())
                    } else {
                        replyError(replyTo, "Download not found or access denied.")
                    }
                }
                SdkContract.MSG_LIST_DOWNLOADS -> {
                    val items = delegate.listDownloads(callerPkg, allowAll)
                    replyOk(
                        replyTo,
                        Bundle().apply { putString(SdkContract.KEY_ITEMS_JSON, json.encodeToString(items)) },
                    )
                }
                SdkContract.MSG_OPEN_DOWNLOAD -> {
                    val id = data.getString(SdkContract.KEY_DOWNLOAD_ID).orEmpty()
                    val uri = delegate.resolveOpenUri(callerPkg, id, allowAll)
                    if (uri != null) {
                        runCatching {
                            grantUriPermission(callerPkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            grantedUris.getOrPut(callerPkg) { ConcurrentHashMap.newKeySet() }.add(uri)
                        }
                        replyOk(replyTo, Bundle().apply { putString(SdkContract.KEY_FILE_URI, uri.toString()) })
                    } else {
                        replyError(replyTo, "Completed file not available.")
                    }
                }
                SdkContract.MSG_REGISTER_LISTENER -> {
                    if (replyTo != null) {
                        listeners.getOrPut(callerPkg) { ConcurrentHashMap.newKeySet() }.add(replyTo)
                        replyOk(replyTo, Bundle())
                    }
                }
                SdkContract.MSG_UNREGISTER_LISTENER -> {
                    if (replyTo != null) {
                        listeners[callerPkg]?.remove(replyTo)
                        replyOk(replyTo, Bundle())
                    }
                }
            }
        }
    }

    private fun revokeAllGrantedUris() {
        grantedUris.values.forEach { uris ->
            uris.forEach { uri ->
                runCatching { revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
        }
        grantedUris.clear()
    }

    private fun replyOk(target: Messenger?, payload: Bundle) {
        if (target == null) return
        val msg = Message.obtain(null, SdkContract.MSG_RESULT).apply { data = payload }
        runCatching { target.send(msg) }
    }

    private fun replyError(target: Messenger?, error: String) {
        if (target == null) return
        val msg = Message.obtain(null, SdkContract.MSG_ERROR).apply {
            data = Bundle().apply { putString(SdkContract.KEY_ERROR_MESSAGE, error) }
        }
        runCatching { target.send(msg) }
    }

    companion object {
        @Volatile
        var accessStoreProvider: (() -> SdkAccessStore)? = null

        @Volatile
        var delegateProvider: (() -> DownloaderSdkDelegate)? = null

        @Volatile
        var activeInstance: DownloaderSdkService? = null
    }
}
