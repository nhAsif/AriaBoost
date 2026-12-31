package com.ariaboost.app.component.engine

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.nio.file.Files
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class OkHttpDownloadEngineTest {

    @Test
    fun downloadsSingleAndMultiPartByteExact(): Unit = runBlocking {
        val payload = ByteArray(512 * 1024) { i -> ((i * 31 + 7) and 0xFF).toByte() }
        val expectedSha = sha256(payload)
        val tempDir = Files.createTempDirectory("ariaboost_okhttp_test").toFile()

        withLocalServer(payload, supportRange = true) { url ->
            val engine = OkHttpDownloadEngine()

            val singleOut = File(tempDir, "single.bin")
            val singleRes = engine.download(
                OkHttpDownloadRequest(url = url, outputFile = singleOut, parts = 1, maxRetries = 2),
            )
            assertTrue(singleRes.isSuccess)
            assertEquals(expectedSha, sha256(singleOut.readBytes()))

            val multiOut = File(tempDir, "multi.bin")
            val multiRes = engine.download(
                OkHttpDownloadRequest(url = url, outputFile = multiOut, parts = 4, maxRetries = 2),
            )
            assertTrue(multiRes.isSuccess)
            assertEquals(expectedSha, sha256(multiOut.readBytes()))
            assertArrayEquals(payload, multiOut.readBytes())
        }
        tempDir.deleteRecursively()
    }

    @Test
    fun fallsBackToSingleConnectionWhenRangeUnsupported(): Unit = runBlocking {
        val payload = "Non-resumable test payload ".repeat(2000).toByteArray()
        val tempDir = Files.createTempDirectory("ariaboost_okhttp_norange").toFile()

        withLocalServer(payload, supportRange = false) { url ->
            val out = File(tempDir, "norange.txt")
            val res = OkHttpDownloadEngine().download(
                OkHttpDownloadRequest(url = url, outputFile = out, parts = 8, autoRestartNonResumable = true),
            )
            assertTrue(res.isSuccess)
            assertEquals(sha256(payload), sha256(out.readBytes()))
        }
        tempDir.deleteRecursively()
    }

    @Test
    fun enforcesSpeedLimiterCeiling(): Unit = runBlocking {
        val payload = ByteArray(128 * 1024) { 42 }
        val tempDir = Files.createTempDirectory("ariaboost_okhttp_limit").toFile()

        withLocalServer(payload, supportRange = false) { url ->
            val out = File(tempDir, "limited.bin")
            val startMs = System.currentTimeMillis()
            val res = OkHttpDownloadEngine().download(
                OkHttpDownloadRequest(
                    url = url,
                    outputFile = out,
                    parts = 1,
                    maxSpeedBytesPerSec = 128 * 1024L,
                ),
            )
            val elapsedMs = System.currentTimeMillis() - startMs
            assertTrue(res.isSuccess)
            assertTrue("Expected throttling delay, got ${elapsedMs}ms", elapsedMs >= 600L)
        }
        tempDir.deleteRecursively()
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private inline fun withLocalServer(
        payload: ByteArray,
        supportRange: Boolean,
        block: (String) -> Unit,
    ) {
        val server = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val running = AtomicBoolean(true)
        val pool = Executors.newCachedThreadPool()
        pool.submit {
            while (running.get()) {
                val socket = try {
                    server.accept()
                } catch (_: Throwable) {
                    break
                }
                pool.submit {
                    socket.use { s ->
                        val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                        val requestLine = reader.readLine() ?: return@use
                        val method = requestLine.substringBefore(' ')
                        val headers = mutableMapOf<String, String>()
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            val idx = line.indexOf(':')
                            if (idx > 0) headers[line.substring(0, idx).lowercase().trim()] = line.substring(idx + 1).trim()
                        }
                        val out = s.getOutputStream()
                        val rangeHeader = headers["range"]
                        if (supportRange && rangeHeader != null && rangeHeader.startsWith("bytes=")) {
                            val spec = rangeHeader.removePrefix("bytes=")
                            val start = spec.substringBefore('-').toInt()
                            val end = spec.substringAfter('-').toIntOrNull() ?: (payload.size - 1)
                            val len = end - start + 1
                            out.write(
                                (
                                    "HTTP/1.1 206 Partial Content\r\n" +
                                        "Accept-Ranges: bytes\r\n" +
                                        "Content-Range: bytes $start-$end/${payload.size}\r\n" +
                                        "Content-Length: $len\r\n" +
                                        "Connection: close\r\n\r\n"
                                    ).toByteArray(),
                            )
                            if (method != "HEAD") out.write(payload, start, len)
                        } else {
                            val accept = if (supportRange) "bytes" else "none"
                            out.write(
                                (
                                    "HTTP/1.1 200 OK\r\n" +
                                        "Accept-Ranges: $accept\r\n" +
                                        "Content-Length: ${payload.size}\r\n" +
                                        "Connection: close\r\n\r\n"
                                    ).toByteArray(),
                            )
                            if (method != "HEAD") out.write(payload)
                        }
                        out.flush()
                    }
                }
            }
        }
        try {
            block("http://127.0.0.1:${server.localPort}/file.bin")
        } finally {
            running.set(false)
            runCatching { server.close() }
            pool.shutdownNow()
        }
    }
}
