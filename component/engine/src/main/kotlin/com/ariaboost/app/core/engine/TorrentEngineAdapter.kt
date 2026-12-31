package com.ariaboost.app.component.engine

data class TorrentStatusSnapshot(
    val gid: String,
    val status: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val uploadedBytes: Long,
    val downloadSpeedBytesPerSec: Long,
    val uploadSpeedBytesPerSec: Long,
    val activeConnections: Int,
    val seeders: Int,
    val infoHash: String?,
    val numPieces: Int,
    val pieceLengthBytes: Long,
    val verifiedBytes: Long,
    val comment: String?,
    val trackers: List<String>,
) {
    val shareRatio: Double
        get() = if (downloadedBytes > 0L) uploadedBytes.toDouble() / downloadedBytes.toDouble() else 0.0
}

/**
 * Abstraction over the BitTorrent backend.
 * AriaBoost ships with [Aria2TorrentAdapter] backed by aria2c RPC (no libjlibtorrent dependency).
 */
interface TorrentEngineAdapter {
    suspend fun getStatus(gid: String): TorrentStatusSnapshot?
    suspend fun getFiles(gid: String): List<Aria2File>
    suspend fun getPeers(gid: String): List<Aria2Peer>
    suspend fun getTrackers(gid: String): List<String>
    suspend fun updateFileSelection(gid: String, selectedIndices: Set<Int>): Result<Unit>
    suspend fun updateTrackers(gid: String, trackers: List<String>): Result<Unit>
    suspend fun setSpeedLimitBytes(gid: String, maxDownloadBytesPerSec: Long): Result<Unit>
    suspend fun forceRecheck(gid: String): Result<Unit>
    suspend fun forceReannounce(gid: String): Result<Unit>
    suspend fun pause(gid: String): Result<Unit>
    suspend fun resume(gid: String): Result<Unit>
}

/**
 * Default [TorrentEngineAdapter] powered by aria2c JSON-RPC.
 * Note: aria2c does not expose native piece-priority, force-recheck, or manual reannounce RPC methods;
 * file selection updates apply live via `aria2.changeOption("select-file")` without pausing.
 */
class Aria2TorrentAdapter(
    private val rpcClientProvider: () -> Aria2RpcClient?,
) : TorrentEngineAdapter {

    private fun clientOrThrow(): Aria2RpcClient =
        rpcClientProvider() ?: throw IllegalStateException("aria2 engine is not running")

    override suspend fun getStatus(gid: String): TorrentStatusSnapshot? {
        val client = rpcClientProvider() ?: return null
        val st = runCatching {
            client.tellStatus(
                gid,
                Aria2StatusKeys.SUMMARY + listOf("bitfield", "pieceLength", "numPieces", "verifiedLength"),
            )
        }.getOrNull() ?: return null
        val trackers = st.bittorrent?.announceList
            ?.flatten()
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.distinct()
            .orEmpty()
        return TorrentStatusSnapshot(
            gid = st.gid,
            status = st.status,
            downloadedBytes = st.completedBytes,
            totalBytes = st.totalBytes,
            uploadedBytes = st.uploadedBytes,
            downloadSpeedBytesPerSec = st.downloadSpeedBytesPerSec,
            uploadSpeedBytesPerSec = st.uploadSpeedBytesPerSec,
            activeConnections = st.activeConnections,
            seeders = st.seeders,
            infoHash = st.infoHash,
            numPieces = st.numPieces?.toIntOrNull() ?: 0,
            pieceLengthBytes = st.pieceLength?.toLongOrNull() ?: 0L,
            verifiedBytes = st.verifiedLength?.toLongOrNull() ?: 0L,
            comment = st.bittorrent?.comment,
            trackers = trackers,
        )
    }

    override suspend fun getFiles(gid: String): List<Aria2File> {
        val client = rpcClientProvider() ?: return emptyList()
        return runCatching { client.getFiles(gid) }.getOrDefault(emptyList())
    }

    override suspend fun getPeers(gid: String): List<Aria2Peer> {
        val client = rpcClientProvider() ?: return emptyList()
        return runCatching { client.getPeers(gid) }.getOrDefault(emptyList())
    }

    override suspend fun getTrackers(gid: String): List<String> =
        getStatus(gid)?.trackers.orEmpty()

    override suspend fun updateFileSelection(gid: String, selectedIndices: Set<Int>): Result<Unit> = runCatching {
        val client = clientOrThrow()
        val spec = selectedIndices.sorted().joinToString(",")
        client.changeOption(gid, mapOf("select-file" to spec))
    }

    override suspend fun updateTrackers(gid: String, trackers: List<String>): Result<Unit> = runCatching {
        val client = clientOrThrow()
        val validated = TrackerManager.mergeTrackers(emptyList(), trackers)
        client.changeOption(gid, mapOf("bt-tracker" to validated.joinToString(",")))
    }

    override suspend fun setSpeedLimitBytes(gid: String, maxDownloadBytesPerSec: Long): Result<Unit> = runCatching {
        val client = clientOrThrow()
        client.changeOption(gid, mapOf("max-download-limit" to maxDownloadBytesPerSec.coerceAtLeast(0L).toString()))
    }

    override suspend fun forceRecheck(gid: String): Result<Unit> =
        Result.failure(UnsupportedOperationException("Force recheck is not supported by aria2c RPC while active."))

    override suspend fun forceReannounce(gid: String): Result<Unit> = runCatching {
        // aria2c has no dedicated reannounce RPC; refreshing trackers or unpausing nudges tracker contact.
        val client = clientOrThrow()
        val current = getTrackers(gid)
        if (current.isNotEmpty()) {
            client.changeOption(gid, mapOf("bt-tracker" to current.joinToString(",")))
        }
    }

    override suspend fun pause(gid: String): Result<Unit> = runCatching {
        clientOrThrow().pause(gid)
    }

    override suspend fun resume(gid: String): Result<Unit> = runCatching {
        clientOrThrow().unpause(gid)
    }
}
