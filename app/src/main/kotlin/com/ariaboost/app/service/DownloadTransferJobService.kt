package com.ariaboost.app.service

import android.app.job.JobParameters
import android.app.job.JobService
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import com.ariaboost.app.component.downloads.DownloadTask
import com.ariaboost.app.component.system.DownloadNotificationHelper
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

    override fun onStartJob(params: JobParameters): Boolean {
        val repo = repositoryProvider?.invoke(applicationContext) ?: return false
        val notif = DownloadNotificationHelper.buildProgressNotification(
            applicationContext,
            repo.tasks.value.map(DownloadTask::toNotificationSummary),
            repo.globalStat.value.downloadSpeedBytesPerSec,
        )
        setNotification(
            params,
            DownloadNotificationHelper.NOTIFICATION_ID_PROGRESS,
            notif,
            JOB_END_NOTIFICATION_POLICY_DETACH,
        )

        monitorJob?.cancel()
        monitorJob = jobScope.launch {
            var idleCycles = 0
            while (isActive) {
                val tasks = repo.tasks.value
                val speed = repo.globalStat.value.downloadSpeedBytesPerSec
                val hasWork = tasks.any { it.isInProgress }
                if (hasWork) {
                    idleCycles = 0
                    val updated = DownloadNotificationHelper.buildProgressNotification(
                        applicationContext,
                        tasks.map(DownloadTask::toNotificationSummary),
                        speed,
                    )
                    setNotification(
                        params,
                        DownloadNotificationHelper.NOTIFICATION_ID_PROGRESS,
                        updated,
                        JOB_END_NOTIFICATION_POLICY_DETACH,
                    )
                } else {
                    idleCycles++
                    if (idleCycles >= 2) {
                        repo.engineManager.saveSessionSafe()
                        DownloadNotificationHelper.cancelProgressNotification(applicationContext)
                        jobFinished(params, false)
                        break
                    }
                }
                delay(3_000L)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        val repo = repositoryProvider?.invoke(applicationContext)
        monitorJob?.cancel()
        jobScope.launch {
            repo?.engineManager?.saveSessionSafe()
        }
        if (repo?.tasks?.value?.any { it.isInProgress } == true) {
            DownloadNotificationHelper.showPausedBySystemNotification(applicationContext)
        }
        return false
    }

    override fun onDestroy() {
        jobScope.cancel()
        super.onDestroy()
    }

    companion object {
        var repositoryProvider: ((Context) -> DownloadRepository)? = null
    }
}
