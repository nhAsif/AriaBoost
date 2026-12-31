package com.ariaboost.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ariaboost.app.component.system.DownloadNotificationHelper
import com.ariaboost.app.integration.downloadengine.DownloadRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DownloadActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val repo = repositoryProvider?.invoke(context.applicationContext) ?: return
        val pendingResult = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    DownloadNotificationHelper.ACTION_PAUSE_ALL -> repo.pauseAllActive()
                    DownloadNotificationHelper.ACTION_RESUME_ALL -> repo.resumeAllPaused()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        var repositoryProvider: ((Context) -> DownloadRepository)? = null
    }
}
