package com.ariaboost.app.component.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

class PowerGuardManager(
    private val context: Context,
    private val onLowBattery: () -> Unit,
) {
    private val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    private val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager

    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var receiverRegistered = false
    @Volatile
    private var batteryStopPercent: Int = 0

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_BATTERY_CHANGED) return
            val threshold = batteryStopPercent
            if (threshold <= 0) return
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            if (isCharging) return
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val percent = (level * 100) / scale
            if (percent in 0..threshold) {
                onLowBattery()
            }
        }
    }

    fun updateLocks(
        activeDownloads: Boolean,
        acquireWakeLock: Boolean,
        acquireWifiLock: Boolean,
        batteryStopPercent: Int,
    ) {
        this.batteryStopPercent = batteryStopPercent.coerceIn(0, 100)
        if (activeDownloads) {
            if (acquireWakeLock) acquireWake() else releaseWake()
            if (acquireWifiLock) acquireWifi() else releaseWifi()
            registerBatteryReceiver()
        } else {
            releaseAll()
        }
    }

    private fun acquireWake() {
        val lock = wakeLock ?: powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "AriaBoost:DownloadWakeLock",
        ).also {
            it.setReferenceCounted(false)
            wakeLock = it
        }
        if (!lock.isHeld) {
            runCatching { lock.acquire(4 * 60 * 60 * 1000L) }
        }
    }

    private fun releaseWake() {
        wakeLock?.let { if (it.isHeld) runCatching { it.release() } }
    }

    private fun acquireWifi() {
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            WifiManager.WIFI_MODE_FULL_LOW_LATENCY
        } else {
            @Suppress("DEPRECATION")
            WifiManager.WIFI_MODE_FULL_HIGH_PERF
        }
        val lock = wifiLock ?: wifiManager.createWifiLock(mode, "AriaBoost:DownloadWifiLock").also {
            it.setReferenceCounted(false)
            wifiLock = it
        }
        if (!lock.isHeld) {
            runCatching { lock.acquire() }
        }
    }

    private fun releaseWifi() {
        wifiLock?.let { if (it.isHeld) runCatching { it.release() } }
    }

    private fun registerBatteryReceiver() {
        if (receiverRegistered) return
        runCatching {
            context.registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            receiverRegistered = true
        }
    }

    private fun unregisterBatteryReceiver() {
        if (!receiverRegistered) return
        runCatching { context.unregisterReceiver(batteryReceiver) }
        receiverRegistered = false
    }

    fun releaseAll() {
        releaseWake()
        releaseWifi()
        unregisterBatteryReceiver()
    }
}
