package com.ariaboost.app.component.downloads

import kotlinx.serialization.Serializable

enum class DownloadStatus {
    QUEUED,
    ACTIVE,
    PAUSED,
    COPYING,
    COMPLETE,
    ERROR,
}

enum class DownloadKind {
    URI,
    MAGNET,
    TORRENT,
    METALINK,
}

enum class DownloadCategory(val label: String, val folderName: String) {
    ALL("All", ""),
    VIDEO("Video", "Video"),
    AUDIO("Audio", "Music"),
    IMAGES("Images", "Pictures"),
    DOCUMENTS("Documents", "Documents"),
    ARCHIVES("Archives", "Compressed"),
    APPS("Apps", "Programs"),
    TORRENTS("Torrents", "Torrents"),
    SUBTITLES("Subtitles", "Subtitles"),
    OTHER("Other", "Others"),
}

enum class EngineType {
    ARIA2,
    OKHTTP,
    SYSTEM,
}

enum class FilterTab(val label: String) {
    ALL("All"),
    DOWNLOADING("Downloading"),
    FINISHED("Finished"),
    ERROR("Error"),
    SCHEDULED("Scheduled"),
}

enum class TimeFilter(val label: String) {
    ALL("Any time"),
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    THIS_WEEK("This week"),
    THIS_MONTH("This month"),
}

enum class SortOrder(val label: String) {
    DATE_DESC("Date (newest)"),
    DATE_ASC("Date (oldest)"),
    NAME_ASC("Name (A-Z)"),
    NAME_DESC("Name (Z-A)"),
    SIZE_DESC("Size (largest)"),
    SIZE_ASC("Size (smallest)"),
    PROGRESS("Progress"),
    CUSTOM("Custom order"),
}

data class ChunkProgress(
    val startFraction: Float,
    val endFraction: Float,
    val active: Boolean = false,
)

@Serializable
data class TaskAuthSecrets(
    val headers: List<String> = emptyList(),
    val cookie: String = "",
    val referer: String = "",
    val userAgent: String = "",
    val httpUser: String = "",
    val httpPass: String = "",
)

data class AddDownloadRequest(
    val url: String,
    val mirrors: List<String> = emptyList(),
    val fileName: String = "",
    val saveDir: String = "",
    val safTreeUri: String? = null,
    val connections: Int = 8,
    val maxSpeedBytesPerSec: Long = 0L,
    val uploadLimitBytesPerSec: Long = 0L,
    val headers: List<String> = emptyList(),
    val cookie: String = "",
    val referer: String = "",
    val userAgent: String = "",
    val userAgentPreset: String = "DEFAULT",
    val httpUser: String = "",
    val httpPass: String = "",
    val startPaused: Boolean = false,
    val kind: DownloadKind = DownloadKind.URI,
    val payloadBase64: String? = null,
    val checksum: String = "",
    val checksumType: String = "sha-256",
    val retryEnabled: Boolean = true,
    val retryCount: Int = 999999,
    val useProxy: Boolean = false,
    val wifiOnly: Boolean = false,
    val hiddenFile: Boolean = false,
    val disableFileMove: Boolean = false,
    val useSystemDownloader: Boolean = false,
    val advanceMethod: Boolean = true,
    val sequential: Boolean = false,
    val firstLastPieces: Boolean = false,
    val usePageTitle: Boolean = false,
    val engineType: EngineType = EngineType.ARIA2,
    val isScheduled: Boolean = false,
    val scheduleId: String? = null,
)

data class DownloadTask(
    val id: String,
    val aria2Gid: String?,
    val url: String,
    val mirrors: List<String>,
    val fileName: String,
    val saveDir: String,
    val safTreeUri: String?,
    val stagingDir: String?,
    val category: DownloadCategory,
    val kind: DownloadKind,
    val status: DownloadStatus,
    val totalBytes: Long,
    val completedBytes: Long,
    val uploadedBytes: Long,
    val downloadSpeed: Long,
    val uploadSpeed: Long,
    val connections: Int,
    val activeConnections: Int,
    val seeders: Int,
    val maxSpeedBytesPerSec: Long,
    val queueOrder: Int,
    val errorCode: String?,
    val errorMessage: String?,
    val infoHash: String?,
    val seedRatio: Double,
    val seedTimeMinutes: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long?,
    val referer: String = "",
    val userAgentPreset: String = "DEFAULT",
    val retryEnabled: Boolean = true,
    val retryCount: Int = 999999,
    val useProxy: Boolean = false,
    val wifiOnly: Boolean = false,
    val hiddenFile: Boolean = false,
    val disableFileMove: Boolean = false,
    val useSystemDownloader: Boolean = false,
    val advanceMethod: Boolean = true,
    val sequential: Boolean = false,
    val firstLastPieces: Boolean = false,
    val uploadLimitBytesPerSec: Long = 0L,
    val decryptionKeyBase64: String? = null,
    val decryptionIvBase64: String? = null,
    val usePageTitle: Boolean = false,
    val engineType: EngineType = EngineType.ARIA2,
    val systemDownloadId: Long? = null,
    val averageSpeed: Long = 0L,
    val totalActiveTimeMs: Long = 0L,
    val customOrder: Int = 0,
    val isScheduled: Boolean = false,
    val scheduleId: String? = null,
) {
    val progress: Float
        get() = if (totalBytes > 0L) (completedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f

    val remainingBytes: Long
        get() = (totalBytes - completedBytes).coerceAtLeast(0L)

    val isTerminal: Boolean
        get() = status == DownloadStatus.COMPLETE || status == DownloadStatus.ERROR

    val isInProgress: Boolean
        get() = status == DownloadStatus.ACTIVE || status == DownloadStatus.QUEUED || status == DownloadStatus.COPYING
}

sealed interface DownloadErrorAction {
    data object Retry : DownloadErrorAction
    data object EditUrl : DownloadErrorAction
    data object FreeSpace : DownloadErrorAction
}

fun recommendedErrorAction(errorCode: String?): DownloadErrorAction = when (errorCode) {
    "9" -> DownloadErrorAction.FreeSpace
    "3", "22", "24", "28" -> DownloadErrorAction.EditUrl
    else -> DownloadErrorAction.Retry
}
