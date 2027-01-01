package com.ariaboost.app.boot

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ariaboost.app.AriaBoostApp
import com.ariaboost.app.component.downloads.DownloadStatus
import com.ariaboost.app.component.scheduler.SchedulerAlarmManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != ACTION_QUICKBOOT_POWERON) {
            return
        }
        val app = context.applicationContext as? AriaBoostApp ?: return
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val config = runCatching {
                    app.container.scheduleConfigDao.observeConfig().firstOrNull()
                }.getOrNull()
                if (config != null) {
                    runCatching { SchedulerAlarmManager.scheduleNext(context, config) }
                }
                val hasActive = app.repository.tasks.value.any { it.status == DownloadStatus.ACTIVE }
                if (hasActive) {
                    runCatching { app.repository.resumeAllPaused() }
                }
            } catch (_: Throwable) {
                // Swallow background start restrictions on modern Android safely.
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
    }
}
