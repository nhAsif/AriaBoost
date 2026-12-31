package com.ariaboost.app.component.engine

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class OkHttpDownloadRequest(
    val url: String,
    val outputFile: File,
    val parts: Int = 8,
    val headers: Map<String, String> = emptyMap(),
    val userAgent: String = "",
    val referer: String = "",
    val httpUser: String = "",
    val httpPass: String = "",
    val preAllocate: Boolean = true,
    val maxSpeedBytesPerSec: Long = 0L,
    val timeoutSec: Int = 60,
    val maxRetries: Int = 5,
    val retryWaitSec: Int = 3,
    val autoRestartNonResumable: Boolean = false,
    val httpSpeedRecovery: Boolean = true,
)

data class OkHttpDownloadProgress(
    val completedBytes: Long,
    val totalBytes: Long,
    val activeConnections: Int,
)

class OkHttpDownloadEngine(
    private val baseClient: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build(),
) {
    suspend fun download(
        request: OkHttpDownloadRequest,
        onProgress: ((OkHttpDownloadProgress) -> Unit)? = null,
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val client = baseClient.newBuilder()
                .connectTimeout(request.timeoutSec.coerceIn(5, 600).toLong(), TimeUnit.SECONDS)
                .readTimeout(request.timeoutSec.coerceIn(5, 600).toLong(), TimeUnit.SECONDS)
                .build()
            val limiter = SpeedLimiter(request.maxSpeedBytesPerSec)
            val target = request.outputFile
            target.parentFile?.mkdirs()
            val metaFile = File(target.parentFile, "${target.name}.chunks.json")

            val probe = probeServer(client, request)
            val totalBytes = probe.totalBytes
            val supportsRange = probe.supportsRange && totalBytes > 0L

            val existing = ChunkStateStore.load(metaFile)?.takeIf {
                supportsRange && it.url == request.url && it.totalBytes == totalBytes && it.supportsRange && target.exists()
            }
            if (!supportsRange && request.autoRestartNonResumable && target.exists()) {
                target.delete()
            }

            val chunks = (existing?.chunks ?: if (supportsRange) {
                ChunkStateStore.splitIntoChunks(totalBytes, request.parts)
            } else {
                listOf(ChunkRange(id = 0, start = 0L, end = if (totalBytes > 0L) totalBytes - 1L else -1L))
            }).toMutableList()

            if (request.preAllocate && totalBytes > 0L && (!target.exists() || target.length() != totalBytes)) {
                RandomAccessFile(target, "rw").use { it.setLength(totalBytes) }
            }

            val downloadedCounter = AtomicLong(chunks.sumOf { it.downloaded })
            val chunkLock = Any()

            if (!supportsRange) {
                downloadSingleStream(client, request, target, chunks[0], totalBytes, limiter, downloadedCounter, onProgress)
            } else {
                val workerCount = request.parts.coerceIn(1, 32).coerceAtMost(chunks.size.coerceAtLeast(1))
                coroutineScope {
                    val jobs = (0 until workerCount).map {
                        async {
                            while (isActive) {
                                val nextChunk = synchronized(chunkLock) {
                                    chunks.firstOrNull { !it.completed && it.remainingBytes > 0L }
                                        ?: if (request.httpSpeedRecovery) ChunkStateStore.stealChunk(chunks) else null
                                } ?: break
                                downloadChunkWithRetry(
                                    client = client,
                                    request = request,
                                    target = target,
                                    chunk = nextChunk,
                                    chunkLock = chunkLock,
                                    totalBytes = totalBytes,
                                    limiter = limiter,
                                    downloadedCounter = downloadedCounter,
                                    metaFile = metaFile,
                                    chunks = chunks,
                                    onProgress = onProgress,
                                )
                            }
                        }
                    }
                    jobs.awaitAll()
                }
            }

            if (metaFile.exists()) metaFile.delete()
            onProgress?.invoke(OkHttpDownloadProgress(downloadedCounter.get(), totalBytes, 0))
            target
        }
    }

    private data class ProbeResult(val totalBytes: Long, val supportsRange: Boolean)

    private fun probeServer(client: OkHttpClient, request: OkHttpDownloadRequest): ProbeResult {
        val headReq = buildHttpRequest(request).head().build()
        return runCatching {
            client.newCall(headReq).execute().use { resp ->
                val len = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                val acceptRanges = resp.header("Accept-Ranges")?.lowercase()?.trim()
                val supports = acceptRanges == "bytes" && len > 0L
                ProbeResult(len, supports)
            }
        }.getOrElse {
            ProbeResult(-1L, false)
        }
    }

    private suspend fun downloadSingleStream(
        client: OkHttpClient,
        request: OkHttpDownloadRequest,
        target: File,
        chunk: ChunkRange,
        totalBytes: Long,
        limiter: SpeedLimiter,
        downloadedCounter: AtomicLong,
        onProgress: ((OkHttpDownloadProgress) -> Unit)?,
    ) {
        val maxAttempts = if (request.maxRetries <= 0) 1 else request.maxRetries
        var lastError: Throwable? = null
        for (attempt in 1..maxAttempts) {
            try {
                val httpReq = buildHttpRequest(request).get().build()
                client.newCall(httpReq).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.message}")
                    val body = resp.body ?: error("Empty response body")
                    val declaredTotal = if (totalBytes > 0L) totalBytes else body.contentLength()
                    downloadedCounter.set(0L)
                    target.outputStream().use { out ->
                        val buffer = ByteArray(16 * 1024)
                        val input = body.byteStream()
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            limiter.acquire(read)
                            out.write(buffer, 0, read)
                            val done = downloadedCounter.addAndGet(read.toLong())
                            chunk.downloaded = done
                            onProgress?.invoke(OkHttpDownloadProgress(done, declaredTotal, 1))
                        }
                    }
                    chunk.completed = true
                    return
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
                if (attempt < maxAttempts) {
                    delay(request.retryWaitSec.coerceAtLeast(1) * 1000L)
                }
            }
        }
        throw lastError ?: IllegalStateException("Download failed")
    }

    private suspend fun downloadChunkWithRetry(
        client: OkHttpClient,
        request: OkHttpDownloadRequest,
        target: File,
        chunk: ChunkRange,
        chunkLock: Any,
        totalBytes: Long,
        limiter: SpeedLimiter,
        downloadedCounter: AtomicLong,
        metaFile: File,
        chunks: List<ChunkRange>,
        onProgress: ((OkHttpDownloadProgress) -> Unit)?,
    ) {
        val maxAttempts = if (request.maxRetries <= 0) 1 else request.maxRetries
        var lastError: Throwable? = null
        for (attempt in 1..maxAttempts) {
            try {
                val (start, end) = synchronized(chunkLock) {
                    if (chunk.completed || chunk.remainingBytes <= 0L) {
                        chunk.completed = true
                        return
                    }
                    chunk.currentOffset to chunk.end
                }
                val httpReq = buildHttpRequest(request)
                    .header("Range", "bytes=$start-$end")
                    .get()
                    .build()
                client.newCall(httpReq).execute().use { resp ->
                    if (resp.code != 206 && resp.code != 200) {
                        error("HTTP ${resp.code}: ${resp.message}")
                    }
                    val body = resp.body ?: error("Empty response body")
                    RandomAccessFile(target, "rw").use { raf ->
                        raf.seek(start)
                        val buffer = ByteArray(16 * 1024)
                        val input = body.byteStream()
                        var writePos = start
                        while (true) {
                            val currentEnd = synchronized(chunkLock) { chunk.end }
                            val remaining = (currentEnd - writePos + 1L)
                            if (remaining <= 0L) break
                            val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                            val read = input.read(buffer, 0, toRead)
                            if (read == -1) break
                            limiter.acquire(read)
                            raf.write(buffer, 0, read)
                            writePos += read
                            val totalDone = downloadedCounter.addAndGet(read.toLong())
                            synchronized(chunkLock) {
                                chunk.downloaded += read
                                ChunkStateStore.save(
                                    metaFile,
                                    ChunkMetadata(request.url, totalBytes, true, chunks.toList()),
                                )
                            }
                            onProgress?.invoke(OkHttpDownloadProgress(totalDone, totalBytes, request.parts))
                        }
                    }
                }
                synchronized(chunkLock) {
                    if (chunk.remainingBytes <= 0L) chunk.completed = true
                }
                return
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                lastError = t
                if (attempt < maxAttempts) {
                    delay(request.retryWaitSec.coerceAtLeast(1) * 1000L)
                }
            }
        }
        throw lastError ?: IllegalStateException("Chunk ${chunk.id} failed")
    }

    private fun buildHttpRequest(request: OkHttpDownloadRequest): Request.Builder {
        val builder = Request.Builder().url(request.url)
        request.headers.forEach { (k, v) -> if (k.isNotBlank()) builder.header(k, v) }
        if (request.userAgent.isNotBlank()) builder.header("User-Agent", request.userAgent)
        if (request.referer.isNotBlank()) builder.header("Referer", request.referer)
        if (request.httpUser.isNotBlank()) {
            builder.header("Authorization", Credentials.basic(request.httpUser, request.httpPass))
        }
        return builder
    }
}
