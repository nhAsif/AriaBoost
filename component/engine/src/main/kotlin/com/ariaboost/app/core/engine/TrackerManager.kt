package com.ariaboost.app.component.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URI
import java.util.concurrent.TimeUnit

object TrackerManager {
    private val ALLOWED_SCHEMES = setOf("udp", "http", "https", "ws", "wss")
    private const val MAX_TRACKER_LIST_BYTES = 1_048_576L // 1 MB

    private val defaultHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Parses a plain-text tracker list separated by newlines or commas.
     * Strips `#` and `//` comments, blank lines, and invalid tracker URIs.
     * Deduplicates while preserving original order.
     */
    fun parseTrackerList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        raw.lineSequence()
            .flatMap { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) {
                    emptySequence()
                } else {
                    trimmed.split(',').asSequence()
                }
            }
            .map { it.trim() }
            .filter { isValidTrackerUrl(it) }
            .forEach { seen.add(it) }
        return seen.toList()
    }

    fun isValidTrackerUrl(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || trimmed.length > 512) return false
        if (trimmed.any { it.isWhitespace() }) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme !in ALLOWED_SCHEMES) return false
        return !uri.host.isNullOrBlank()
    }

    fun mergeTrackers(existing: List<String>, additions: List<String>): List<String> {
        val seen = LinkedHashSet<String>()
        existing.forEach { t -> if (isValidTrackerUrl(t)) seen.add(t.trim()) }
        additions.forEach { t -> if (isValidTrackerUrl(t)) seen.add(t.trim()) }
        return seen.toList()
    }

    fun formatTrackers(trackers: List<String>): String =
        trackers.distinct().joinToString("\n")

    /**
     * Downloads a plain-text tracker list from [url] and returns validated tracker URIs.
     */
    suspend fun fetchTrackerList(
        url: String,
        client: OkHttpClient = defaultHttpClient,
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = url.trim()
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase()
            if (scheme != "https" && scheme != "http") {
                throw IllegalArgumentException("Tracker list URL must use http:// or https://")
            }
            val request = Request.Builder()
                .url(trimmed)
                .header("User-Agent", "AriaBoost/1.0")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IOException("Server returned HTTP ${response.code}")
                }
                val body = response.body ?: throw IOException("Empty response body")
                val len = body.contentLength()
                if (len > MAX_TRACKER_LIST_BYTES) {
                    throw IOException("Tracker list exceeds 1 MB limit")
                }
                val text = body.string()
                if (text.length > MAX_TRACKER_LIST_BYTES) {
                    throw IOException("Tracker list exceeds 1 MB limit")
                }
                parseTrackerList(text)
            }
        }
    }
}
