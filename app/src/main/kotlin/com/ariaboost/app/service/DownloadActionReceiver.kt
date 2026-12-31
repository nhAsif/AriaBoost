package com.ariaboost.app.service

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.ariaboost.app.component.system.DownloadNotificationHelper
import com.ariaboost.app.integration.downloadengine.DownloadRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DownloadActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val repo = repositoryProvider?.invoke(appContext) ?: return
        val pendingResult = goAsync()
        scope.launch {
            try {
                when (intent.action) {
                    DownloadNotificationHelper.ACTION_PAUSE_ALL -> repo.pauseAllActive()
                    DownloadNotificationHelper.ACTION_RESUME_ALL -> repo.resumeAllPaused()
                    DownloadNotificationHelper.ACTION_EXIT_APP -> {
                        repo.pauseAllActive()
                        repo.engineManager.saveSessionSafe()
                        appContext.stopService(Intent(appContext, DownloadForegroundService::class.java))
                        DownloadNotificationHelper.cancelProgressNotification(appContext)
                        if (repo.settings.value.closeAppOnExitClick && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            val am = appContext.getSystemService(ActivityManager::class.java)
                            am?.appTasks?.forEach { runCatching { it.finishAndRemoveTask() } }
                        }
                    }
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
