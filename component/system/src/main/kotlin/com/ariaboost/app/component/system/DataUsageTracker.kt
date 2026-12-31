package com.ariaboost.app.component.system

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DataUsageSnapshot(
    val sessionDownloadedBytes: Long = 0L,
    val sessionUploadedBytes: Long = 0L,
    val totalDownloadedBytes: Long = 0L,
    val totalUploadedBytes: Long = 0L,
)

class DataUsageTracker(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _snapshot = MutableStateFlow(
        DataUsageSnapshot(
            totalDownloadedBytes = prefs.getLong(KEY_TOTAL_DL, 0L),
            totalUploadedBytes = prefs.getLong(KEY_TOTAL_UL, 0L),
        ),
    )
    val snapshot: StateFlow<DataUsageSnapshot> = _snapshot.asStateFlow()

    @Synchronized
    fun record(downloadedDelta: Long, uploadedDelta: Long) {
        val dl = downloadedDelta.coerceAtLeast(0L)
        val ul = uploadedDelta.coerceAtLeast(0L)
        if (dl == 0L && ul == 0L) return
        val current = _snapshot.value
        val next = DataUsageSnapshot(
            sessionDownloadedBytes = current.sessionDownloadedBytes + dl,
            sessionUploadedBytes = current.sessionUploadedBytes + ul,
            totalDownloadedBytes = current.totalDownloadedBytes + dl,
            totalUploadedBytes = current.totalUploadedBytes + ul,
        )
        _snapshot.value = next
        prefs.edit()
            .putLong(KEY_TOTAL_DL, next.totalDownloadedBytes)
            .putLong(KEY_TOTAL_UL, next.totalUploadedBytes)
            .apply()
    }

    @Synchronized
    fun resetSession() {
        val current = _snapshot.value
        _snapshot.value = current.copy(sessionDownloadedBytes = 0L, sessionUploadedBytes = 0L)
    }

    @Synchronized
    fun resetAll() {
        _snapshot.value = DataUsageSnapshot()
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "ariaboost_data_usage"
        private const val KEY_TOTAL_DL = "total_dl_bytes"
        private const val KEY_TOTAL_UL = "total_ul_bytes"
    }
}
