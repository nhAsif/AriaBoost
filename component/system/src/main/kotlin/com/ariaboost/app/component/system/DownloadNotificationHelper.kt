package com.ariaboost.app.component.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.ariaboost.app.common.utils.DownloadUtils

data class NotificationTaskSummary(
    val id: String,
    val fileName: String,
    val totalBytes: Long,
    val completedBytes: Long,
    val isActive: Boolean,
    val isCopying: Boolean,
    val isQueued: Boolean,
    val isPaused: Boolean,
)

object DownloadNotificationHelper {
    const val CHANNEL_ACTIVE = "downloads_active"
    const val CHANNEL_COMPLETE = "downloads_complete"
    const val NOTIFICATION_ID_PROGRESS = 1001
    const val NOTIFICATION_ID_PAUSED = 1002

    const val ACTION_PAUSE_ALL = "com.ariaboost.app.action.PAUSE_ALL"
    const val ACTION_RESUME_ALL = "com.ariaboost.app.action.RESUME_ALL"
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
        val completeChannel = NotificationChannel(
            CHANNEL_COMPLETE,
            "Completed downloads",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Notifies when a download finishes or stops"
        }
        nm.createNotificationChannels(listOf(activeChannel, completeChannel))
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

    fun buildProgressNotification(
        context: Context,
        tasks: List<NotificationTaskSummary>,
        totalSpeedBytesPerSec: Long,
    ): Notification {
        createChannels(context)
        val active = tasks.filter { it.isActive || it.isCopying }
        val queued = tasks.filter { it.isQueued }
        val paused = tasks.filter { it.isPaused }
        val title = when {
            active.size == 1 -> active.first().fileName
            active.isNotEmpty() -> "${active.size} downloads active"
            queued.isNotEmpty() -> "${queued.size} queued"
            else -> "AriaBoost engine ready"
        }
        val totalBytes = active.sumOf { it.totalBytes }
        val completedBytes = active.sumOf { it.completedBytes }
        val determinate = totalBytes > 0L
        val progressPct = if (determinate) ((completedBytes * 100L) / totalBytes).toInt().coerceIn(0, 100) else 0
        val text = buildString {
            if (active.any { it.isCopying }) {
                append("Copying to selected folder")
            } else if (active.isNotEmpty()) {
                append(DownloadUtils.formatSpeed(totalSpeedBytesPerSec))
                if (determinate) append("  $progressPct%")
            } else if (queued.isNotEmpty()) {
                append("Waiting to start")
            } else {
                append("Paused")
            }
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ACTIVE)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(active.isNotEmpty() || queued.isNotEmpty())
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppPendingIntent(context))
            .setProgress(100, progressPct, !determinate && active.isNotEmpty())

        if (active.isNotEmpty() || queued.isNotEmpty()) {
            receiverPendingIntent(context, ACTION_PAUSE_ALL, 11)?.let {
                builder.addAction(0, "Pause", it)
            }
        } else if (paused.isNotEmpty()) {
            receiverPendingIntent(context, ACTION_RESUME_ALL, 12)?.let {
                builder.addAction(0, "Resume", it)
            }
        }
        return builder.build()
    }

    fun showCompletedNotification(
        context: Context,
        taskId: String,
        fileName: String,
        sizeBytes: Long,
    ) {
        createChannels(context)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val notification = NotificationCompat.Builder(context, CHANNEL_COMPLETE)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Download finished")
            .setContentText("$fileName (${DownloadUtils.formatBytes(sizeBytes)})")
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent(context))
            .build()
        runCatching { nm.notify(taskId.hashCode(), notification) }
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
    ) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val notif = buildProgressNotification(context, tasks, totalSpeedBytesPerSec)
        runCatching { nm.notify(NOTIFICATION_ID_PROGRESS, notif) }
    }

    fun cancelProgressNotification(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIFICATION_ID_PROGRESS)
    }
}
