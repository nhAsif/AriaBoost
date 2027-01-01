package com.ariaboost.app.component.browser

import org.junit.Assert.assertEquals
import org.junit.Test

class WebArchiveManagerTest {

    @Test
    fun sanitizeFilename_cleansUnsafeCharsAndTruncates() {
        assertEquals("Hello_World_Article", WebArchiveManager.sanitizeFilename("Hello: World / Article?"))
        assertEquals("saved_page", WebArchiveManager.sanitizeFilename("///   ***"))
        assertEquals(10, WebArchiveManager.sanitizeFilename("a".repeat(50), maxLength = 10).length)
    }

    @Test
    fun cutoffTimestampMs_computesExpectedRanges() {
        val now = 10_000_000_000L
        assertEquals(now - 3_600_000L, WebArchiveManager.cutoffTimestampMs(HistoryClearRange.LAST_HOUR, now))
        assertEquals(now - 86_400_000L, WebArchiveManager.cutoffTimestampMs(HistoryClearRange.LAST_24_HOURS, now))
        assertEquals(now - 7L * 86_400_000L, WebArchiveManager.cutoffTimestampMs(HistoryClearRange.LAST_7_DAYS, now))
        assertEquals(now - 28L * 86_400_000L, WebArchiveManager.cutoffTimestampMs(HistoryClearRange.LAST_4_WEEKS, now))
        assertEquals(0L, WebArchiveManager.cutoffTimestampMs(HistoryClearRange.ALL_TIME, now))
    }
}
