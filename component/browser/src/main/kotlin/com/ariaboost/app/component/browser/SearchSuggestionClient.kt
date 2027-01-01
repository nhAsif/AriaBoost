package com.ariaboost.app.component.browser

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class SearchSuggestionItem(
    val title: String,
    val subtitle: String = "",
    val url: String? = null,
    val isBookmark: Boolean = false,
    val isBookmarklet: Boolean = false,
)

class SearchSuggestionClient(
    private val httpClient: OkHttpClient = defaultClient(),
) {
    /**
     * Fetches remote suggestions for [query]. Cancelling the caller's coroutine cancels
     * the underlying OkHttp Call immediately so stale typing requests never overwrite UI.
     */
    suspend fun fetchSuggestions(
        provider: SearchSuggestionProvider,
        query: String,
        languageCode: String = Locale.getDefault().language.ifBlank { "en" },
        maxResults: Int = 8,
    ): List<String> = withContext(Dispatchers.IO) {
        val url = SearchEngineCatalog.buildSuggestionUrl(provider, query, languageCode) ?: return@withContext emptyList()
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json, text/xml;q=0.9")
            .build()

        val body = executeCancellable(request) ?: return@withContext emptyList()
        SearchSuggestionParser.parse(provider, body, maxResults)
    }

    private suspend fun executeCancellable(request: Request): String? =
        suspendCancellableCoroutine { cont ->
            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resume(null)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        if (!res.isSuccessful) {
                            if (cont.isActive) cont.resume(null)
                            return
                        }
                        val text = runCatching { res.body.string() }.getOrNull()
                        if (cont.isActive) cont.resume(text)
                    }
                }
            })
        }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(4, TimeUnit.SECONDS)
            .readTimeout(4, TimeUnit.SECONDS)
            .build()
    }
}

object SearchSuggestionParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val googleXmlRegex = Regex("""<suggestion\s+data="([^"]+)"""")

    fun parse(
        provider: SearchSuggestionProvider,
        payload: String,
        maxResults: Int = 8,
    ): List<String> {
        if (payload.isBlank() || provider == SearchSuggestionProvider.NONE) return emptyList()
        val raw = runCatching {
            when (provider) {
                SearchSuggestionProvider.GOOGLE -> parseGoogleXml(payload)
                SearchSuggestionProvider.DUCKDUCKGO -> parseDuckDuckGo(payload)
                SearchSuggestionProvider.BAIDU -> parseBaidu(payload)
                SearchSuggestionProvider.BRAVE -> parseBrave(payload)
                SearchSuggestionProvider.YAHOO -> parseYahoo(payload)
                SearchSuggestionProvider.AOL -> parseAol(payload)
                SearchSuggestionProvider.NONE -> emptyList()
            }
        }.getOrDefault(emptyList())

        return raw
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(maxResults)
    }

    private fun parseGoogleXml(xml: String): List<String> =
        googleXmlRegex.findAll(xml).map { decodeXmlEntities(it.groupValues[1]) }.toList()

    private fun parseDuckDuckGo(payload: String): List<String> {
        val array = json.parseToJsonElement(payload) as? JsonArray ?: return emptyList()
        return array.mapNotNull { elem ->
            (elem as? JsonObject)?.get("phrase")?.jsonPrimitive?.contentOrNull
        }
    }

    private fun parseBaidu(payload: String): List<String> {
        val obj = json.parseToJsonElement(payload).jsonObject
        val g = obj["g"] as? JsonArray ?: return emptyList()
        return g.mapNotNull { elem ->
            (elem as? JsonObject)?.get("q")?.jsonPrimitive?.contentOrNull
        }
    }

    private fun parseBrave(payload: String): List<String> {
        val root = json.parseToJsonElement(payload)
        if (root is JsonArray && root.size >= 2) {
            val second = root[1] as? JsonArray ?: return emptyList()
            return second.mapNotNull { item ->
                when (item) {
                    is JsonObject -> item["q"]?.jsonPrimitive?.contentOrNull
                    else -> runCatching { item.jsonPrimitive.contentOrNull }.getOrNull()
                }
            }
        }
        return emptyList()
    }

    private fun parseYahoo(payload: String): List<String> {
        val obj = json.parseToJsonElement(payload).jsonObject
        val results = obj["gossip"]?.jsonObject?.get("results") as? JsonArray ?: return emptyList()
        return results.mapNotNull { elem ->
            (elem as? JsonObject)?.get("key")?.jsonPrimitive?.contentOrNull
        }
    }

    private fun parseAol(payload: String): List<String> {
        val obj = json.parseToJsonElement(payload).jsonObject
        val list = obj["s"] as? JsonArray ?: return emptyList()
        return list.mapNotNull { elem ->
            (elem as? JsonObject)?.get("k")?.jsonPrimitive?.contentOrNull
        }
    }

    private fun decodeXmlEntities(value: String): String = value
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")

    /**
     * Combines remote search suggestions with matching bookmarks and bookmarklets,
     * respecting the "Exclude bookmarks" and "Allow bookmarklets" toggles.
     */
    fun mergeWithBookmarks(
        query: String,
        remoteSuggestions: List<String>,
        bookmarks: List<BookmarkEntity>,
        excludeBookmarks: Boolean,
        allowBookmarklets: Boolean,
        maxBookmarks: Int = 5,
    ): List<SearchSuggestionItem> {
        val q = query.trim().lowercase()
        val results = mutableListOf<SearchSuggestionItem>()

        if (!excludeBookmarks && q.isNotEmpty()) {
            val matching = bookmarks.asSequence()
                .filter { !it.isFolder && it.url.isNotBlank() }
                .filter { bm ->
                    val isBookmarklet = bm.url.trimStart().startsWith("javascript:", ignoreCase = true)
                    if (isBookmarklet && !allowBookmarklets) return@filter false
                    bm.title.lowercase().contains(q) || bm.url.lowercase().contains(q)
                }
                .take(maxBookmarks)
                .toList()

            matching.forEach { bm ->
                val isBookmarklet = bm.url.trimStart().startsWith("javascript:", ignoreCase = true)
                results.add(
                    SearchSuggestionItem(
                        title = bm.title.ifBlank { bm.url },
                        subtitle = bm.url,
                        url = bm.url,
                        isBookmark = !isBookmarklet,
                        isBookmarklet = isBookmarklet,
                    ),
                )
            }
        }

        remoteSuggestions.forEach { text ->
            results.add(SearchSuggestionItem(title = text))
        }

        return results
    }
}
