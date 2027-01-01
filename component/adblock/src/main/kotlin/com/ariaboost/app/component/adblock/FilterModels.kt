package com.ariaboost.app.component.adblock

import kotlinx.serialization.Serializable

enum class FilterResourceType(val bit: Int, val label: String) {
    UNKNOWN(1 shl 0, "Unknown"),
    DOCUMENT(1 shl 1, "Webpage"),
    SUBDOCUMENT(1 shl 2, "IFrame"),
    SCRIPT(1 shl 3, "JS"),
    STYLESHEET(1 shl 4, "CSS"),
    IMAGE(1 shl 5, "Image"),
    MEDIA(1 shl 6, "Audio/Video"),
    AUDIO(1 shl 7, "Audio"),
    VIDEO(1 shl 8, "Video"),
    FONT(1 shl 9, "Font"),
    XHR(1 shl 10, "Ajax"),
    WEBSOCKET(1 shl 11, "WebSocket"),
    POPUP(1 shl 12, "Popup"),
    NEW_TAB(1 shl 13, "New Tab"),
    DOWNLOAD(1 shl 14, "Download"),
    LOAD_URL(1 shl 15, "Load URL");

    companion object {
        const val ALL_MASK: Int = 0x7FFF_FFFF

        fun fromOption(token: String): FilterResourceType? = when (token.lowercase()) {
            "document", "doc" -> DOCUMENT
            "subdocument", "frame", "iframe" -> SUBDOCUMENT
            "script" -> SCRIPT
            "stylesheet", "css" -> STYLESHEET
            "image", "img" -> IMAGE
            "media" -> MEDIA
            "audio" -> AUDIO
            "video" -> VIDEO
            "font" -> FONT
            "xmlhttprequest", "xhr", "fetch" -> XHR
            "websocket", "ws" -> WEBSOCKET
            "popup" -> POPUP
            "other" -> UNKNOWN
            else -> null
        }

        fun guessFromUrl(url: String, mimeHint: String? = null, isMainFrame: Boolean = false): FilterResourceType {
            if (isMainFrame) return DOCUMENT
            val lowerMime = mimeHint.orEmpty().lowercase()
            when {
                lowerMime.startsWith("image/") -> return IMAGE
                lowerMime.startsWith("video/") -> return VIDEO
                lowerMime.startsWith("audio/") -> return AUDIO
                lowerMime.contains("javascript") -> return SCRIPT
                lowerMime.contains("text/css") -> return STYLESHEET
                lowerMime.contains("font") -> return FONT
                lowerMime.contains("text/html") -> return SUBDOCUMENT
            }
            val path = url.substringBefore('?').substringBefore('#').lowercase()
            val ext = path.substringAfterLast('.', "")
            return when (ext) {
                "js", "mjs", "cjs" -> SCRIPT
                "css" -> STYLESHEET
                "png", "jpg", "jpeg", "gif", "webp", "svg", "ico", "avif", "bmp" -> IMAGE
                "mp3", "m4a", "aac", "ogg", "opus", "wav", "flac" -> AUDIO
                "mp4", "webm", "mkv", "m3u8", "mpd", "ts", "mov" -> VIDEO
                "woff", "woff2", "ttf", "otf", "eot" -> FONT
                "json", "xml" -> XHR
                else -> if (url.startsWith("ws://", true) || url.startsWith("wss://", true)) WEBSOCKET else UNKNOWN
            }
        }
    }
}

enum class FilterListType {
    ADBLOCK,
    HOSTS,
    MANUAL,
    MANUAL_HIGH_PRIORITY,
}

@Serializable
data class FilterListSource(
    val id: String,
    val name: String,
    val url: String,
    val type: FilterListType,
    val enabled: Boolean = true,
    val ruleCount: Int = 0,
    val lastUpdatedMs: Long = 0L,
    val lastError: String? = null,
    val isDefault: Boolean = false,
)

@Serializable
data class ManualFilterEntry(
    val id: String,
    val rule: String,
    val highPriority: Boolean = false,
    val enabled: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis(),
    val note: String = "",
)

@Serializable
data class BadFilterEntry(
    val id: String,
    val rule: String,
    val sourceName: String = "",
    val reason: String = "Disabled by user",
    val disabledAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class WhitelistEntry(
    val domain: String,
    val hostsWhitelist: Boolean = false,
    val addedAtMs: Long = System.currentTimeMillis(),
)

@Serializable
data class CosmeticHideRule(
    val id: String,
    val domains: List<String> = emptyList(),
    val selector: String,
    val enabled: Boolean = true,
    val isException: Boolean = false,
    val sourceName: String = "Manual",
    val rawRule: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class NetworkRule(
    val id: Int,
    val pattern: String,
    val isDomainAnchor: Boolean = false,
    val isLeftAnchor: Boolean = false,
    val isRightAnchor: Boolean = false,
    val isException: Boolean = false,
    val isImportant: Boolean = false,
    val isHighPriorityManual: Boolean = false,
    val thirdPartyOnly: Boolean = false,
    val firstPartyOnly: Boolean = false,
    val typeMask: Int = 0, // 0 = all types
    val invertedTypeMask: Int = 0,
    val includeDomains: List<String> = emptyList(),
    val excludeDomains: List<String> = emptyList(),
    val redirectResource: String? = null,
    val sourceIndex: Int = 0,
    val rawLineIndex: Int = -1,
)

data class ScriptletRule(
    val domains: List<String>,
    val excludeDomains: List<String>,
    val name: String,
    val args: List<String>,
    val isException: Boolean = false,
    val sourceName: String = "",
    val rawRule: String = "",
)

enum class MatchAction {
    NONE,
    BLOCK,
    ALLOW,
    WHITELISTED,
    REDIRECT,
}

data class MatchResult(
    val action: MatchAction,
    val redirectResource: String? = null,
    val sourceName: String = "",
    val rawRule: String = "",
    val isHostsRule: Boolean = false,
    val isHighPriority: Boolean = false,
) {
    val isBlocked: Boolean get() = action == MatchAction.BLOCK
    val isRedirected: Boolean get() = action == MatchAction.REDIRECT
    val isAllowed: Boolean get() = action == MatchAction.ALLOW || action == MatchAction.WHITELISTED || action == MatchAction.NONE

    companion object {
        val NONE = MatchResult(MatchAction.NONE)
    }
}

sealed interface FilterRebuildState {
    data object Idle : FilterRebuildState
    data class Running(val progress: Float, val message: String) : FilterRebuildState
    data class Completed(val ruleCount: Int, val hostsCount: Int, val durationMs: Long) : FilterRebuildState
    data class Failed(val error: String) : FilterRebuildState
}

object AdblockDomainUtils {
    private val TWO_PART_TLDS = setOf(
        "co.uk", "org.uk", "ac.uk", "gov.uk", "co.jp", "ne.jp", "or.jp",
        "com.au", "net.au", "org.au", "co.in", "net.in", "org.in",
        "com.br", "com.mx", "com.cn", "co.nz", "co.za", "co.kr",
    )

    fun extractHost(urlOrHost: String): String {
        if (urlOrHost.isBlank()) return ""
        val trimmed = urlOrHost.trim()
        val afterScheme = trimmed.substringAfter("://", trimmed)
        val authority = afterScheme
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringAfterLast('@')
        val host = if (authority.startsWith("[")) {
            authority.substringBefore(']').removePrefix("[")
        } else {
            authority.substringBefore(':')
        }
        return host.trim().trimEnd('.').lowercase()
    }

    fun normalizeDomain(input: String): String =
        extractHost(input).removePrefix("www.")

    fun registrableDomain(host: String): String {
        val clean = host.trim().trimEnd('.').lowercase()
        if (clean.isEmpty() || clean.all { it.isDigit() || it == '.' }) return clean
        val parts = clean.split('.')
        if (parts.size <= 2) return clean
        val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
        return if (lastTwo in TWO_PART_TLDS && parts.size >= 3) {
            "${parts[parts.size - 3]}.$lastTwo"
        } else {
            lastTwo
        }
    }

    fun isSameParty(requestHost: String, pageHost: String): Boolean {
        if (requestHost.isEmpty() || pageHost.isEmpty()) return true
        return registrableDomain(requestHost) == registrableDomain(pageHost)
    }

    fun domainMatches(host: String, ruleDomain: String): Boolean {
        if (host.isEmpty() || ruleDomain.isEmpty()) return false
        return host == ruleDomain || host.endsWith(".$ruleDomain")
    }

    fun forEachParentDomain(host: String, block: (String) -> Unit) {
        if (host.isEmpty()) return
        var current = host
        while (true) {
            block(current)
            val dot = current.indexOf('.')
            if (dot < 0 || dot == current.lastIndex) break
            current = current.substring(dot + 1)
        }
    }

    fun isCloudflareChallengeUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains("/cdn-cgi/challenge-platform") ||
            lower.contains("challenges.cloudflare.com") ||
            lower.contains("__cf_chl_") ||
            lower.contains("cf-turnstile")
    }
}
