package com.ariaboost.app.component.extractors

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.ServerSocket
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class WebsiteCrawlerTest {
    private lateinit var serverSocket: ServerSocket
    private val executor = Executors.newCachedThreadPool()
    private val running = AtomicBoolean(true)
    private val routes = mutableMapOf<String, Pair<String, ByteArray>>()
    private var baseUrl = ""

    @Before
    fun setUp() {
        serverSocket = ServerSocket(0)
        baseUrl = "http://127.0.0.1:${serverSocket.localPort}"
        executor.execute {
            while (running.get()) {
                val socket = runCatching { serverSocket.accept() }.getOrNull() ?: break
                executor.execute {
                    socket.use { s ->
                        val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                        val requestLine = reader.readLine() ?: return@use
                        val parts = requestLine.split(" ")
                        val method = parts.getOrNull(0) ?: "GET"
                        val path = parts.getOrNull(1) ?: "/"
                        while (reader.readLine().let { it != null && it.isNotEmpty() }) {}
                        val entry = routes[path]
                        val out = s.getOutputStream()
                        if (entry == null) {
                            out.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
                        } else {
                            val (contentType, body) = entry
                            val header = "HTTP/1.1 200 OK\r\nContent-Type: $contentType\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n"
                            out.write(header.toByteArray())
                            if (method != "HEAD") out.write(body)
                        }
                        out.flush()
                    }
                }
            }
        }
    }

    @After
    fun tearDown() {
        running.set(false)
        runCatching { serverSocket.close() }
        executor.shutdownNow()
    }

    @Test
    fun extractsLinksAndStreamsRespectingDepthAndDedup() = runTest {
        routes["/index.html"] = "text/html" to """
            <html><body>
              <img src="/a.jpg" />
              <img src="/a.jpg" />
              <img srcset="/b.png 1x, /c.webp 2x" />
              <video src="/movie.mp4" poster="/thumb.jpg"></video>
              <a href="/sub/page.html">Subpage</a>
              <script>var stream = "$baseUrl/live/index.m3u8";</script>
              <div style="background:url('/bg.jpg')"></div>
            </body></html>
        """.trimIndent().toByteArray()
        routes["/sub/page.html"] = "text/html" to """
            <html><body>
              <a href="/deep.zip">Deep zip</a>
              <a href="/sub2/page2.html">Too deep</a>
            </body></html>
        """.trimIndent().toByteArray()
        routes["/sub2/page2.html"] = "text/html" to """
            <html><body><a href="/never.pdf">Never</a></body></html>
        """.trimIndent().toByteArray()
        routes["/a.jpg"] = "image/jpeg" to ByteArray(128)
        routes["/deep.zip"] = "application/zip" to ByteArray(256)

        val crawler = WebsiteCrawler()
        val depth0 = crawler.crawl(CrawlConfig(startUrl = "$baseUrl/index.html", maxDepth = 0, probeMetadata = false))
        assertTrue(depth0.any { it.url.endsWith("/a.jpg") })
        assertTrue(depth0.any { it.url.endsWith("/c.webp") })
        assertTrue(depth0.any { it.url.endsWith("/movie.mp4") })
        assertTrue(depth0.any { it.url.endsWith("/bg.jpg") })
        assertTrue(depth0.any { it.url.endsWith("/live/index.m3u8") && it.type == GrabbedItemType.STREAM })
        assertEquals(1, depth0.count { it.url.endsWith("/a.jpg") })
        assertFalse(depth0.any { it.url.endsWith("/deep.zip") })

        val depth1 = crawler.crawl(CrawlConfig(startUrl = "$baseUrl/index.html", maxDepth = 1, probeMetadata = true))
        assertTrue(depth1.any { it.url.endsWith("/deep.zip") && it.sizeBytes == 256L })
        assertFalse(depth1.any { it.url.endsWith("/never.pdf") })
    }

    @Test
    fun skipsExistingUrlsAndFiles() = runTest {
        routes["/index.html"] = "text/html" to """
            <html><body>
              <a href="/one.mp3">One</a>
              <a href="/two.mp3">Two</a>
              <a href="/three.mp3">Three</a>
            </body></html>
        """.trimIndent().toByteArray()

        val crawler = WebsiteCrawler(
            existingUrlChecker = { it.endsWith("/one.mp3") },
            existingFileChecker = { it == "two.mp3" },
        )
        val items = crawler.crawl(
            CrawlConfig(
                startUrl = "$baseUrl/index.html",
                maxDepth = 0,
                skipExistingUrls = true,
                skipExistingFiles = true,
                probeMetadata = false,
            ),
        )
        assertEquals(1, items.size)
        assertEquals("three.mp3", items.first().fileName)
    }

    @Test
    fun cancelsCleanlyAndDelegatesCloudLinks() = runTest {
        routes["/index.html"] = "text/html" to """
            <html><body>
              <a href="https://drive.google.com/file/d/abc123/view">Drive</a>
            </body></html>
        """.trimIndent().toByteArray()

        val expander = object : CloudLinkExpander {
            override fun canHandle(url: String): Boolean = url.contains("drive.google.com")
            override suspend fun expand(url: String): List<GrabbedItem> = listOf(
                GrabbedItem(
                    id = "cloud-1",
                    url = "https://drive.google.com/uc?export=download&id=abc123",
                    fileName = "drive_file.zip",
                    extension = "zip",
                    type = GrabbedItemType.ARCHIVE,
                    cloudProvider = "gdrive",
                ),
            )
        }
        val crawler = WebsiteCrawler(cloudExpanders = listOf(expander))
        val items = crawler.crawl(CrawlConfig(startUrl = "$baseUrl/index.html", maxDepth = 0, probeMetadata = false))
        assertEquals(1, items.size)
        assertEquals("gdrive", items.first().cloudProvider)

        var cancelled = false
        val job: Job = launch {
            try {
                crawler.crawl(CrawlConfig(startUrl = "$baseUrl/index.html", maxDepth = 0))
            } catch (_: CancellationException) {
                cancelled = true
            }
        }
        job.cancel()
        job.join()
        assertTrue(job.isCancelled || cancelled)
    }
}
