package com.ariaboost.app.component.system

import android.app.Service
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import androidx.core.content.ContextCompat

object EngineHostCoordinator {
    const val JOB_ID = 4201

    var foregroundServiceClass: Class<out Service>? = null
    var transferJobServiceClass: Class<out JobService>? = null

    fun startHost(context: Context, isAppVisible: Boolean, estimatedBytes: Long = 0L) {
        val serviceClass = foregroundServiceClass
        if (serviceClass != null && isAppVisible) {
            val intent = Intent(context, serviceClass)
            val started = runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.isSuccess
            if (started) return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val jobService = transferJobServiceClass
            if (jobService != null && isAppVisible) {
                val scheduler = context.getSystemService(JobScheduler::class.java)
                if (scheduler != null && scheduler.getPendingJob(JOB_ID) == null) {
                    val networkReq = NetworkRequest.Builder()
                        .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                        .build()
                    val builder = JobInfo.Builder(JOB_ID, ComponentName(context, jobService))
                        .setUserInitiated(true)
                        .setRequiredNetwork(networkReq)
                    if (estimatedBytes > 0L) {
                        builder.setEstimatedNetworkBytes(estimatedBytes, JobInfo.NETWORK_BYTES_UNKNOWN.toLong())
                    }
                    val scheduled = runCatching {
                        scheduler.schedule(builder.build()) == JobScheduler.RESULT_SUCCESS
                    }.getOrDefault(false)
                    if (scheduled) return
                }
            }
            if (!isAppVisible) {
                DownloadNotificationHelper.showPausedBySystemNotification(context)
            }
            return
        }

        if (serviceClass != null) {
            val intent = Intent(context, serviceClass)
            val started = runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.isSuccess
            if (!started && !isAppVisible) {
                DownloadNotificationHelper.showPausedBySystemNotification(context)
            }
        }
    }

    fun stopHost(context: Context) {
        val serviceClass = foregroundServiceClass
        if (serviceClass != null) {
            runCatching { context.stopService(Intent(context, serviceClass)) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            scheduler?.cancel(JOB_ID)
        }
        DownloadNotificationHelper.cancelProgressNotification(context)
    }
}
