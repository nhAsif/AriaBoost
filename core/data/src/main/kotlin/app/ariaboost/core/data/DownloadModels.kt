package app.ariaboost.core.data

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

enum class DownloadCategory(val label: String) {
    ALL("All"),
    VIDEO("Video"),
    AUDIO("Audio"),
    IMAGES("Images"),
    DOCUMENTS("Documents"),
    ARCHIVES("Archives"),
    APPS("Apps"),
    TORRENTS("Torrents"),
    OTHER("Other"),
}

enum class FilterTab(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    DONE("Done"),
    FAILED("Failed"),
}

enum class SortOrder(val label: String) {
    NEWEST("Newest"),
    NAME("Name"),
    SIZE("Size"),
    PROGRESS("Progress"),
    QUEUE("Queue order"),
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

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
    val headers: List<String> = emptyList(),
    val cookie: String = "",
    val referer: String = "",
    val userAgent: String = "",
    val httpUser: String = "",
    val httpPass: String = "",
    val startPaused: Boolean = false,
    val kind: DownloadKind = DownloadKind.URI,
    val payloadBase64: String? = null,
    val checksum: String = "",
    val checksumType: String = "sha-256",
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

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val wifiOnly: Boolean = false,
    val pauseOnMetered: Boolean = false,
    val maxConcurrentDownloads: Int = 3,
    val defaultConnections: Int = 8,
    val globalDownloadLimitKbps: Int = 0,
    val globalUploadLimitKbps: Int = 0,
    val seedRatio: Double = 1.0,
    val seedTimeMinutes: Int = 60,
    val defaultSafTreeUri: String? = null,
    val onboardingCompleted: Boolean = false,
    val allowLocalPeerDiscovery: Boolean = false,
    val notificationPromptShown: Boolean = false,
)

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
