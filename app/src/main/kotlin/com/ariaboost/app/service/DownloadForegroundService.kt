package com.ariaboost.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.ariaboost.app.component.downloads.DownloadStatus
import com.ariaboost.app.component.downloads.DownloadTask
import com.ariaboost.app.component.system.DownloadNotificationHelper
import com.ariaboost.app.component.system.NotificationTaskSummary
import com.ariaboost.app.component.system.OverlayProgressController
import com.ariaboost.app.component.system.PowerGuardManager
import com.ariaboost.app.integration.downloadengine.DownloadRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class DownloadForegroundService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var powerGuard: PowerGuardManager? = null
    private var overlayController: OverlayProgressController? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        powerGuard = PowerGuardManager(applicationContext) {
            val repo = repositoryProvider?.invoke(applicationContext) ?: return@PowerGuardManager
            serviceScope.launch { repo.pauseAllActive() }
        }
        overlayController = OverlayProgressController(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val repo = repositoryProvider?.invoke(applicationContext)
        val initialSettings = repo?.settings?.value ?: com.ariaboost.app.component.settings.AppSettings()
        val initialTasks = repo?.tasks?.value.orEmpty()
        val initialSpeed = repo?.globalStat?.value?.downloadSpeedBytesPerSec ?: 0L
        val initialNotif = DownloadNotificationHelper.buildProgressNotification(
            this,
            initialTasks.map(DownloadTask::toNotificationSummary),
            initialSpeed,
            initialSettings,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                DownloadNotificationHelper.NOTIFICATION_ID_PROGRESS,
                initialNotif,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(DownloadNotificationHelper.NOTIFICATION_ID_PROGRESS, initialNotif)
        }

        if (repo != null) {
            powerGuard?.updateLocks(
                activeDownloads = true,
                acquireWakeLock = initialSettings.acquireWakeLock,
                acquireWifiLock = initialSettings.acquireWifiLock,
                batteryStopPercent = initialSettings.batteryStopPercent,
            )
        }

        if (monitorJob?.isActive != true && repo != null) {
            monitorJob = serviceScope.launch {
                var idleCycles = 0
                var sawWork = false
                while (isActive) {
                    val tasks = repo.tasks.value
                    val speed = repo.globalStat.value.downloadSpeedBytesPerSec
                    val hasWork = tasks.any { it.isInProgress }
                    val s = repo.settings.value
                    powerGuard?.updateLocks(
                        activeDownloads = hasWork,
                        acquireWakeLock = s.acquireWakeLock,
                        acquireWifiLock = s.acquireWifiLock,
                        batteryStopPercent = s.batteryStopPercent,
                    )
                    if (hasWork) {
                        sawWork = true
                        idleCycles = 0
                        val summaries = tasks.map(DownloadTask::toNotificationSummary)
                        DownloadNotificationHelper.updateProgressNotification(
                            applicationContext,
                            summaries,
                            speed,
                            s,
                        )
                        overlayController?.update(summaries, speed, s)
                        delay(1_500L)
                    } else {
                        overlayController?.hide()
                        idleCycles++
                        val maxIdleCycles = if (sawWork) 4 else 8
                        if (idleCycles >= maxIdleCycles) {
                            repo.engineManager.saveSessionSafe()
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf()
                            break
                        }
                        delay(1_500L)
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        val repo = repositoryProvider?.invoke(applicationContext)
        serviceScope.launch {
            repo?.engineManager?.saveSessionSafe()
            DownloadNotificationHelper.showPausedBySystemNotification(applicationContext)
            stopSelf(startId)
        }
    }

    override fun onDestroy() {
        powerGuard?.releaseAll()
        overlayController?.hide()
        val repo = repositoryProvider?.invoke(applicationContext)
        if (repo != null) {
            CoroutineScope(Dispatchers.IO).launch {
                repo.engineManager.saveSessionSafe()
            }
        }
        monitorJob?.cancel()
        serviceScope.cancel()
        DownloadNotificationHelper.cancelProgressNotification(applicationContext)
        super.onDestroy()
    }

    companion object {
        var repositoryProvider: ((Context) -> DownloadRepository)? = null
    }
}

internal fun DownloadTask.toNotificationSummary(): NotificationTaskSummary = NotificationTaskSummary(
    id = id,
    fileName = fileName,
    totalBytes = totalBytes,
    completedBytes = completedBytes,
    isActive = status == DownloadStatus.ACTIVE,
    isCopying = status == DownloadStatus.COPYING,
    isQueued = status == DownloadStatus.QUEUED,
    isPaused = status == DownloadStatus.PAUSED,
    isComplete = status == DownloadStatus.COMPLETE,
    isError = status == DownloadStatus.ERROR,
    categoryName = category.name,
)
