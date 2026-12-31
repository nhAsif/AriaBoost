package com.ariaboost.app.component.extractors

import com.ariaboost.app.common.utils.DownloadUtils
import java.net.URI
import java.util.Locale

data class ExtractedLink(
    val url: String,
    val sourceTag: String,
    val isNavigationLink: Boolean,
    val isStream: Boolean = false,
    val suggestedName: String = "",
)

object HtmlLinkParser {
    private val anchorRegex = Regex(
        """<a\b[^>]*\bhref\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""",
        RegexOption.IGNORE_CASE,
    )
    private val imgSrcRegex = Regex(
        """<img\b[^>]*\b(?:src|data-src|data-original)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""",
        RegexOption.IGNORE_CASE,
    )
    private val mediaSrcRegex = Regex(
        """<(video|audio|source)\b[^>]*\b(?:src|data-src)\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""",
        RegexOption.IGNORE_CASE,
    )
    private val videoPosterRegex = Regex(
        """<video\b[^>]*\bposter\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s>]+))""",
        RegexOption.IGNORE_CASE,
    )
    private val srcsetAttrRegex = Regex(
        """\bsrcset\s*=\s*(?:"([^"]*)"|'([^']*)')""",
        RegexOption.IGNORE_CASE,
    )
    private val cssUrlRegex = Regex(
        """url\(\s*["']?([^"')]+)["']?\s*\)""",
        RegexOption.IGNORE_CASE,
    )
    private val streamUrlRegex = Regex(
        """https?://[^\s"'<>\\]+?\.(?:m3u8|mpd)(?:\?[^\s"'<>\\]*)?""",
        RegexOption.IGNORE_CASE,
    )
    private val htmlEntityRegex = Regex("""&amp;""", RegexOption.IGNORE_CASE)

    private val videoExts = setOf("mp4", "mkv", "webm", "avi", "mov", "flv", "wmv", "m4v", "3gp", "ts")
    private val audioExts = setOf("mp3", "m4a", "flac", "wav", "ogg", "aac", "opus", "wma")
    private val imageExts = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "svg", "avif", "ico")
    private val docExts = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "epub", "csv", "md")
    private val archiveExts = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso")
    private val appExts = setOf("apk", "apks", "xapk", "exe", "msi", "dmg", "deb")
    private val streamExts = setOf("m3u8", "mpd")
    private val pageExts = setOf("html", "htm", "php", "asp", "aspx", "jsp")

    fun extract(html: String, baseUrl: String): List<ExtractedLink> {
        val results = ArrayList<ExtractedLink>()
        val seen = HashSet<String>()

        fun emit(raw: String, tag: String, isNav: Boolean, isStream: Boolean = false) {
            val resolved = resolveUrl(baseUrl, raw) ?: return
            if (!DownloadUtils.isAllowedScheme(resolved)) return
            val normalized = normalizeUrl(resolved)
            if (seen.add(normalized)) {
                results.add(
                    ExtractedLink(
                        url = normalized,
                        sourceTag = tag,
                        isNavigationLink = isNav,
                        isStream = isStream || isStreamUrl(normalized),
                    ),
                )
            }
        }

        anchorRegex.findAll(html).forEach { m ->
            val raw = firstNonEmpty(m, 1, 2, 3) ?: return@forEach
            val resolved = resolveUrl(baseUrl, raw) ?: return@forEach
            val ext = extensionOf(resolved)
            val isLikelyFile = ext.isNotEmpty() && ext !in pageExts
            emit(resolved, "a", isNav = !isLikelyFile, isStream = ext in streamExts)
        }

        imgSrcRegex.findAll(html).forEach { m ->
            val raw = firstNonEmpty(m, 1, 2, 3) ?: return@forEach
            emit(raw, "img", isNav = false)
        }

        mediaSrcRegex.findAll(html).forEach { m ->
            val tag = m.groupValues[1].lowercase(Locale.US)
            val raw = firstNonEmpty(m, 2, 3, 4) ?: return@forEach
            emit(raw, tag, isNav = false, isStream = isStreamUrl(raw))
        }

        videoPosterRegex.findAll(html).forEach { m ->
            val raw = firstNonEmpty(m, 1, 2, 3) ?: return@forEach
            emit(raw, "poster", isNav = false)
        }

        srcsetAttrRegex.findAll(html).forEach { m ->
            val srcset = firstNonEmpty(m, 1, 2) ?: return@forEach
            srcset.split(',').forEach { candidate ->
                val urlPart = candidate.trim().substringBefore(' ').trim()
                if (urlPart.isNotEmpty()) emit(urlPart, "srcset", isNav = false)
            }
        }

        cssUrlRegex.findAll(html).forEach { m ->
            val raw = m.groupValues[1].trim()
            if (raw.isNotEmpty() && !raw.startsWith("data:", ignoreCase = true)) {
                emit(raw, "css", isNav = false)
            }
        }

        streamUrlRegex.findAll(html).forEach { m ->
            emit(m.value, "stream", isNav = false, isStream = true)
        }

        return results
    }

    fun resolveUrl(baseUrl: String, raw: String): String? {
        val cleaned = htmlEntityRegex.replace(raw.trim(), "&")
        if (cleaned.isEmpty()) return null
        if (cleaned.startsWith("#") ||
            cleaned.startsWith("javascript:", ignoreCase = true) ||
            cleaned.startsWith("mailto:", ignoreCase = true) ||
            cleaned.startsWith("tel:", ignoreCase = true) ||
            cleaned.startsWith("data:", ignoreCase = true) ||
            cleaned.startsWith("blob:", ignoreCase = true)
        ) {
            return null
        }
        return runCatching {
            val base = URI(baseUrl.trim())
            val resolved = if (cleaned.startsWith("//")) {
                URI("${base.scheme ?: "https"}:$cleaned")
            } else {
                base.resolve(cleaned)
            }
            resolved.toString()
        }.getOrNull()
    }

    fun normalizeUrl(rawUrl: String): String {
        val withoutFragment = rawUrl.trim().substringBefore('#')
        return runCatching {
            val uri = URI(withoutFragment)
            val scheme = uri.scheme?.lowercase(Locale.US) ?: return withoutFragment
            val host = uri.host?.lowercase(Locale.US) ?: return withoutFragment
            val port = if ((scheme == "http" && uri.port == 80) || (scheme == "https" && uri.port == 443)) {
                -1
            } else {
                uri.port
            }
            URI(scheme, uri.userInfo, host, port, uri.path?.ifEmpty { "/" }, uri.query, null).toString()
        }.getOrDefault(withoutFragment)
    }

    fun sameHost(urlA: String, urlB: String): Boolean {
        val hostA = runCatching { URI(urlA).host?.lowercase(Locale.US) }.getOrNull() ?: return false
        val hostB = runCatching { URI(urlB).host?.lowercase(Locale.US) }.getOrNull() ?: return false
        return hostA == hostB || hostA == "www.$hostB" || hostB == "www.$hostA"
    }

    fun extensionOf(url: String): String {
        val path = runCatching { URI(url).path }.getOrNull() ?: url.substringBefore('?').substringBefore('#')
        val segment = path.substringAfterLast('/')
        val dot = segment.lastIndexOf('.')
        if (dot <= 0 || dot == segment.lastIndex) return ""
        val ext = segment.substring(dot + 1).lowercase(Locale.US)
        return if (ext.length in 1..8 && ext.all { it.isLetterOrDigit() }) ext else ""
    }

    fun isStreamUrl(url: String): Boolean = extensionOf(url) in streamExts

    fun classify(extension: String, mimeType: String = "", isStream: Boolean = false): GrabbedItemType {
        val ext = extension.lowercase(Locale.US)
        val mime = mimeType.lowercase(Locale.US)
        return when {
            isStream || ext in streamExts || mime.contains("mpegurl") || mime.contains("dash+xml") -> GrabbedItemType.STREAM
            ext in videoExts || mime.startsWith("video/") -> GrabbedItemType.VIDEO
            ext in audioExts || mime.startsWith("audio/") -> GrabbedItemType.AUDIO
            ext in imageExts || mime.startsWith("image/") -> GrabbedItemType.IMAGE
            ext in docExts || mime == "application/pdf" || mime.startsWith("text/") -> GrabbedItemType.DOCUMENT
            ext in archiveExts || mime.contains("zip") || mime.contains("compressed") || mime.contains("tar") -> GrabbedItemType.ARCHIVE
            ext in appExts || mime.contains("android.package-archive") -> GrabbedItemType.APP
            ext in pageExts || mime.contains("text/html") -> GrabbedItemType.PAGE
            else -> GrabbedItemType.OTHER
        }
    }

    private fun firstNonEmpty(match: MatchResult, vararg indices: Int): String? {
        for (i in indices) {
            val v = match.groupValues.getOrNull(i)
            if (!v.isNullOrBlank()) return v
        }
        return null
    }
}
