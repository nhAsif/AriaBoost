package com.ariaboost.app.component.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.settings.AppSettings

data class NotificationTaskSummary(
    val id: String,
    val fileName: String,
    val totalBytes: Long,
    val completedBytes: Long,
    val isActive: Boolean,
    val isCopying: Boolean,
    val isQueued: Boolean,
    val isPaused: Boolean,
    val isComplete: Boolean = false,
    val isError: Boolean = false,
    val categoryName: String = "OTHER",
)

data class FormattedNotificationContent(
    val title: String,
    val text: String,
    val progressPercent: Int,
    val indeterminate: Boolean,
)

object NotificationSummaryFormatter {
    fun formatCombinedCounts(tasks: List<NotificationTaskSummary>): String {
        val total = tasks.size
        val downloading = tasks.count { it.isActive || it.isCopying }
        val queued = tasks.count { it.isQueued }
        val finished = tasks.count { it.isComplete }
        val paused = tasks.count { it.isPaused }
        val errored = tasks.count { it.isError }
        return "T:$total D:$downloading Q:$queued F:$finished P:$paused E:$errored"
    }

    fun formatProgressContent(
        tasks: List<NotificationTaskSummary>,
        totalSpeedBytesPerSec: Long,
        combineNotifications: Boolean,
        detailedMode: Boolean,
        showFilenameInTitle: Boolean,
        speedUnitBitsPerSecond: Boolean = false,
    ): FormattedNotificationContent {
        val active = tasks.filter { it.isActive || it.isCopying }
        val queued = tasks.filter { it.isQueued }
        val totalBytes = active.sumOf { it.totalBytes }
        val completedBytes = active.sumOf { it.completedBytes }
        val determinate = totalBytes > 0L
        val progressPct = if (determinate) ((completedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
        val speedText = DownloadUtils.formatSpeed(totalSpeedBytesPerSec, speedUnitBitsPerSecond)

        val title = when {
            combineNotifications && showFilenameInTitle && active.size == 1 -> active.first().fileName
            combineNotifications && detailedMode -> formatCombinedCounts(tasks)
            active.size == 1 -> active.first().fileName
            active.isNotEmpty() -> "${active.size} downloads active"
            queued.isNotEmpty() -> "${queued.size} queued"
            else -> "AriaBoost engine ready"
        }

        val text = buildString {
            when {
                active.any { it.isCopying } -> append("Copying to selected folder")
                active.isNotEmpty() -> {
                    append(speedText)
                    if (determinate) append("  $progressPct%")
                    if (combineNotifications && detailedMode && showFilenameInTitle && active.size == 1) {
                        append("  •  ").append(formatCombinedCounts(tasks))
                    }
                }
                queued.isNotEmpty() -> append("Waiting to start")
                else -> append("Paused")
            }
        }

        return FormattedNotificationContent(
            title = title,
            text = text,
            progressPercent = progressPct,
            indeterminate = !determinate && active.isNotEmpty(),
        )
    }
}

object DownloadNotificationHelper {
    const val CHANNEL_ACTIVE = "active_progress"
    const val CHANNEL_COMPLETE = "complete_single"
    const val CHANNEL_COMPLETE_ALL = "complete_all"
    const val CHANNEL_ERROR = "error_alert"
    const val CHANNEL_SILENT_LOCKSCREEN = "silent_lockscreen"

    const val NOTIFICATION_ID_PROGRESS = 1001
    const val NOTIFICATION_ID_PAUSED = 1002
    const val NOTIFICATION_ID_COMPLETE_ALL = 1003

    const val ACTION_PAUSE_ALL = "com.ariaboost.app.action.PAUSE_ALL"
    const val ACTION_RESUME_ALL = "com.ariaboost.app.action.RESUME_ALL"
    const val ACTION_EXIT_APP = "com.ariaboost.app.action.EXIT_APP"
    const val ACTION_OPEN_APP = "com.ariaboost.app.action.OPEN_APP"

    var launchIntentFactory: ((Context) -> Intent)? = null
    var actionReceiverClass: Class<out BroadcastReceiver>? = null

    fun createChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val activeChannel = NotificationChannel(
            CHANNEL_ACTIVE,
            "Active downloads",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows progress for running downloads"
            setShowBadge(false)
        }
        val completeSingleChannel = NotificationChannel(
            CHANNEL_COMPLETE,
            "Completed downloads",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Notifies when a download finishes"
        }
        val completeAllChannel = NotificationChannel(
            CHANNEL_COMPLETE_ALL,
            "All downloads completed",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Notifies when all downloads finish"
        }
        val errorChannel = NotificationChannel(
            CHANNEL_ERROR,
            "Download errors",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Alerts when a download fails"
        }
        val silentLockChannel = NotificationChannel(
            CHANNEL_SILENT_LOCKSCREEN,
            "Silent lock-screen progress",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Shows download status silently on the lock screen"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannels(
            listOf(
                activeChannel,
                completeSingleChannel,
                completeAllChannel,
                errorChannel,
                silentLockChannel,
            ),
        )
    }

    private fun openAppPendingIntent(context: Context): PendingIntent {
        val intent = launchIntentFactory?.invoke(context)
            ?: context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(ACTION_OPEN_APP).setPackage(context.packageName)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun receiverPendingIntent(context: Context, action: String, reqCode: Int): PendingIntent? {
        val receiver = actionReceiverClass ?: return null
        val intent = Intent(context, receiver).setAction(action)
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun isScreenInteractive(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return true
        return pm.isInteractive
    }

    fun isTaskMuted(settings: AppSettings, taskId: String, categoryName: String): Boolean {
        if (taskId in settings.mutedTaskIds()) return true
        if (categoryName.uppercase() in settings.mutedCategories()) return true
        return false
    }

    private fun resolveChannelAndVisibility(settings: AppSettings, defaultChannel: String): Pair<String, Int> {
        return when {
            settings.hideNotificationsLockScreen -> defaultChannel to NotificationCompat.VISIBILITY_SECRET
            settings.showNotificationsLockScreenSilently -> CHANNEL_SILENT_LOCKSCREEN to NotificationCompat.VISIBILITY_PUBLIC
            else -> defaultChannel to NotificationCompat.VISIBILITY_PRIVATE
        }
    }

    fun buildProgressNotification(
        context: Context,
        tasks: List<NotificationTaskSummary>,
        totalSpeedBytesPerSec: Long,
        settings: AppSettings = AppSettings(),
    ): Notification {
        createChannels(context)
        val visibleTasks = tasks.filterNot { isTaskMuted(settings, it.id, it.categoryName) }
        val active = visibleTasks.filter { it.isActive || it.isCopying }
        val queued = visibleTasks.filter { it.isQueued }
        val paused = visibleTasks.filter { it.isPaused }

        val content = NotificationSummaryFormatter.formatProgressContent(
            tasks = visibleTasks,
            totalSpeedBytesPerSec = totalSpeedBytesPerSec,
            combineNotifications = settings.combineNotifications,
            detailedMode = settings.combineNotificationsDetailed,
            showFilenameInTitle = settings.combineNotificationsShowFilename,
            speedUnitBitsPerSecond = settings.speedUnitBitsPerSecond,
        )

        val (channelId, visibility) = resolveChannelAndVisibility(settings, CHANNEL_ACTIVE)

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(content.title)
            .setContentText(content.text)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(active.isNotEmpty() || queued.isNotEmpty())
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setVisibility(visibility)
            .setSilent(settings.showNotificationsLockScreenSilently)
            .setContentIntent(openAppPendingIntent(context))

        if (settings.showProgressBarInNotification) {
            builder.setProgress(100, content.progressPercent, content.indeterminate)
        } else {
            builder.setProgress(0, 0, false)
        }

        if (settings.showActionButtonsInNotification) {
            if (active.isNotEmpty() || queued.isNotEmpty()) {
                receiverPendingIntent(context, ACTION_PAUSE_ALL, 11)?.let {
                    builder.addAction(0, "Pause", it)
                }
            } else if (paused.isNotEmpty()) {
                receiverPendingIntent(context, ACTION_RESUME_ALL, 12)?.let {
                    builder.addAction(0, "Resume", it)
                }
            }
            receiverPendingIntent(context, ACTION_EXIT_APP, 13)?.let {
                builder.addAction(0, "Exit", it)
            }
        }
        return builder.build()
    }

    fun showCompletedNotification(
        context: Context,
        taskId: String,
        fileName: String,
        sizeBytes: Long,
        settings: AppSettings = AppSettings(),
        categoryName: String = "OTHER",
    ) {
        if (!settings.notificationsEnabled) return
        if (settings.autoClearNotifications) return
        if (isTaskMuted(settings, taskId, categoryName)) return
        createChannels(context)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val (channelId, visibility) = resolveChannelAndVisibility(settings, CHANNEL_COMPLETE)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Download finished")
            .setContentText("$fileName (${DownloadUtils.formatBytes(sizeBytes)})")
            .setAutoCancel(true)
            .setVisibility(visibility)
            .setSilent(settings.showNotificationsLockScreenSilently)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        runCatching { nm.notify(taskId.hashCode(), notification) }
    }

    fun showAllCompletedNotification(
        context: Context,
        completedCount: Int,
        settings: AppSettings = AppSettings(),
    ) {
        if (!settings.notificationsEnabled) return
        if (settings.autoClearNotifications) return
        createChannels(context)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val (channelId, visibility) = resolveChannelAndVisibility(settings, CHANNEL_COMPLETE_ALL)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("All downloads completed")
            .setContentText("$completedCount download(s) finished")
            .setAutoCancel(true)
            .setVisibility(visibility)
            .setSilent(settings.showNotificationsLockScreenSilently)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        runCatching { nm.notify(NOTIFICATION_ID_COMPLETE_ALL, notification) }
    }

    fun showErrorNotification(
        context: Context,
        taskId: String,
        fileName: String,
        message: String,
        settings: AppSettings = AppSettings(),
        categoryName: String = "OTHER",
    ) {
        if (!settings.notificationsEnabled) return
        if (isTaskMuted(settings, taskId, categoryName)) return
        createChannels(context)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val (channelId, visibility) = resolveChannelAndVisibility(settings, CHANNEL_ERROR)
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Download failed")
            .setContentText("$fileName: $message")
            .setAutoCancel(true)
            .setVisibility(visibility)
            .setSilent(settings.showNotificationsLockScreenSilently)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        runCatching { nm.notify("err_$taskId".hashCode(), notification) }
    }

    fun showPausedBySystemNotification(context: Context) {
        createChannels(context)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val notification = NotificationCompat.Builder(context, CHANNEL_COMPLETE)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Downloads paused")
            .setContentText("Tap to open AriaBoost and resume.")
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        runCatching { nm.notify(NOTIFICATION_ID_PAUSED, notification) }
    }

    fun updateProgressNotification(
        context: Context,
        tasks: List<NotificationTaskSummary>,
        totalSpeedBytesPerSec: Long,
        settings: AppSettings = AppSettings(),
    ) {
        if (!settings.notificationsEnabled) {
            cancelProgressNotification(context)
            return
        }
        if (settings.suppressProgressWhenScreenOff && !isScreenInteractive(context)) {
            return
        }
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val notif = buildProgressNotification(context, tasks, totalSpeedBytesPerSec, settings)
        runCatching { nm.notify(NOTIFICATION_ID_PROGRESS, notif) }
    }

    fun cancelProgressNotification(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIFICATION_ID_PROGRESS)
    }

    fun cancelAllNotifications(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancelAll()
    }
}
