package com.ariaboost.app.component.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureRulesTest {

    @Test
    fun parsesAndMatchesExcludedExtensions() {
        val excluded = CaptureRules.parseExcludedExtensions(".jpg, png; webp gif")
        assertEquals(setOf("jpg", "png", "webp", "gif"), excluded)
        assertTrue(CaptureRules.isExtensionExcluded("https://example.com/photo.PNG?size=lg", excluded))
        assertFalse(CaptureRules.isExtensionExcluded("https://example.com/video.mp4", excluded))
        assertFalse(CaptureRules.isExtensionExcluded("https://example.com/noext", excluded))
    }

    @Test
    fun evaluatesSkipEditorRules() {
        val skipAll = CaptureRuleConfig(skipEditor = true, autoStartOnSkip = true)
        assertEquals(
            CaptureDecision.SKIP_AND_START,
            CaptureRules.decide(CaptureCandidate("https://example.com/a.zip", contentLengthBytes = 10_000), skipAll),
        )

        val unknownSizeRule = skipAll.copy(showDialogWhenUnknownSize = true)
        assertEquals(
            CaptureDecision.SHOW_EDITOR,
            CaptureRules.decide(CaptureCandidate("https://example.com/a.zip", contentLengthBytes = -1), unknownSizeRule),
        )

        val wifiRule = skipAll.copy(showDialogWhenNotWifi = true)
        assertEquals(
            CaptureDecision.SHOW_EDITOR,
            CaptureRules.decide(CaptureCandidate("https://example.com/a.zip", isWifiConnected = false), wifiRule),
        )

        val largeRule = skipAll.copy(showDialogWhenLargeFile = true, largeFileThresholdBytes = 1000L)
        assertEquals(
            CaptureDecision.SHOW_EDITOR,
            CaptureRules.decide(CaptureCandidate("https://example.com/a.zip", contentLengthBytes = 2000L), largeRule),
        )

        val torrentRule = skipAll.copy(showDialogWhenTorrent = true)
        assertEquals(
            CaptureDecision.SHOW_EDITOR,
            CaptureRules.decide(CaptureCandidate("magnet:?xt=urn:btih:abc", kind = DownloadKind.MAGNET), torrentRule),
        )

        val pausedSkip = skipAll.copy(autoStartOnSkip = false)
        assertEquals(
            CaptureDecision.SKIP_AND_QUEUE_PAUSED,
            CaptureRules.decide(CaptureCandidate("https://example.com/a.zip", contentLengthBytes = 500), pausedSkip),
        )
    }

    @Test
    fun detectsLikelyHtmlUrls() {
        assertTrue(CaptureRules.isLikelyHtmlUrl("https://example.com/page.html?id=1"))
        assertTrue(CaptureRules.isLikelyHtmlUrl("https://example.com/index.php"))
        assertFalse(CaptureRules.isLikelyHtmlUrl("https://example.com/movie.mp4"))
    }
}
