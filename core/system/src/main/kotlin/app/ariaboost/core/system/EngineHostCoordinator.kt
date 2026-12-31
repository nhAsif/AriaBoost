package app.ariaboost.core.system

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.NetworkRequest
import android.os.Build
import androidx.core.content.ContextCompat

object EngineHostCoordinator {
    fun startHost(context: Context, isAppVisible: Boolean, estimatedBytes: Long = 0L) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (!isAppVisible) {
                DownloadNotificationHelper.showPausedBySystemNotification(context)
                return
            }
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            val existing = scheduler.getPendingJob(DownloadTransferJobService.JOB_ID)
            if (existing != null) return
            val networkReq = NetworkRequest.Builder()
                .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            val builder = JobInfo.Builder(
                DownloadTransferJobService.JOB_ID,
                ComponentName(context, DownloadTransferJobService::class.java),
            )
                .setUserInitiated(true)
                .setRequiredNetwork(networkReq)
            if (estimatedBytes > 0L) {
                builder.setEstimatedNetworkBytes(estimatedBytes, JobInfo.NETWORK_BYTES_UNKNOWN.toLong())
            }
            runCatching { scheduler.schedule(builder.build()) }
        } else {
            val intent = Intent(context, DownloadForegroundService::class.java)
            runCatching { ContextCompat.startForegroundService(context, intent) }
        }
    }

    fun stopHost(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val scheduler = context.getSystemService(JobScheduler::class.java)
            scheduler?.cancel(DownloadTransferJobService.JOB_ID)
        } else {
            runCatching {
                context.stopService(Intent(context, DownloadForegroundService::class.java))
            }
        }
        DownloadNotificationHelper.cancelProgressNotification(context)
    }
}
