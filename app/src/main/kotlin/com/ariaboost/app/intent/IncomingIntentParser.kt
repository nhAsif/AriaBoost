package com.ariaboost.app.intent

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.DownloadKind
import java.net.URI
import java.net.URLDecoder
import java.util.Locale

data class ParsedIncomingDownload(
    val url: String,
    val fileName: String = "",
    val saveDir: String = "",
    val headers: List<String> = emptyList(),
    val referer: String = "",
    val kind: DownloadKind = DownloadKind.URI,
)

object IncomingIntentParser {
    const val EXTRA_URL_LIST_DELIMITED = "url_list_delimited"
    const val EXTRA_URL_LIST_FILENAME = "url_list_delimited.filename"
    const val EXTRA_URL_LIST_DIR = "url_list_delimited.dir"
    const val EXTRA_HEADERS = "headers"

    // Priority order matches 1DM+ Downloader.smali filename extra lookup.
    private val fileNameExtraKeys = listOf(
        "extra_filename",
        "com.android.extra.filename",
        "filename",
        "song",
        "title",
        Intent.EXTRA_TEXT,
        Intent.EXTRA_SUBJECT,
        "text",
    )
    private val urlPrefixes = listOf(
        "http://",
        "https://",
        "ftp://",
        "sftp://",
        "magnet:",
        "1dmdownload:",
        "idmdownload:",
    )

    private val customSchemes = listOf("1dmdownload://", "idmdownload://", "1dmdownload:", "idmdownload:")
    private val lineSplitRegex = Regex("\\r?\\n")
    private val whitespaceRegex = Regex("\\s+")

    fun parseIntent(intent: Intent?): List<ParsedIncomingDownload> {
        if (intent == null) return emptyList()
        val extras = readStringExtrasCaseInsensitive(intent)
        val dataUri = intent.data?.toString()
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
            ?: extras[Intent.EXTRA_TEXT.lowercase(Locale.US)]
        val headersJson = extras["extra_headers"]
            ?: extras[EXTRA_HEADERS]
        val referer = extras["extra_referer"]
            ?: extras["referer"]
            ?: extras["referrer"]
            ?: ""
        val extraHeaders = buildList {
            (extras["extra_useragent"] ?: extras["user-agent"] ?: extras["useragent"])
                ?.takeIf { it.isNotBlank() }
                ?.let { add("User-Agent: ${it.trim()}") }
            (extras["extra_cookies"] ?: extras["cookies"] ?: extras["cookie"])
                ?.takeIf { it.isNotBlank() }
                ?.let { add("Cookie: ${it.trim()}") }
        }
        return parseRaw(
            dataUri = dataUri,
            sharedText = sharedText,
            urlListDelimited = intent.getStringExtra(EXTRA_URL_LIST_DELIMITED),
            fileNameListDelimited = intent.getStringExtra(EXTRA_URL_LIST_FILENAME),
            dirListDelimited = intent.getStringExtra(EXTRA_URL_LIST_DIR),
            headersJson = headersJson,
            referer = referer,
            extras = extras,
            extraHeaders = extraHeaders,
        )
    }

    fun parseRaw(
        dataUri: String? = null,
        sharedText: String? = null,
        urlListDelimited: String? = null,
        fileNameListDelimited: String? = null,
        dirListDelimited: String? = null,
        headersJson: String? = null,
        referer: String? = null,
        extras: Map<String, String> = emptyMap(),
        extraHeaders: List<String> = emptyList(),
    ): List<ParsedIncomingDownload> {
        val normalizedExtras = extras.entries.associate { (k, v) -> k.lowercase(Locale.US) to v }
        val parsedHeaders = parseHeadersJson(headersJson) + extraHeaders
        val resolvedReferer = referer?.trim().takeUnless { it.isNullOrEmpty() }
            ?: findRefererHeader(parsedHeaders)

        if (!urlListDelimited.isNullOrBlank()) {
            val urls = splitLines(urlListDelimited)
            val fileNames = splitLines(fileNameListDelimited.orEmpty())
            val dirs = splitLines(dirListDelimited.orEmpty())
            val sharedDir = if (dirs.size == 1) dirs.first() else null
            return urls.mapIndexedNotNull { index, raw ->
                val normalized = unwrapAndValidate(raw) ?: return@mapIndexedNotNull null
                ParsedIncomingDownload(
                    url = normalized,
                    fileName = fileNames.getOrNull(index).orEmpty(),
                    saveDir = sharedDir ?: dirs.getOrNull(index).orEmpty(),
                    headers = parsedHeaders,
                    referer = resolvedReferer,
                    kind = classifyKind(normalized),
                )
            }
        }

        if (!dataUri.isNullOrBlank()) {
            val normalized = unwrapAndValidate(dataUri) ?: return emptyList()
            val explicitFileName = fileNameListDelimited?.trim().takeUnless { it.isNullOrEmpty() }
                ?: resolveFileNameFromExtras(normalizedExtras, normalized)
            return listOf(
                ParsedIncomingDownload(
                    url = normalized,
                    fileName = explicitFileName,
                    saveDir = dirListDelimited?.trim().orEmpty(),
                    headers = parsedHeaders,
                    referer = resolvedReferer,
                    kind = classifyKind(normalized),
                ),
            )
        }

        if (!sharedText.isNullOrBlank()) {
            val direct = unwrapAndValidate(sharedText)
            if (direct != null) {
                return listOf(
                    ParsedIncomingDownload(
                        url = direct,
                        fileName = resolveFileNameFromExtras(normalizedExtras, direct),
                        headers = parsedHeaders,
                        referer = resolvedReferer,
                        kind = classifyKind(direct),
                    ),
                )
            }
            val extracted = sharedText
                .split(whitespaceRegex)
                .firstNotNullOfOrNull { unwrapAndValidate(it) }
                ?: return emptyList()
            return listOf(
                ParsedIncomingDownload(
                    url = extracted,
                    fileName = resolveFileNameFromExtras(normalizedExtras, extracted),
                    headers = parsedHeaders,
                    referer = resolvedReferer,
                    kind = classifyKind(extracted),
                ),
            )
        }

        return emptyList()
    }

    private fun readStringExtrasCaseInsensitive(intent: Intent): Map<String, String> {
        val bundle = runCatching { intent.extras }.getOrNull() ?: return emptyMap()
        val keys = runCatching { bundle.keySet() }.getOrNull() ?: return emptyMap()
        val result = LinkedHashMap<String, String>(keys.size)
        for (key in keys) {
            if (key.isNullOrBlank()) continue
            val value = runCatching { bundle.get(key) }.getOrNull()
            val text = when (value) {
                is String -> value
                is CharSequence -> value.toString()
                else -> continue
            }
            val trimmed = text.trim()
            if (trimmed.isNotEmpty()) {
                result[key.lowercase(Locale.US)] = trimmed
            }
        }
        return result
    }

    private fun resolveFileNameFromExtras(extras: Map<String, String>, url: String): String {
        if (extras.isEmpty()) return ""
        for (key in fileNameExtraKeys) {
            val raw = extras[key.lowercase(Locale.US)]?.trim() ?: continue
            if (raw.isEmpty()) continue
            if (raw.equals(url, ignoreCase = true)) continue
            val lower = raw.lowercase(Locale.US)
            if (urlPrefixes.any { lower.startsWith(it) }) continue
            // Skip plain text that looks like a share message containing a URL.
            if (raw.contains("://")) continue
            val sanitized = DownloadUtils.sanitizeFilename(raw, fallback = "")
            if (sanitized.isNotEmpty()) return sanitized
        }
        return ""
    }

    fun unwrapAndValidate(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        val lower = trimmed.lowercase(Locale.US)

        val unwrapped = if (customSchemes.any { lower.startsWith(it) }) {
            unwrapCustomScheme(trimmed) ?: return null
        } else {
            trimmed
        }

        if (!DownloadUtils.isAllowedScheme(unwrapped)) return null
        if (!isWellFormedUrl(unwrapped)) return null
        return unwrapped
    }

    private fun unwrapCustomScheme(raw: String): String? {
        val lower = raw.lowercase(Locale.US)
        val matchedPrefix = customSchemes.firstOrNull { lower.startsWith(it) } ?: return null
        val remainder = raw.substring(matchedPrefix.length).trim()
        if (remainder.isEmpty()) return null

        val queryPart = remainder.substringAfter('?', "")
        if (queryPart.isNotEmpty()) {
            val urlParam = queryPart.split('&')
                .firstOrNull { it.startsWith("url=", ignoreCase = true) }
                ?.substringAfter('=')
            if (!urlParam.isNullOrBlank()) {
                return decodeUrlComponent(urlParam).trim().ifEmpty { null }
            }
        }

        val decodedRemainder = if (remainder.contains("%3A", ignoreCase = true)) {
            decodeUrlComponent(remainder).trim()
        } else {
            remainder
        }
        return decodedRemainder.ifEmpty { null }
    }

    private fun isWellFormedUrl(url: String): Boolean {
        if (url.startsWith("magnet:", ignoreCase = true)) {
            return url.length > "magnet:".length && url.contains("xt=", ignoreCase = true)
        }
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.US) ?: return false
        if (scheme !in setOf("http", "https", "ftp", "sftp")) return false
        return !uri.host.isNullOrBlank()
    }

    private fun classifyKind(url: String): DownloadKind {
        if (url.startsWith("magnet:", ignoreCase = true)) return DownloadKind.MAGNET
        val cleanPath = url.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        return when {
            cleanPath.endsWith(".torrent") -> DownloadKind.TORRENT
            cleanPath.endsWith(".metalink") || cleanPath.endsWith(".meta4") -> DownloadKind.METALINK
            else -> DownloadKind.URI
        }
    }

    private fun splitLines(raw: String): List<String> = raw
        .split(lineSplitRegex)
        .map { it.trim() }
        .filter { it.isNotEmpty() }

    private fun decodeUrlComponent(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

    private fun findRefererHeader(headers: List<String>): String {
        val header = headers.firstOrNull { it.startsWith("referer:", ignoreCase = true) } ?: return ""
        return header.substringAfter(':').trim()
    }

    internal fun parseHeadersJson(rawJson: String?): List<String> {
        val trimmed = rawJson?.trim().orEmpty()
        if (trimmed.isEmpty()) return emptyList()
        return when {
            trimmed.startsWith('{') && trimmed.endsWith('}') -> parseJsonObjectHeaders(trimmed)
            trimmed.startsWith('[') && trimmed.endsWith(']') -> parseJsonArrayHeaders(trimmed)
            else -> emptyList()
        }
    }

    private fun parseJsonObjectHeaders(json: String): List<String> {
        val parser = SimpleJsonReader(json)
        val result = mutableListOf<String>()
        if (!parser.consume('{')) return emptyList()
        parser.skipWhitespace()
        if (parser.consume('}')) return emptyList()
        while (true) {
            val key = parser.readString() ?: break
            parser.skipWhitespace()
            if (!parser.consume(':')) break
            parser.skipWhitespace()
            val value = parser.readString() ?: break
            if (key.isNotBlank()) {
                result.add("${key.trim()}: ${value.trim()}")
            }
            parser.skipWhitespace()
            if (parser.consume('}')) break
            if (!parser.consume(',')) break
            parser.skipWhitespace()
        }
        return result
    }

    private fun parseJsonArrayHeaders(json: String): List<String> {
        val parser = SimpleJsonReader(json)
        val result = mutableListOf<String>()
        if (!parser.consume('[')) return emptyList()
        parser.skipWhitespace()
        if (parser.consume(']')) return emptyList()
        while (true) {
            val item = parser.readString()?.trim() ?: break
            if (item.isNotEmpty()) result.add(item)
            parser.skipWhitespace()
            if (parser.consume(']')) break
            if (!parser.consume(',')) break
            parser.skipWhitespace()
        }
        return result
    }

    private class SimpleJsonReader(private val input: String) {
        private var pos = 0

        fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        fun consume(expected: Char): Boolean {
            skipWhitespace()
            if (pos < input.length && input[pos] == expected) {
                pos++
                return true
            }
            return false
        }

        fun readString(): String? {
            skipWhitespace()
            if (pos >= input.length || input[pos] != '"') return null
            pos++
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= input.length) return null
                        when (val esc = input[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > input.length) return null
                                val hex = input.substring(pos, pos + 4)
                                val code = hex.toIntOrNull(16) ?: return null
                                sb.append(code.toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            return null
        }
    }

    fun setDownloaderUrlHandlerEnabled(
        context: Context,
        aliasComponentName: ComponentName,
        enabled: Boolean,
    ) {
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        context.packageManager.setComponentEnabledSetting(
            aliasComponentName,
            state,
            PackageManager.DONT_KILL_APP,
        )
    }
}
