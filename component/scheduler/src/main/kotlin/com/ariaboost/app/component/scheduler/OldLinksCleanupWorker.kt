package com.ariaboost.app.component.scheduler

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.ariaboost.app.component.downloads.DownloadDatabase
import java.util.concurrent.TimeUnit

class OldLinksCleanupWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val days = inputData.getInt(KEY_DAYS, 0)
        val onlyFinished = inputData.getBoolean(KEY_ONLY_FINISHED, true)
        if (days <= 0) return Result.success()

        val cutoffMs = System.currentTimeMillis() - (days.toLong() * 86_400_000L)
        return runCatching {
            DownloadDatabase.getDao(applicationContext).deleteOlderThan(cutoffMs, onlyFinished)
            Result.success()
        }.getOrElse { Result.retry() }
    }

    companion object {
        private const val WORK_NAME = "ariaboost_old_links_cleanup"
        private const val KEY_DAYS = "days"
        private const val KEY_ONLY_FINISHED = "only_finished"

        fun schedule(context: Context, days: Int, onlyFinished: Boolean) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (days <= 0) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            val data = androidx.work.workDataOf(
                KEY_DAYS to days,
                KEY_ONLY_FINISHED to onlyFinished,
            )
            val request = PeriodicWorkRequestBuilder<OldLinksCleanupWorker>(1, TimeUnit.DAYS)
                .setInputData(data)
                .build()
            wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        }
    }
}
