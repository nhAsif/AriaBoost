package com.ariaboost.app.component.browser

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UrlToAppMatcherTest {

    @Test
    fun match_resolvesWildcardAndExactDomains() {
        val rules = UrlToAppMatcher.DEFAULT_RULES

        val yt = UrlToAppMatcher.match("https://m.youtube.com/watch?v=123", rules)
        assertNotNull(yt)
        assertEquals("*.youtube.com", yt!!.pattern)

        val tg = UrlToAppMatcher.match("https://t.me/somechannel", rules)
        assertNotNull(tg)
        assertEquals("t.me", tg!!.pattern)

        val unknown = UrlToAppMatcher.match("https://example.org/page", rules)
        assertNull(unknown)
    }

    @Test
    fun match_resolvesCustomScheme() {
        val rules = UrlToAppMatcher.DEFAULT_RULES
        val match = UrlToAppMatcher.match("reddit://r/android", rules)
        assertNotNull(match)
        assertEquals("reddit", match!!.pattern)
    }

    @Test
    fun match_respectsPriorityAndSpecificity() {
        val rules = listOf(
            UrlToAppRule(pattern = "*.example.com", packages = listOf("pkg.wildcard"), priority = 0),
            UrlToAppRule(pattern = "video.example.com", packages = listOf("pkg.exact"), priority = 0),
            UrlToAppRule(pattern = "*.high.example.com", packages = listOf("pkg.high"), priority = 10),
        )

        assertEquals("pkg.exact", UrlToAppMatcher.match("https://video.example.com/1", rules)?.packages?.first())
        assertEquals("pkg.wildcard", UrlToAppMatcher.match("https://www.example.com/1", rules)?.packages?.first())
        assertEquals("pkg.high", UrlToAppMatcher.match("https://sub.high.example.com/1", rules)?.packages?.first())
    }

    @Test
    fun importExport_jsonAndTxtRoundTrip() {
        val original = listOf(
            UrlToAppRule("*.youtube.com", listOf("app.revanced.android.youtube", "com.google.android.youtube")),
            UrlToAppRule("t.me", listOf("org.telegram.messenger")),
        )

        val json = UrlToAppMatcher.exportToJson(original)
        val fromJson = UrlToAppMatcher.importFromJson(json)
        assertEquals(original, fromJson)

        val txt = UrlToAppMatcher.exportToTxt(original)
        val fromTxt = UrlToAppMatcher.importFromTxt(txt)
        assertEquals(original, fromTxt)
    }
}
