package com.ariaboost.app.component.system

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.settings.VibrationMode

object ClipboardMonitorHelper {
    const val CHANNEL_CLIPBOARD = "ariaboost_clipboard"
    const val NOTIFICATION_ID_CLIPBOARD = 1003
    const val ACTION_CAPTURE_CLIPBOARD = "com.ariaboost.app.action.CAPTURE_CLIPBOARD"

    private val whitespaceRegex = Regex("\\s+")
    private val trailingPunctuation = charArrayOf(',', '.', ';', ')', ']', '>', '"', '\'')

    /**
     * Reads the primary clipboard clip in foreground context and returns the first token
     * whose scheme matches [DownloadUtils.isAllowedScheme], or null if unavailable.
     */
    fun readClipboardUrl(context: Context): String? {
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                ?: return null
            if (!clipboard.hasPrimaryClip()) return null
            val clip = clipboard.primaryClip ?: return null
            if (clip.itemCount <= 0) return null
            val text = clip.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
            if (text.isEmpty()) return null
            extractFirstAllowedUrl(text)
        }.getOrNull()
    }

    private fun extractFirstAllowedUrl(text: String): String? {
        for (rawToken in text.split(whitespaceRegex)) {
            val candidate = rawToken.trim().trimEnd(*trailingPunctuation)
            if (candidate.isNotEmpty() && DownloadUtils.isAllowedScheme(candidate)) {
                return candidate
            }
        }
        return null
    }

    /**
     * Triggers a short haptic pulse based on [mode] and capture [success].
     * Safe no-op if the device has no vibrator or permission is unavailable.
     */
    fun vibrateForCapture(context: Context, mode: VibrationMode, success: Boolean) {
        val shouldVibrate = when (mode) {
            VibrationMode.NONE -> false
            VibrationMode.SUCCESS -> success
            VibrationMode.FAILURE -> !success
            VibrationMode.BOTH -> true
        }
        if (!shouldVibrate) return

        runCatching {
            val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return
            val durationMs = if (success) 45L else 120L
            vibrator.vibrate(
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE),
            )
        }
    }

    fun ensureClipboardChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_CLIPBOARD,
            "Clipboard capture",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Quick tap notification to capture a copied link on Android 10+"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    fun postClipboardTriggerNotification(context: Context, targetActivityClass: Class<*>) {
        ensureClipboardChannel(context)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val intent = Intent(context, targetActivityClass).apply {
            action = ACTION_CAPTURE_CLIPBOARD
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_CLIPBOARD,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_CLIPBOARD)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Capture clipboard link")
            .setContentText("Tap to check clipboard for a download URL")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
        runCatching { nm.notify(NOTIFICATION_ID_CLIPBOARD, notification) }
    }

    fun cancelClipboardTriggerNotification(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.cancel(NOTIFICATION_ID_CLIPBOARD)
    }
}
