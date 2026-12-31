package com.ariaboost.app.component.scheduler

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ariaboost.app.component.downloads.DownloadDatabase
import com.ariaboost.app.component.system.AlertFeedbackHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SchedulerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val action = intent.action ?: return
        val scheduleId = intent.getStringExtra(SchedulerAlarmManager.EXTRA_SCHEDULE_ID) ?: "default"
        val pendingResult = goAsync()

        scope.launch {
            try {
                val dao = DownloadDatabase.getScheduleConfigDao(appContext)
                val config = dao.getConfig(scheduleId) ?: return@launch
                when (action) {
                    Intent.ACTION_BOOT_COMPLETED -> {
                        if (config.enabled) {
                            SchedulerAlarmManager.scheduleNext(appContext, config)
                        }
                    }

                    SchedulerAlarmManager.ACTION_START_SCHEDULE -> {
                        if (!config.enabled) return@launch
                        if (config.switchWifiOnBeforeStart) {
                            WifiToggleHelper.setWifiEnabledBestEffort(appContext, enable = true)
                        }
                        onStartSchedule?.invoke(
                            scheduleId,
                            config.wifiOnly,
                            config.speedLimitKbps,
                            config.customRetryCount,
                            config.silentMode,
                        )
                        val updatedCount = config.eventsFired + 1
                        val now = System.currentTimeMillis()
                        dao.recordTrigger(scheduleId, updatedCount, now, now)
                        val updated = config.copy(eventsFired = updatedCount, lastTriggerEpochMs = now, updatedAt = now)
                        SchedulerAlarmManager.scheduleNext(appContext, updated, now)
                    }

                    SchedulerAlarmManager.ACTION_STOP_SCHEDULE -> {
                        onStopSchedule?.invoke(scheduleId)
                        if (config.enableVibration) {
                            AlertFeedbackHelper.vibrate(appContext, 30L)
                        }
                        if (config.enableSound && config.ringtoneUri.isNotBlank()) {
                            AlertFeedbackHelper.playRingtone(appContext, config.ringtoneUri)
                        }
                        if (config.switchWifiOffAfterStop) {
                            WifiToggleHelper.setWifiEnabledBestEffort(appContext, enable = false)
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

        var onStartSchedule: (
            suspend (
                scheduleId: String,
                wifiOnly: Boolean,
                speedLimitKbps: Int,
                customRetryCount: Int,
                silentMode: Boolean,
            ) -> Unit
        )? = null

        var onStopSchedule: (suspend (scheduleId: String) -> Unit)? = null
    }
}
