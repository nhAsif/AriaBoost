package com.ariaboost.app.component.engine

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
data class Aria2RpcResponse(
    val jsonrpc: String = "2.0",
    val id: String? = null,
    val result: JsonElement? = null,
    val error: Aria2RpcError? = null,
    val method: String? = null,
    val params: JsonArray? = null,
)

@Serializable
data class Aria2RpcError(
    val code: Int,
    val message: String,
)

@Serializable
data class Aria2Status(
    val gid: String,
    val status: String,
    val totalLength: String = "0",
    val completedLength: String = "0",
    val uploadLength: String = "0",
    val downloadSpeed: String = "0",
    val uploadSpeed: String = "0",
    val connections: String = "0",
    val numSeeders: String = "0",
    val infoHash: String? = null,
    val errorCode: String? = null,
    val errorMessage: String? = null,
    val dir: String = "",
    val files: List<Aria2File> = emptyList(),
    val bittorrent: Aria2BitTorrent? = null,
    val followedBy: List<String> = emptyList(),
    val following: String? = null,
    val belongsTo: String? = null,
    val bitfield: String? = null,
    val pieceLength: String? = null,
    val numPieces: String? = null,
    val verifiedLength: String? = null,
) {
    val totalBytes: Long get() = totalLength.toLongOrNull() ?: 0L
    val completedBytes: Long get() = completedLength.toLongOrNull() ?: 0L
    val uploadedBytes: Long get() = uploadLength.toLongOrNull() ?: 0L
    val downloadSpeedBytesPerSec: Long get() = downloadSpeed.toLongOrNull() ?: 0L
    val uploadSpeedBytesPerSec: Long get() = uploadSpeed.toLongOrNull() ?: 0L
    val activeConnections: Int get() = connections.toIntOrNull() ?: 0
    val seeders: Int get() = numSeeders.toIntOrNull() ?: 0
}

@Serializable
data class Aria2File(
    val index: String,
    val path: String = "",
    val length: String = "0",
    val completedLength: String = "0",
    val selected: String = "true",
    val uris: List<Aria2Uri> = emptyList(),
) {
    val indexInt: Int get() = index.toIntOrNull() ?: 1
    val lengthBytes: Long get() = length.toLongOrNull() ?: 0L
    val completedBytes: Long get() = completedLength.toLongOrNull() ?: 0L
    val isSelected: Boolean get() = selected.equals("true", ignoreCase = true)
}

@Serializable
data class Aria2Uri(
    val uri: String,
    val status: String = "",
)

@Serializable
data class Aria2BitTorrent(
    val announceList: List<List<String>> = emptyList(),
    val comment: String? = null,
    val mode: String? = null,
    val info: Aria2BitTorrentInfo? = null,
)

@Serializable
data class Aria2BitTorrentInfo(
    val name: String = "",
)

@Serializable
data class Aria2Peer(
    val peerId: String = "",
    val ip: String = "",
    val port: String = "",
    val bitfield: String = "",
    val amChoking: String = "false",
    val peerChoking: String = "false",
    val downloadSpeed: String = "0",
    val uploadSpeed: String = "0",
    val seeder: String = "false",
) {
    val downloadSpeedBytesPerSec: Long get() = downloadSpeed.toLongOrNull() ?: 0L
    val uploadSpeedBytesPerSec: Long get() = uploadSpeed.toLongOrNull() ?: 0L
    val isSeeder: Boolean get() = seeder.equals("true", ignoreCase = true)
}

@Serializable
data class Aria2GlobalStat(
    val downloadSpeed: String = "0",
    val uploadSpeed: String = "0",
    val numActive: String = "0",
    val numWaiting: String = "0",
    val numStopped: String = "0",
    val numStoppedTotal: String = "0",
) {
    val downloadSpeedBytesPerSec: Long get() = downloadSpeed.toLongOrNull() ?: 0L
    val uploadSpeedBytesPerSec: Long get() = uploadSpeed.toLongOrNull() ?: 0L
    val activeCount: Int get() = numActive.toIntOrNull() ?: 0
    val waitingCount: Int get() = numWaiting.toIntOrNull() ?: 0
    val stoppedCount: Int get() = numStopped.toIntOrNull() ?: 0
}

@Serializable
data class Aria2Version(
    val version: String,
    @SerialName("enabledFeatures")
    val enabledFeatures: List<String> = emptyList(),
)

sealed interface Aria2Event {
    val gid: String

    data class Started(override val gid: String) : Aria2Event
    data class Paused(override val gid: String) : Aria2Event
    data class Stopped(override val gid: String) : Aria2Event
    data class Completed(override val gid: String) : Aria2Event
    data class Error(override val gid: String) : Aria2Event
    data class BtCompleted(override val gid: String) : Aria2Event
}

sealed interface EngineState {
    data object Stopped : EngineState
    data object Starting : EngineState
    data class Running(val version: String, val port: Int) : EngineState
    data class Error(val message: String) : EngineState
}

class Aria2RpcException(val code: Int, message: String) : Exception("aria2 RPC error $code: $message")

object Aria2StatusKeys {
    val SUMMARY = listOf(
        "gid",
        "status",
        "totalLength",
        "completedLength",
        "uploadLength",
        "downloadSpeed",
        "uploadSpeed",
        "connections",
        "numSeeders",
        "infoHash",
        "errorCode",
        "errorMessage",
        "dir",
        "files",
        "bittorrent",
        "followedBy",
        "following",
        "belongsTo",
    )
}

fun redactSecrets(input: String, rpcSecret: String? = null): String {
    var output = input
    if (!rpcSecret.isNullOrBlank()) {
        output = output.replace(rpcSecret, "[REDACTED]")
    }
    output = output.replace(Regex("(?i)(authorization|cookie|rpc-secret)\\s*[:=]\\s*[^\\s,;]+"), "$1=[REDACTED]")
    output = output.replace(Regex("token:[^\"\\s,}]+"), "token:[REDACTED]")
    return output
}

fun parseAria2Event(method: String?, params: JsonArray?): Aria2Event? {
    if (method == null || params == null || params.isEmpty()) return null
    val first = params[0] as? JsonObject ?: return null
    val gid = first["gid"]?.toString()?.trim('"') ?: return null
    return when (method) {
        "aria2.onDownloadStart" -> Aria2Event.Started(gid)
        "aria2.onDownloadPause" -> Aria2Event.Paused(gid)
        "aria2.onDownloadStop" -> Aria2Event.Stopped(gid)
        "aria2.onDownloadComplete" -> Aria2Event.Completed(gid)
        "aria2.onDownloadError" -> Aria2Event.Error(gid)
        "aria2.onBtDownloadComplete" -> Aria2Event.BtCompleted(gid)
        else -> null
    }
}

fun mapAria2ErrorMessage(errorCode: String?, rawMessage: String?): String {
    return when (errorCode) {
        "2" -> "Operation timed out. Check your connection and retry."
        "3" -> "Resource not found on the server."
        "5" -> "Download stopped because speed dropped below the minimum."
        "6" -> "Network problem occurred. Check connectivity and retry."
        "9" -> "Not enough disk space available."
        "13" -> "File already exists at destination."
        "16", "17", "18" -> "Could not create or write the target file."
        "19" -> "Could not resolve host name. Check DNS and connectivity."
        "22" -> "Server rejected the request or returned an HTTP error."
        "24" -> "Authorization failed. Check username, password, or headers."
        "28" -> "Remote server returned an invalid status."
        "29" -> "Server is temporarily overloaded. Retry shortly."
        "32" -> "Checksum verification failed."
        else -> rawMessage?.takeIf { it.isNotBlank() }?.let(::redactSecrets)
            ?: "Download failed with code ${errorCode ?: "unknown"}."
    }
}
