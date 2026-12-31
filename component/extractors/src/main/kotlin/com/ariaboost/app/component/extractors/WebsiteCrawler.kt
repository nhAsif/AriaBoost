package com.ariaboost.app.component.extractors

import com.ariaboost.app.common.utils.DownloadUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class WebsiteCrawler(
    private val client: OkHttpClient = defaultClient(),
    private val cloudExpanders: List<CloudLinkExpander> = emptyList(),
    private val existingUrlChecker: suspend (String) -> Boolean = { false },
    private val existingFileChecker: (String) -> Boolean = { false },
) {
    suspend fun crawl(
        config: CrawlConfig,
        onProgress: (CrawlProgress) -> Unit = {},
        onItemFound: (GrabbedItem) -> Unit = {},
    ): List<GrabbedItem> = withContext(Dispatchers.IO) {
        val start = HtmlLinkParser.normalizeUrl(config.startUrl)
        if (!DownloadUtils.isAllowedScheme(start)) return@withContext emptyList()

        val visitedPages = ConcurrentHashMap.newKeySet<String>()
        val seenItems = ConcurrentHashMap.newKeySet<String>()
        val results = ArrayList<GrabbedItem>()
        val resultsMutex = Mutex()
        val semaphore = Semaphore(config.threadCount.coerceIn(1, 16))
        var frontier = listOf(start to 0)
        var pageCount = 0

        suspend fun recordItem(item: GrabbedItem) {
            if (!seenItems.add(HtmlLinkParser.normalizeUrl(item.url))) return
            val inQueue = existingUrlChecker(item.url)
            val onDisk = existingFileChecker(item.fileName)
            if (config.skipExistingUrls && inQueue) return
            if (config.skipExistingFiles && onDisk) return
            val enriched = item.copy(alreadyInQueue = inQueue, alreadyOnDisk = onDisk)
            val added = resultsMutex.withLock {
                if (results.size >= config.maxItems) {
                    false
                } else {
                    results.add(enriched)
                    true
                }
            }
            if (added) onItemFound(enriched)
        }

        while (frontier.isNotEmpty() && pageCount < config.maxPages && results.size < config.maxItems) {
            currentCoroutineContext().ensureActive()
            val batch = frontier.filter { (url, depth) ->
                depth <= config.maxDepth && visitedPages.add(url)
            }.take((config.maxPages - pageCount).coerceAtLeast(0))
            if (batch.isEmpty()) break

            pageCount += batch.size
            val nextLevel = ArrayList<Pair<String, Int>>()
            val nextMutex = Mutex()

            coroutineScope {
                batch.map { (pageUrl, depth) ->
                    async {
                        semaphore.withPermit {
                            currentCoroutineContext().ensureActive()
                            onProgress(
                                CrawlProgress(
                                    visitedPages = visitedPages.size,
                                    queuedPages = nextLevel.size,
                                    itemsFound = results.size,
                                    activeUrl = pageUrl,
                                    running = true,
                                ),
                            )

                            val cloudExpander = cloudExpanders.firstOrNull { it.canHandle(pageUrl) }
                            if (cloudExpander != null) {
                                runCatching { cloudExpander.expand(pageUrl) }
                                    .getOrDefault(emptyList())
                                    .forEach { recordItem(it.copy(depth = depth, referrer = pageUrl)) }
                                return@withPermit
                            }

                            val fetched = fetchPage(pageUrl, config) ?: return@withPermit
                            val contentType = fetched.contentType.lowercase()
                            if (!contentType.contains("html") && !contentType.contains("xml")) {
                                val fileName = fetched.suggestedName.ifBlank {
                                    DownloadUtils.extractFilenameFromUrl(pageUrl)
                                }
                                val ext = HtmlLinkParser.extensionOf(fileName.ifBlank { pageUrl })
                                val type = HtmlLinkParser.classify(ext, contentType)
                                recordItem(
                                    GrabbedItem(
                                        id = UUID.randomUUID().toString(),
                                        url = pageUrl,
                                        fileName = fileName,
                                        extension = ext,
                                        type = type,
                                        sizeBytes = fetched.contentLength,
                                        mimeType = fetched.contentType,
                                        referrer = config.referer.ifBlank { pageUrl },
                                        depth = depth,
                                        sourceTag = "direct",
                                    ),
                                )
                                return@withPermit
                            }

                            val extracted = HtmlLinkParser.extract(fetched.body, pageUrl)
                            for (link in extracted) {
                                currentCoroutineContext().ensureActive()
                                val expander = cloudExpanders.firstOrNull { it.canHandle(link.url) }
                                if (expander != null) {
                                    runCatching { expander.expand(link.url) }
                                        .getOrDefault(emptyList())
                                        .forEach { recordItem(it.copy(depth = depth, referrer = pageUrl)) }
                                    continue
                                }

                                val ext = HtmlLinkParser.extensionOf(link.url)
                                val type = HtmlLinkParser.classify(ext, isStream = link.isStream)
                                if (link.isNavigationLink && !link.isStream && type == GrabbedItemType.OTHER || type == GrabbedItemType.PAGE) {
                                    if (depth < config.maxDepth && (!config.sameDomainOnly || HtmlLinkParser.sameHost(start, link.url))) {
                                        if (link.url !in visitedPages) {
                                            nextMutex.withLock { nextLevel.add(link.url to (depth + 1)) }
                                        }
                                    }
                                    continue
                                }

                                val probed = if (config.probeMetadata && type != GrabbedItemType.STREAM && ext.isNotEmpty()) {
                                    probeMeta(link.url, pageUrl, config)
                                } else {
                                    null
                                }
                                val finalName = probed?.suggestedName?.takeIf { it.isNotBlank() }
                                    ?: DownloadUtils.extractFilenameFromUrl(link.url)
                                val finalMime = probed?.contentType.orEmpty()
                                val finalType = HtmlLinkParser.classify(ext, finalMime, link.isStream)
                                recordItem(
                                    GrabbedItem(
                                        id = UUID.randomUUID().toString(),
                                        url = link.url,
                                        fileName = finalName,
                                        extension = ext,
                                        type = finalType,
                                        sizeBytes = probed?.contentLength ?: -1L,
                                        mimeType = finalMime,
                                        referrer = pageUrl,
                                        depth = depth,
                                        sourceTag = link.sourceTag,
                                    ),
                                )
                            }
                        }
                    }
                }.awaitAll()
            }

            frontier = nextLevel
        }

        onProgress(
            CrawlProgress(
                visitedPages = visitedPages.size,
                queuedPages = 0,
                itemsFound = results.size,
                running = false,
            ),
        )
        results.toList()
    }

    private data class FetchedPage(
        val body: String,
        val contentType: String,
        val contentLength: Long,
        val suggestedName: String,
    )

    private data class ProbeResult(
        val contentType: String,
        val contentLength: Long,
        val suggestedName: String,
    )

    private fun buildRequest(url: String, config: CrawlConfig, referer: String, method: String = "GET"): Request {
        val builder = Request.Builder().url(url).header("User-Agent", config.userAgent)
        if (referer.isNotBlank()) builder.header("Referer", referer)
        if (config.cookie.isNotBlank()) builder.header("Cookie", config.cookie)
        config.headers.forEach { (k, v) -> if (k.isNotBlank() && v.isNotBlank()) builder.header(k, v) }
        return when (method) {
            "HEAD" -> builder.head().build()
            else -> builder.get().build()
        }
    }

    private fun fetchPage(url: String, config: CrawlConfig): FetchedPage? {
        return try {
            val request = buildRequest(url, config, config.referer.ifBlank { url }, "GET")
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val contentType = response.header("Content-Type").orEmpty()
                val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L
                val suggestedName = parseDispositionFilename(response.header("Content-Disposition"))
                val body = if (contentType.contains("html", ignoreCase = true) || contentType.contains("xml", ignoreCase = true)) {
                    response.body.string().take(MAX_HTML_BYTES)
                } else {
                    ""
                }
                FetchedPage(body, contentType, contentLength, suggestedName)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun probeMeta(url: String, referer: String, config: CrawlConfig): ProbeResult? {
        return try {
            val request = buildRequest(url, config, referer, "HEAD")
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                ProbeResult(
                    contentType = response.header("Content-Type").orEmpty(),
                    contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L,
                    suggestedName = parseDispositionFilename(response.header("Content-Disposition")),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private fun parseDispositionFilename(header: String?): String {
        if (header.isNullOrBlank()) return ""
        val match = Regex("""filename\*?=(?:UTF-8'')?["']?([^"';]+)["']?""", RegexOption.IGNORE_CASE)
            .find(header)
        return match?.groupValues?.getOrNull(1)?.trim()?.let { DownloadUtils.sanitizeFilename(it, "") }.orEmpty()
    }

    companion object {
        private const val MAX_HTML_BYTES = 2 * 1024 * 1024

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
