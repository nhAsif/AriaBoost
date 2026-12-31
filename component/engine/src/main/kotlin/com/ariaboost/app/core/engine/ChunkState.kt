package com.ariaboost.app.component.engine

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class ChunkRange(
    val id: Int,
    var start: Long,
    var end: Long,
    var downloaded: Long = 0L,
    var completed: Boolean = false,
) {
    val currentOffset: Long get() = start + downloaded
    val remainingBytes: Long get() = if (completed) 0L else (end - currentOffset + 1L).coerceAtLeast(0L)
}

@Serializable
data class ChunkMetadata(
    val url: String,
    val totalBytes: Long,
    val supportsRange: Boolean,
    val chunks: List<ChunkRange>,
)

object ChunkStateStore {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    const val MIN_STEAL_BYTES = 256L * 1024L

    fun splitIntoChunks(totalBytes: Long, requestedParts: Int): List<ChunkRange> {
        if (totalBytes <= 0L) return listOf(ChunkRange(id = 0, start = 0L, end = -1L))
        val parts = requestedParts.coerceIn(1, 32)
        if (parts == 1 || totalBytes < parts * 64L * 1024L) {
            return listOf(ChunkRange(id = 0, start = 0L, end = totalBytes - 1L))
        }
        val chunkSize = totalBytes / parts
        return (0 until parts).map { idx ->
            val start = idx * chunkSize
            val end = if (idx == parts - 1) totalBytes - 1L else (start + chunkSize - 1L)
            ChunkRange(id = idx, start = start, end = end)
        }
    }

    /**
     * Splits the tail half of the chunk with the largest remaining byte count so an idle worker can help finish it.
     */
    fun stealChunk(chunks: MutableList<ChunkRange>, minRemainingToSteal: Long = MIN_STEAL_BYTES): ChunkRange? {
        val target = chunks
            .filter { !it.completed && it.remainingBytes >= minRemainingToSteal * 2 }
            .maxByOrNull { it.remainingBytes }
            ?: return null
        val remaining = target.remainingBytes
        val splitOffset = target.currentOffset + (remaining / 2L)
        if (splitOffset <= target.currentOffset || splitOffset > target.end) return null
        val stolen = ChunkRange(
            id = (chunks.maxOfOrNull { it.id } ?: 0) + 1,
            start = splitOffset,
            end = target.end,
        )
        target.end = splitOffset - 1L
        chunks.add(stolen)
        return stolen
    }

    fun save(metaFile: File, metadata: ChunkMetadata) {
        metaFile.parentFile?.mkdirs()
        metaFile.writeText(json.encodeToString(metadata), Charsets.UTF_8)
    }

    fun load(metaFile: File): ChunkMetadata? {
        if (!metaFile.exists() || metaFile.length() == 0L) return null
        return runCatching { json.decodeFromString<ChunkMetadata>(metaFile.readText(Charsets.UTF_8)) }.getOrNull()
    }
}
