package com.ariaboost.app.service

import android.app.job.JobParameters
import android.app.job.JobService
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import com.ariaboost.app.component.downloads.DownloadTask
import com.ariaboost.app.component.system.DownloadNotificationHelper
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

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class DownloadTransferJobService : JobService() {
    private val jobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null
    private var powerGuard: PowerGuardManager? = null

    override fun onStartJob(params: JobParameters): Boolean {
        val repo = repositoryProvider?.invoke(applicationContext) ?: return false
        if (powerGuard == null) {
            powerGuard = PowerGuardManager(applicationContext) {
                jobScope.launch { repo.pauseAllActive() }
            }
        }
        val initialSettings = repo.settings.value
        val notif = DownloadNotificationHelper.buildProgressNotification(
            applicationContext,
            repo.tasks.value.map(DownloadTask::toNotificationSummary),
            repo.globalStat.value.downloadSpeedBytesPerSec,
            initialSettings,
        )
        setNotification(
            params,
            DownloadNotificationHelper.NOTIFICATION_ID_PROGRESS,
            notif,
            JOB_END_NOTIFICATION_POLICY_DETACH,
        )
        powerGuard?.updateLocks(
            activeDownloads = true,
            acquireWakeLock = initialSettings.acquireWakeLock,
            acquireWifiLock = initialSettings.acquireWifiLock,
            batteryStopPercent = initialSettings.batteryStopPercent,
        )

        monitorJob?.cancel()
        monitorJob = jobScope.launch {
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
                    if (s.notificationsEnabled &&
                        (!s.suppressProgressWhenScreenOff || DownloadNotificationHelper.isScreenInteractive(applicationContext))
                    ) {
                        val updated = DownloadNotificationHelper.buildProgressNotification(
                            applicationContext,
                            tasks.map(DownloadTask::toNotificationSummary),
                            speed,
                            s,
                        )
                        setNotification(
                            params,
                            DownloadNotificationHelper.NOTIFICATION_ID_PROGRESS,
                            updated,
                            JOB_END_NOTIFICATION_POLICY_DETACH,
                        )
                    }
                    delay(1_500L)
                } else {
                    idleCycles++
                    val maxIdleCycles = if (sawWork) 4 else 8
                    if (idleCycles >= maxIdleCycles) {
                        repo.engineManager.saveSessionSafe()
                        powerGuard?.releaseAll()
                        DownloadNotificationHelper.cancelProgressNotification(applicationContext)
                        jobFinished(params, false)
                        break
                    }
                    delay(1_500L)
                }
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        val repo = repositoryProvider?.invoke(applicationContext)
        powerGuard?.releaseAll()
        monitorJob?.cancel()
        val hasWork = repo?.tasks?.value?.any { it.isInProgress } == true
        jobScope.launch {
            repo?.engineManager?.saveSessionSafe()
        }
        if (hasWork) {
            DownloadNotificationHelper.showPausedBySystemNotification(applicationContext)
        }
        return hasWork
    }

    override fun onDestroy() {
        powerGuard?.releaseAll()
        jobScope.cancel()
        super.onDestroy()
    }

    companion object {
        var repositoryProvider: ((Context) -> DownloadRepository)? = null
    }
}
