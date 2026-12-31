package com.ariaboost.app.component.extractors

import com.ariaboost.app.common.utils.DownloadUtils
import java.net.URI
import java.util.UUID

enum class SocialPlatform(val label: String) {
    FACEBOOK("Facebook"),
    INSTAGRAM("Instagram"),
    TWITTER_X("X / Twitter"),
    TIKTOK("TikTok"),
    REDDIT("Reddit"),
    PINTEREST("Pinterest"),
    GENERIC("Social Media"),
}

data class SocialMediaItem(
    val id: String,
    val url: String,
    val fileName: String,
    val title: String,
    val platform: SocialPlatform,
    val isVideo: Boolean,
    val thumbnailUrl: String = "",
    val sizeBytes: Long = -1L,
    val qualityLabel: String = "",
    val selected: Boolean = true,
)

object SocialPostExtractor {
    private val ogTitleRegex = Regex(
        """<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val ogVideoRegex = Regex(
        """<meta[^>]+property=["']og:video(?::secure_url)?["'][^>]+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val ogImageRegex = Regex(
        """<meta[^>]+property=["']og:image["'][^>]+content=["']([^"']+)["']""",
        RegexOption.IGNORE_CASE,
    )
    private val jsonVideoUrlRegex = Regex(
        """"(?:video_url|playable_url|browser_native_hd_url|browser_native_sd_url|contentUrl)"\s*:\s*"(https?:[^"]+)"""",
        RegexOption.IGNORE_CASE,
    )
    private val jsonImageUrlRegex = Regex(
        """"(?:display_url|image_url)"\s*:\s*"(https?:[^"]+)"""",
        RegexOption.IGNORE_CASE,
    )

    fun detectPlatform(url: String): SocialPlatform {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull().orEmpty()
        return when {
            host.contains("facebook.com") || host.contains("fb.watch") || host.contains("fb.com") -> SocialPlatform.FACEBOOK
            host.contains("instagram.com") -> SocialPlatform.INSTAGRAM
            host.contains("twitter.com") || host.contains("x.com") -> SocialPlatform.TWITTER_X
            host.contains("tiktok.com") -> SocialPlatform.TIKTOK
            host.contains("reddit.com") || host.contains("redd.it") -> SocialPlatform.REDDIT
            host.contains("pinterest.") || host.contains("pin.it") -> SocialPlatform.PINTEREST
            else -> SocialPlatform.GENERIC
        }
    }

    fun extractFromHtml(html: String, pageUrl: String): List<SocialMediaItem> {
        val platform = detectPlatform(pageUrl)
        val title = ogTitleRegex.find(html)?.groupValues?.getOrNull(1)?.let(::unescapeHtml).orEmpty()
        val thumbnail = ogImageRegex.find(html)?.groupValues?.getOrNull(1)?.let(::unescapeHtml).orEmpty()
        val seen = HashSet<String>()
        val items = ArrayList<SocialMediaItem>()

        fun addItem(rawUrl: String, isVideo: Boolean, quality: String = "") {
            val cleaned = unescapeJsonUrl(rawUrl)
            if (!DownloadUtils.isAllowedScheme(cleaned)) return
            if (!seen.add(cleaned)) return
            val ext = HtmlLinkParser.extensionOf(cleaned).ifBlank { if (isVideo) "mp4" else "jpg" }
            val fallbackName = DownloadUtils.extractFilenameFromUrl(cleaned).ifBlank {
                "${platform.name.lowercase()}_${items.size + 1}.$ext"
            }
            items.add(
                SocialMediaItem(
                    id = UUID.randomUUID().toString(),
                    url = cleaned,
                    fileName = fallbackName,
                    title = title,
                    platform = platform,
                    isVideo = isVideo,
                    thumbnailUrl = thumbnail,
                    qualityLabel = quality,
                ),
            )
        }

        jsonVideoUrlRegex.findAll(html).forEach { m ->
            val raw = m.value.lowercase()
            val quality = when {
                raw.contains("_hd_") -> "HD"
                raw.contains("_sd_") -> "SD"
                else -> ""
            }
            addItem(m.groupValues[1], isVideo = true, quality = quality)
        }
        ogVideoRegex.findAll(html).forEach { m ->
            addItem(m.groupValues[1], isVideo = true)
        }
        jsonImageUrlRegex.findAll(html).forEach { m ->
            addItem(m.groupValues[1], isVideo = false)
        }
        if (items.isEmpty() && thumbnail.isNotBlank()) {
            addItem(thumbnail, isVideo = false)
        }

        return items
    }

    fun resolveFileName(item: SocialMediaItem, useTitleAsFilename: Boolean): String {
        if (!useTitleAsFilename || item.title.isBlank()) {
            return DownloadUtils.sanitizeFilename(item.fileName, if (item.isVideo) "video.mp4" else "image.jpg")
        }
        val ext = HtmlLinkParser.extensionOf(item.fileName)
            .ifBlank { HtmlLinkParser.extensionOf(item.url) }
            .ifBlank { if (item.isVideo) "mp4" else "jpg" }
        val safeTitle = DownloadUtils.sanitizeFilename(item.title, "post")
        val base = if (safeTitle.endsWith(".$ext", ignoreCase = true)) safeTitle else "$safeTitle.$ext"
        return DownloadUtils.sanitizeFilename(base, "post.$ext")
    }

    private fun unescapeHtml(value: String): String = value
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .trim()

    private fun unescapeJsonUrl(value: String): String = unescapeHtml(
        value
            .replace("\\/", "/")
            .replace("\\u0025", "%")
            .replace("\\u0026", "&")
            .replace("\\u003D", "=")
            .replace("\\u003d", "="),
    )
}
