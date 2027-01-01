package com.ariaboost.app.component.browser

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

enum class NewsProvider(val id: String, val displayName: String) {
    GOOGLE("google", "Google News"),
    BING("bing", "Bing News"),
    ;

    companion object {
        fun fromId(id: String?): NewsProvider =
            if (id.equals("bing", ignoreCase = true)) BING else GOOGLE
    }
}

data class NewsArticle(
    val id: String,
    val title: String,
    val url: String,
    val source: String = "",
    val topic: String = "",
    val summary: String = "",
    val published: String = "",
    val imageUrl: String? = null,
)

data class NewsCacheEntry(
    val cacheKey: String,
    val items: List<NewsArticle>,
    val fetchedAtMs: Long,
)

object NewsFeedParser {
    private val itemRegex = Regex("""<item\b[^>]*>(.*?)</item>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val titleRegex = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val linkRegex = Regex("""<link[^>]*>(.*?)</link>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val descRegex = Regex("""<description[^>]*>(.*?)</description>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val pubDateRegex = Regex("""<pubDate[^>]*>(.*?)</pubDate>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val sourceRegex = Regex("""<source[^>]*>(.*?)</source>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val bingSourceRegex = Regex("""<News:Source[^>]*>(.*?)</News:Source>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val bingImageRegex = Regex("""<News:Image[^>]*>(.*?)</News:Image>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val mediaUrlRegex = Regex("""url="([^"]+\.(?:jpg|jpeg|png|webp)[^"]*)"""", RegexOption.IGNORE_CASE)
    private val categoryRegex = Regex("""<category[^>]*>(.*?)</category>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val htmlTagRegex = Regex("""<[^>]+>""")

    fun buildFeedUrl(
        provider: NewsProvider,
        language: String = "en",
        country: String = "US",
    ): String {
        val lang = language.trim().lowercase().ifBlank { "en" }
        val region = country.trim().uppercase().ifBlank { "US" }
        val ceid = "$region:$lang"
        // Reused from dmsource/smali/acr/browser/lightning/constant/StartPageNewsFetcher.smali
        return when (provider) {
            NewsProvider.GOOGLE ->
                "https://news.google.com/rss?hl=${enc(lang)}&gl=${enc(region)}&ceid=${enc(ceid)}"
            NewsProvider.BING ->
                "https://www.bing.com/news/search?q=&format=rss&mkt=${enc("$lang-$region")}"
        }
    }

    fun parseRss(xml: String, defaultTopic: String = ""): List<NewsArticle> {
        if (xml.isBlank()) return emptyList()
        return itemRegex.findAll(xml).mapNotNull { match ->
            val block = match.groupValues[1]
            val rawTitle = extract(titleRegex, block)
            val url = extract(linkRegex, block)
            if (rawTitle.isBlank() || url.isBlank()) return@mapNotNull null

            val explicitSource = extract(sourceRegex, block).ifBlank { extract(bingSourceRegex, block) }
            val (cleanTitle, derivedSource) = splitTitleAndSource(rawTitle, explicitSource)
            val rawDesc = extract(descRegex, block)
            val summary = stripHtml(rawDesc).take(220)
            val published = extract(pubDateRegex, block)
            val topic = extract(categoryRegex, block).ifBlank { defaultTopic }
            val imageUrl = extract(bingImageRegex, block).ifBlank {
                mediaUrlRegex.find(block)?.groupValues?.getOrNull(1).orEmpty()
            }.ifBlank { null }

            NewsArticle(
                id = url,
                title = cleanTitle,
                url = url,
                source = derivedSource,
                topic = topic,
                summary = summary,
                published = published,
                imageUrl = imageUrl,
            )
        }.toList()
    }

    fun filterHidden(
        articles: List<NewsArticle>,
        hiddenItems: List<NewsHiddenEntity>,
    ): List<NewsArticle> {
        if (hiddenItems.isEmpty()) return articles
        val hiddenArticles = mutableSetOf<String>()
        val hiddenSources = mutableSetOf<String>()
        val hiddenTopics = mutableSetOf<String>()
        hiddenItems.forEach { item ->
            val normalized = normalizeFilterValue(item.value)
            if (normalized.isEmpty()) return@forEach
            when (item.kind) {
                NewsHiddenEntity.KIND_ARTICLE -> hiddenArticles.add(normalized)
                NewsHiddenEntity.KIND_SOURCE -> hiddenSources.add(normalized)
                NewsHiddenEntity.KIND_TOPIC -> hiddenTopics.add(normalized)
            }
        }
        return articles.filter { article ->
            val idKey = normalizeFilterValue(article.id)
            val sourceKey = normalizeFilterValue(article.source)
            val topicKey = normalizeFilterValue(article.topic)
            idKey !in hiddenArticles &&
                (sourceKey.isEmpty() || sourceKey !in hiddenSources) &&
                (topicKey.isEmpty() || topicKey !in hiddenTopics)
        }
    }

    fun isCacheFresh(entry: NewsCacheEntry?, ttlMinutes: Int, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (entry == null) return false
        val clampedTtlMs = ttlMinutes.coerceIn(1, 720) * 60_000L
        return (nowMs - entry.fetchedAtMs) in 0 until clampedTtlMs
    }

    fun normalizeFilterValue(value: String): String =
        value.trim().replace(Regex("""\s+"""), " ").lowercase()

    private fun extract(regex: Regex, block: String): String {
        val raw = regex.find(block)?.groupValues?.getOrNull(1) ?: return ""
        return unescapeEntities(stripCdata(raw)).trim()
    }

    private fun stripCdata(input: String): String = input
        .trim()
        .removePrefix("<![CDATA[")
        .removeSuffix("]]>")
        .trim()

    private fun stripHtml(input: String): String =
        unescapeEntities(htmlTagRegex.replace(input, " "))
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun splitTitleAndSource(title: String, explicitSource: String): Pair<String, String> {
        if (explicitSource.isNotBlank()) {
            val suffix = " - $explicitSource"
            val trimmed = if (title.endsWith(suffix, ignoreCase = true)) {
                title.dropLast(suffix.length).trim()
            } else {
                title
            }
            return trimmed to explicitSource
        }
        val idx = title.lastIndexOf(" - ")
        return if (idx > 8 && idx < title.length - 3) {
            title.substring(0, idx).trim() to title.substring(idx + 3).trim()
        } else {
            title to ""
        }
    }

    private fun unescapeEntities(text: String): String = text
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&nbsp;", " ")

    private fun enc(value: String): String = URLEncoder.encode(value, StandardCharsets.UTF_8.name())
}

class NewsFeedRepository(
    private val httpClient: OkHttpClient = defaultClient(),
) {
    private val cache = mutableMapOf<String, NewsCacheEntry>()

    suspend fun fetchFeed(
        provider: NewsProvider,
        language: String = "en",
        country: String = "US",
        cacheMinutes: Int = 5,
        forceRefresh: Boolean = false,
    ): Result<List<NewsArticle>> = withContext(Dispatchers.IO) {
        val cacheKey = "${provider.id}|${language.lowercase()}|${country.uppercase()}"
        val cached = cache[cacheKey]
        if (!forceRefresh && NewsFeedParser.isCacheFresh(cached, cacheMinutes)) {
            return@withContext Result.success(cached!!.items)
        }
        val url = NewsFeedParser.buildFeedUrl(provider, language, country)
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 AriaBoost/1.0")
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}")
                }
                val xml = response.body.string()
                val items = NewsFeedParser.parseRss(xml)
                cache[cacheKey] = NewsCacheEntry(
                    cacheKey = cacheKey,
                    items = items,
                    fetchedAtMs = System.currentTimeMillis(),
                )
                items
            }
        }.recoverCatching { err ->
            cached?.items ?: throw err
        }
    }

    companion object {
        val CACHE_DURATION_OPTIONS_MINUTES: List<Int> = listOf(1, 5, 15, 30, 60, 180, 360, 720)

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(6, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
    }
}
