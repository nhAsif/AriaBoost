package com.ariaboost.app.component.adblock

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FilterCompilerAndMatcherTest {

    @Test
    fun `hosts and EasyList basic blocking and exception precedence`() {
        val hosts = listOf(
            "# comment",
            "0.0.0.0 ad.tracker.example",
            "127.0.0.1 metrics.bad.com analytics.bad.com",
        )
        val easylist = listOf(
            "[Adblock Plus 2.0]",
            "! comment line",
            "||doubleclick.net^",
            "||ads.example.com/banner.js\$script,third-party",
            "@@||ads.example.com/banner.js\$domain=trusted.org",
            "||cdn.example.com/ima.js\$script,redirect=noop.js",
            "example.com##.ad-banner",
            "example.com#@#.keep-me",
            "example.com##+js(window.open-defuser)",
        )
        val highPriority = listOf(
            "||override-allow.example^",
            "@@||ad.tracker.example/allowed.js",
        )

        val index = FilterCompiler.compile(
            sources = listOf(
                FilterInputSource("Hosts", FilterListType.HOSTS, hosts.asSequence()),
                FilterInputSource("EasyList", FilterListType.ADBLOCK, easylist.asSequence()),
                FilterInputSource("Manual High", FilterListType.MANUAL_HIGH_PRIORITY, highPriority.asSequence()),
            ),
            saveRawFilterLines = true,
        )
        val matcher = FilterMatcher(index)

        // Hosts match
        val hostHit = matcher.match("https://ad.tracker.example/pixel.gif", "https://news.site")
        assertTrue(hostHit.isBlocked)
        assertTrue(hostHit.isHostsRule)
        assertEquals("Hosts", hostHit.sourceName)

        // High-priority @@ exception overrides hosts and normal rules
        val excHit = matcher.match("https://ad.tracker.example/allowed.js", "https://news.site", FilterResourceType.SCRIPT)
        assertTrue(excHit.isAllowed)
        assertEquals(MatchAction.ALLOW, excHit.action)
        assertTrue(excHit.isHighPriority)

        // Third-party script block
        assertTrue(
            matcher.match("https://ads.example.com/banner.js", "https://other.site", FilterResourceType.SCRIPT).isBlocked,
        )
        // First-party should not match $third-party rule
        assertFalse(
            matcher.match("https://ads.example.com/banner.js", "https://example.com", FilterResourceType.SCRIPT).isBlocked,
        )
        // Domain-scoped exception
        assertEquals(
            MatchAction.ALLOW,
            matcher.match("https://ads.example.com/banner.js", "https://trusted.org", FilterResourceType.SCRIPT).action,
        )

        // Redirect rule
        val redirectHit = matcher.match("https://cdn.example.com/ima.js", "https://video.site", FilterResourceType.SCRIPT)
        assertTrue(redirectHit.isRedirected)
        assertEquals("noop.js", redirectHit.redirectResource)
        assertEquals("EasyList", redirectHit.sourceName)
        assertTrue(redirectHit.rawRule.contains("redirect=noop.js"))

        // Cosmetic & scriptlet parsed
        assertEquals(1, index.cosmeticHideByDomain["example.com"]?.size)
        assertEquals(1, index.cosmeticExceptionByDomain["example.com"]?.size)
        assertEquals(1, index.scriptletRules.size)
        assertEquals("window.open-defuser", index.scriptletRules.first().name)
    }

    @Test
    fun `binary index round-trip preserves rules`() {
        val index = FilterCompiler.compile(
            sources = listOf(
                FilterInputSource("Hosts", FilterListType.HOSTS, sequenceOf("0.0.0.0 blocked.test")),
                FilterInputSource("EasyList", FilterListType.ADBLOCK, sequenceOf("||ads.test^", "test.com##.promo")),
            ),
            saveRawFilterLines = true,
        )
        val tmp = File.createTempFile("ablock_test", ".bin")
        try {
            index.saveBinary(tmp)
            val loaded = CompiledFilterIndex.loadBinary(tmp)
            assertNotNull(loaded)
            val matcher = FilterMatcher(loaded!!)
            assertTrue(matcher.match("https://blocked.test/a", "https://site.org").isBlocked)
            assertTrue(matcher.match("https://sub.ads.test/x.js", "https://site.org").isBlocked)
            assertEquals(1, loaded.cosmeticHideByDomain["test.com"]?.size)
        } finally {
            tmp.delete()
        }
    }

    @Test
    fun `compiles 100k hosts and EasyList fixture and matches under 1ms average`() {
        val hostsLines = (1..80_000).map { "0.0.0.0 ad-$it.tracker$it.example" }
        val filterLines = (1..20_000).map { "||banner-$it.ads$it.net/script.js\$script,third-party" }

        val compileStart = System.currentTimeMillis()
        val index = FilterCompiler.compile(
            sources = listOf(
                FilterInputSource("Hosts", FilterListType.HOSTS, hostsLines.asSequence()),
                FilterInputSource("EasyList", FilterListType.ADBLOCK, filterLines.asSequence()),
            ),
            saveRawFilterLines = false,
        )
        val compileMs = System.currentTimeMillis() - compileStart
        assertTrue("Expected compile under 15s, took ${compileMs}ms", compileMs < 15_000)

        val matcher = FilterMatcher(index)
        val queries = listOf(
            "https://ad-500.tracker500.example/px.gif",
            "https://banner-1234.ads1234.net/script.js",
            "https://www.wikipedia.org/wiki/Kotlin",
            "https://cdn.jsdelivr.net/npm/lib.js",
            "https://ad-79999.tracker79999.example/p",
        )
        val iterations = 1000
        val matchStartNs = System.nanoTime()
        repeat(iterations) { i ->
            matcher.match(queries[i % queries.size], "https://publisher.site", FilterResourceType.SCRIPT)
        }
        val avgMs = (System.nanoTime() - matchStartNs) / 1_000_000.0 / iterations
        assertTrue("Expected avg match < 1.0ms, got ${avgMs}ms", avgMs < 1.0)
        assertTrue(matcher.match(queries[0], "https://publisher.site").isBlocked)
        assertTrue(matcher.match(queries[1], "https://publisher.site", FilterResourceType.SCRIPT).isBlocked)
        assertTrue(matcher.match(queries[2], "https://publisher.site").isAllowed)
    }

    @Test
    fun `website whitelist and hosts whitelist skip matching`() {
        val index = FilterCompiler.compile(
            sources = listOf(
                FilterInputSource("Hosts", FilterListType.HOSTS, sequenceOf("0.0.0.0 tracker.bad")),
                FilterInputSource("EasyList", FilterListType.ADBLOCK, sequenceOf("||ads.bad^")),
            ),
        )
        val matcher = FilterMatcher(
            index = index,
            websiteWhitelist = setOf("allowedsites.org"),
            hostsWhitelist = setOf("hostok.org"),
        )

        assertEquals(
            MatchAction.WHITELISTED,
            matcher.match("https://ads.bad/x.js", "https://www.allowedsites.org/page").action,
        )
        assertTrue(matcher.match("https://tracker.bad/x", "https://hostok.org").isAllowed)
        assertTrue(matcher.match("https://ads.bad/x", "https://hostok.org").isBlocked)
    }
}
