package com.ariaboost.app.component.system

import android.app.DownloadManager
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Environment

data class SystemDownloadStatus(
    val systemDownloadId: Long,
    val status: Int,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val localUri: String?,
    val reason: Int,
) {
    val isSuccessful: Boolean get() = status == DownloadManager.STATUS_SUCCESSFUL
    val isFailed: Boolean get() = status == DownloadManager.STATUS_FAILED
}

object SystemDownloadManagerBridge {
    fun isEligible(url: String, isDirectUri: Boolean): Boolean {
        if (!isDirectUri) return false
        val lower = url.trim().lowercase()
        return lower.startsWith("http://") || lower.startsWith("https://")
    }

    fun enqueue(
        context: Context,
        url: String,
        fileName: String,
        userAgent: String = "",
        referer: String = "",
        headers: List<String> = emptyList(),
        wifiOnly: Boolean = false,
    ): Result<Long> = runCatching {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val req = DownloadManager.Request(Uri.parse(url.trim()))
            .setTitle(fileName)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setAllowedOverMetered(!wifiOnly)
            .setAllowedOverRoaming(!wifiOnly)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "AriaBoost/$fileName")

        if (userAgent.isNotBlank()) req.addRequestHeader("User-Agent", userAgent.trim())
        if (referer.isNotBlank()) req.addRequestHeader("Referer", referer.trim())
        headers.forEach { header ->
            val idx = header.indexOf(':')
            if (idx > 0) {
                req.addRequestHeader(header.substring(0, idx).trim(), header.substring(idx + 1).trim())
            }
        }
        dm.enqueue(req)
    }

    fun queryStatus(context: Context, systemDownloadId: Long): SystemDownloadStatus? {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val cursor: Cursor = dm.query(DownloadManager.Query().setFilterById(systemDownloadId)) ?: return null
        cursor.use {
            if (!it.moveToFirst()) return null
            val statusIdx = it.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val totalIdx = it.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val bytesIdx = it.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val uriIdx = it.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
            val reasonIdx = it.getColumnIndex(DownloadManager.COLUMN_REASON)
            return SystemDownloadStatus(
                systemDownloadId = systemDownloadId,
                status = if (statusIdx >= 0) it.getInt(statusIdx) else DownloadManager.STATUS_FAILED,
                totalBytes = if (totalIdx >= 0) it.getLong(totalIdx) else -1L,
                downloadedBytes = if (bytesIdx >= 0) it.getLong(bytesIdx) else 0L,
                localUri = if (uriIdx >= 0) it.getString(uriIdx) else null,
                reason = if (reasonIdx >= 0) it.getInt(reasonIdx) else 0,
            )
        }
    }
}
