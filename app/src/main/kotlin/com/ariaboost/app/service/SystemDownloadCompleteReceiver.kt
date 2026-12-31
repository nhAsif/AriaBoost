package com.ariaboost.app.service

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ariaboost.app.component.system.SystemDownloadManagerBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SystemDownloadCompleteReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
        val systemId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
        if (systemId <= 0L) return
        val pending = goAsync()
        val repo = DownloadForegroundService.repositoryProvider?.invoke(context.applicationContext)
        if (repo == null) {
            pending.finish()
            return
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val status = SystemDownloadManagerBridge.queryStatus(context.applicationContext, systemId)
                if (status != null) {
                    repo.onSystemDownloadUpdated(
                        systemDownloadId = systemId,
                        succeeded = status.isSuccessful,
                        totalBytes = status.totalBytes.coerceAtLeast(0L),
                        downloadedBytes = status.downloadedBytes.coerceAtLeast(0L),
                        errorMessage = if (status.isFailed) "System download failed (code ${status.reason})" else null,
                    )
                }
            } finally {
                pending.finish()
            }
        }
    }
}
