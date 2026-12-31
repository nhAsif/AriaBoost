package com.ariaboost.app.component.browser

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.net.URI

@Serializable
data class UrlToAppRule(
    val pattern: String,
    val packages: List<String>,
    val enabled: Boolean = true,
    val priority: Int = 0,
)

/**
 * Resolves URLs to external Android package priority lists.
 * Supports exact host matches, wildcard `*.domain` matches, and custom intent schemes.
 * Default rules are reused from 1DM's `assets/domain_app_mapping.txt`.
 */
object UrlToAppMatcher {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    val DEFAULT_RULES: List<UrlToAppRule> = listOf(
        UrlToAppRule(
            pattern = "*.youtube.com",
            packages = listOf(
                "app.revanced.android.youtube",
                "app.revanced.android.apps.youtube.music",
                "org.polymorphicshade.newpipe",
                "org.schabi.newpipe",
                "ussr.razar.youtube_dl",
                "com.google.android.youtube",
            ),
            priority = 10,
        ),
        UrlToAppRule(
            pattern = "*.reddit.com",
            packages = listOf(
                "com.reddit.frontpage",
                "com.rubenmayayo.reddit",
                "com.onelouder.baconreader",
                "com.laurencedawson.reddit_sync",
                "free.reddit.news",
                "ml.docilealligator.infinityforreddit",
                "reddit.news",
            ),
            priority = 10,
        ),
        UrlToAppRule(
            pattern = "reddit",
            packages = listOf(
                "com.reddit.frontpage",
                "com.rubenmayayo.reddit",
                "com.onelouder.baconreader",
                "com.laurencedawson.reddit_sync",
                "free.reddit.news",
                "ml.docilealligator.infinityforreddit",
                "reddit.news",
            ),
            priority = 5,
        ),
        UrlToAppRule(
            pattern = "*.twitter.com",
            packages = listOf(
                "com.robertodoering.harpy.free",
                "io.friendly.twitter",
                "it.mvilla.android.fenix2",
                "com.nick.mowen.albatross",
                "com.jonjomckay.fritter",
                "com.twitter.android",
            ),
            priority = 10,
        ),
        UrlToAppRule(
            pattern = "*.facebook.com",
            packages = listOf(
                "com.pitchedapps.frost",
                "com.creativetrends.simple.app",
                "com.facebook.katana",
                "com.facebook.lite",
            ),
            priority = 10,
        ),
        UrlToAppRule(
            pattern = "t.me",
            packages = listOf("org.telegram.messenger", "org.telegram.plus", "ellipi.messenger"),
            priority = 10,
        ),
        UrlToAppRule(
            pattern = "telegram.me",
            packages = listOf("org.telegram.messenger", "org.telegram.plus", "ellipi.messenger"),
            priority = 10,
        ),
    )

    fun match(url: String, rules: List<UrlToAppRule>): UrlToAppRule? {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase()?.removePrefix("www.").orEmpty()

        val active = rules
            .filter { it.enabled && it.packages.isNotEmpty() }
            .sortedWith(
                compareByDescending<UrlToAppRule> { it.priority }
                    .thenByDescending { specificity(it.pattern) },
            )

        return active.firstOrNull { rule -> matchesRule(rule.pattern, scheme, host) }
    }

    private fun specificity(pattern: String): Int {
        val p = pattern.trim().lowercase()
        return when {
            p.endsWith("://") || p.endsWith(":") -> 100
            !p.startsWith("*.") && p.contains('.') -> 200 + p.length
            p.startsWith("*.") -> 100 + p.length
            else -> p.length
        }
    }

    private fun matchesRule(rawPattern: String, scheme: String, host: String): Boolean {
        val pattern = rawPattern.trim().lowercase()
        if (pattern.isEmpty()) return false

        // Custom scheme rule, e.g. "reddit" matching reddit:// or "tg:" / "tg://"
        val cleanSchemePattern = pattern.removeSuffix("://").removeSuffix(":")
        if (!pattern.contains('.') && scheme.isNotEmpty() && scheme == cleanSchemePattern) {
            return true
        }

        if (host.isEmpty()) return false
        return if (pattern.startsWith("*.")) {
            val base = pattern.removePrefix("*.")
            host == base || host.endsWith(".$base")
        } else {
            host == pattern
        }
    }

    fun exportToJson(rules: List<UrlToAppRule>): String = json.encodeToString(rules)

    fun importFromJson(raw: String): List<UrlToAppRule> =
        json.decodeFromString(raw)

    /**
     * Parses 1DM-compatible `domain_app_mapping.txt` lines: `<pattern> <pkg1,pkg2,...>`
     */
    fun importFromTxt(raw: String): List<UrlToAppRule> = raw.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith('#') }
        .mapNotNull { line ->
            val parts = line.split(Regex("\\s+"), limit = 2)
            if (parts.size < 2) return@mapNotNull null
            val pattern = parts[0].trim()
            val pkgs = parts[1].split(',').map { it.trim() }.filter { it.isNotEmpty() }
            if (pattern.isEmpty() || pkgs.isEmpty()) null else UrlToAppRule(pattern, pkgs)
        }
        .toList()

    fun exportToTxt(rules: List<UrlToAppRule>): String =
        rules.joinToString("\n") { "${it.pattern} ${it.packages.joinToString(",")}" }
}
