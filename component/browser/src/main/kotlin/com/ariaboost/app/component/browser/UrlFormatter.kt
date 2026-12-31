package com.ariaboost.app.component.browser

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import com.ariaboost.app.component.settings.UrlBoxDisplayMode

object UrlFormatter {
    private val SCHEME_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*:")

    fun normalizeInput(rawInput: String, searchEngineTemplate: String): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return "about:blank"
        if (trimmed.equals("about:blank", ignoreCase = true)) return "about:blank"
        if (SCHEME_REGEX.containsMatchIn(trimmed)) return trimmed
        if (!trimmed.contains(' ') && trimmed.contains('.') && !trimmed.startsWith('.')) {
            return "https://$trimmed"
        }
        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        return if (searchEngineTemplate.contains("%s")) {
            searchEngineTemplate.replace("%s", encoded)
        } else {
            "$searchEngineTemplate$encoded"
        }
    }

    fun formatForDisplay(
        url: String,
        title: String,
        mode: UrlBoxDisplayMode,
    ): String {
        if (url.isBlank() || url == "about:blank") return ""
        return when (mode) {
            UrlBoxDisplayMode.FULL_URL -> url
            UrlBoxDisplayMode.TITLE -> title.ifBlank { stripSchemeAndWww(url) }
            UrlBoxDisplayMode.DOMAIN -> extractHost(url) ?: url
            UrlBoxDisplayMode.DOMAIN_NO_WWW -> extractHost(url)?.removePrefix("www.") ?: url
            UrlBoxDisplayMode.URL_NO_SCHEME_WWW -> stripSchemeAndWww(url)
        }
    }

    fun extractHost(url: String): String? = runCatching {
        URI(url).host?.lowercase()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    fun stripSchemeAndWww(url: String): String {
        val noScheme = url
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
        return noScheme.removeSuffix("/")
    }

    fun isHttpOrHttps(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("http://") || lower.startsWith("https://")
    }
}
