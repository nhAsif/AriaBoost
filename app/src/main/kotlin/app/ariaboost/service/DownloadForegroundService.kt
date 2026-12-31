package app.ariaboost.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import app.ariaboost.component.downloads.DownloadStatus
import app.ariaboost.component.downloads.DownloadTask
import app.ariaboost.component.system.DownloadNotificationHelper
import app.ariaboost.component.system.NotificationTaskSummary
import app.ariaboost.integration.downloadengine.DownloadRepository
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

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val repo = repositoryProvider?.invoke(applicationContext)
        val initialNotif = DownloadNotificationHelper.buildProgressNotification(
            this,
            repo?.tasks?.value.orEmpty().map(DownloadTask::toNotificationSummary),
            repo?.globalStat?.value?.downloadSpeedBytesPerSec ?: 0L,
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

        if (monitorJob == null && repo != null) {
            monitorJob = serviceScope.launch {
                var idleCycles = 0
                while (isActive) {
                    val tasks = repo.tasks.value
                    val speed = repo.globalStat.value.downloadSpeedBytesPerSec
                    val hasWork = tasks.any { it.isInProgress }
                    if (hasWork) {
                        idleCycles = 0
                        DownloadNotificationHelper.updateProgressNotification(
                            applicationContext,
                            tasks.map(DownloadTask::toNotificationSummary),
                            speed,
                        )
                    } else {
                        idleCycles++
                        if (idleCycles >= 3) {
                            repo.engineManager.saveSessionSafe()
                            stopSelf()
                            break
                        }
                    }
                    delay(3_000L)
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
)
