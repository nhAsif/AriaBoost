package com.ariaboost.app.feature.reader

data class ExtractedArticle(
    val title: String,
    val paragraphs: List<String>,
    val sentences: List<String>,
    val sourceUrl: String = "",
) {
    val fullText: String get() = paragraphs.joinToString("\n\n")
    val isEmpty: Boolean get() = paragraphs.isEmpty()
}

/**
 * Lightweight Kotlin Readability-style extractor inspired by
 * dmsource/smali/acr/browser/lightning/reading/ArticleTextExtractor.smali.
 * Works offline on saved HTML/MHT files or live WebView DOM snapshots.
 */
object ArticleTextExtractor {
    private val removeBlocksRegex = Regex(
        """<(script|style|noscript|svg|nav|header|footer|aside|form|iframe|button)\b[^>]*>.*?</\1>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val htmlCommentRegex = Regex("""<!--.*?-->""", RegexOption.DOT_MATCHES_ALL)
    private val titleRegex = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val h1Regex = Regex("""<h1[^>]*>(.*?)</h1>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val articleRegex = Regex("""<article\b[^>]*>(.*?)</article>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val mainRegex = Regex("""<main\b[^>]*>(.*?)</main>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val blockTextRegex = Regex(
        """<(p|h2|h3|blockquote|li)\b[^>]*>(.*?)</\1>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val tagRegex = Regex("""<[^>]+>""")
    private val whitespaceRegex = Regex("""\s+""")
    private val sentenceSplitRegex = Regex("""(?<=[.!?])\s+""")

    fun extract(html: String, sourceUrl: String = ""): ExtractedArticle {
        if (html.isBlank()) return ExtractedArticle("", emptyList(), emptyList(), sourceUrl)

        val noComments = htmlCommentRegex.replace(html, " ")
        val title = extractTitle(noComments)
        val cleaned = removeBlocksRegex.replace(noComments, " ")

        val focusRegion = articleRegex.findAll(cleaned)
            .maxByOrNull { it.groupValues[1].length }
            ?.groupValues?.get(1)
            ?: mainRegex.find(cleaned)?.groupValues?.get(1)
            ?: cleaned

        val paragraphs = extractParagraphs(focusRegion).ifEmpty {
            if (focusRegion !== cleaned) extractParagraphs(cleaned) else emptyList()
        }

        val sentences = paragraphs.flatMap { para ->
            sentenceSplitRegex.split(para)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }

        return ExtractedArticle(
            title = title,
            paragraphs = paragraphs,
            sentences = sentences,
            sourceUrl = sourceUrl,
        )
    }

    private fun extractTitle(html: String): String {
        val h1 = h1Regex.find(html)?.groupValues?.getOrNull(1)?.let { cleanText(it) }.orEmpty()
        if (h1.isNotBlank()) return h1
        val title = titleRegex.find(html)?.groupValues?.getOrNull(1)?.let { cleanText(it) }.orEmpty()
        return title.substringBefore(" | ").substringBefore(" - ").trim().ifBlank { title }
    }

    private fun extractParagraphs(region: String): List<String> {
        val result = mutableListOf<String>()
        blockTextRegex.findAll(region).forEach { match ->
            val tag = match.groupValues[1].lowercase()
            val text = cleanText(match.groupValues[2])
            val minLen = when (tag) {
                "h2", "h3" -> 4
                "blockquote" -> 20
                "li" -> 30
                else -> 25
            }
            if (text.length >= minLen && !looksLikeBoilerplate(text)) {
                result.add(text)
            }
        }
        return result.distinct()
    }

    private fun looksLikeBoilerplate(text: String): Boolean {
        val lower = text.lowercase()
        val boilerplateHints = listOf(
            "all rights reserved",
            "cookie policy",
            "privacy policy",
            "terms of service",
            "subscribe to our newsletter",
            "accept all cookies",
        )
        return text.length < 90 && boilerplateHints.any { lower.contains(it) }
    }

    private fun cleanText(raw: String): String =
        unescapeEntities(tagRegex.replace(raw, " "))
            .replace(whitespaceRegex, " ")
            .trim()

    private fun unescapeEntities(text: String): String = text
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&nbsp;", " ")
        .replace("&mdash;", "—")
        .replace("&ndash;", "–")
}
