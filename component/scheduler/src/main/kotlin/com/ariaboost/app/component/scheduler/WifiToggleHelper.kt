package com.ariaboost.app.component.scheduler

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import com.ariaboost.app.component.system.DownloadNotificationHelper

object WifiToggleHelper {
    private const val NOTIFICATION_ID_WIFI_PROMPT = 1090

    /**
     * Attempts to toggle Wi-Fi. On Android 9 and below this calls WifiManager.setWifiEnabled.
     * On Android 10+ programmatic Wi-Fi toggling is restricted, so we show a one-tap notification
     * opening Settings.Panel.ACTION_WIFI instead.
     *
     * @return true if toggled directly, false if user action fallback was triggered.
     */
    @Suppress("DEPRECATION")
    fun setWifiEnabledBestEffort(context: Context, enable: Boolean): Boolean {
        val appContext = context.applicationContext
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val wm = appContext.getSystemService(WifiManager::class.java) ?: return false
            return runCatching { wm.setWifiEnabled(enable) }.getOrDefault(false)
        }
        showWifiSettingsPrompt(appContext, enable)
        return false
    }

    private fun showWifiSettingsPrompt(context: Context, wantEnabled: Boolean) {
        DownloadNotificationHelper.createChannels(context)
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val panelIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        val pending = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_WIFI_PROMPT,
            panelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val actionLabel = if (wantEnabled) "turn on" else "turn off"
        val notification = NotificationCompat.Builder(context, DownloadNotificationHelper.CHANNEL_COMPLETE)
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("Wi-Fi action needed")
            .setContentText("Android 10+ restricts automatic Wi-Fi control. Tap to $actionLabel Wi-Fi.")
            .setAutoCancel(true)
            .setContentIntent(pending)
            .build()
        runCatching { nm.notify(NOTIFICATION_ID_WIFI_PROMPT, notification) }
    }
}
