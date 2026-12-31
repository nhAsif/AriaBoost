package com.ariaboost.app.component.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationSummaryFormatterTest {
    private fun task(
        id: String,
        fileName: String = "$id.bin",
        total: Long = 100L,
        completed: Long = 50L,
        active: Boolean = false,
        copying: Boolean = false,
        queued: Boolean = false,
        paused: Boolean = false,
        complete: Boolean = false,
        error: Boolean = false,
    ) = NotificationTaskSummary(
        id = id,
        fileName = fileName,
        totalBytes = total,
        completedBytes = completed,
        isActive = active,
        isCopying = copying,
        isQueued = queued,
        isPaused = paused,
        isComplete = complete,
        isError = error,
    )

    @Test
    fun formatCombinedCounts_returnsAllSixCounters() {
        val list = listOf(
            task("1", active = true),
            task("2", copying = true),
            task("3", queued = true),
            task("4", complete = true),
            task("5", paused = true),
            task("6", error = true),
            task("7", paused = true),
        )
        assertEquals("T:7 D:2 Q:1 F:1 P:2 E:1", NotificationSummaryFormatter.formatCombinedCounts(list))
    }

    @Test
    fun formatProgressContent_combinedDetailedUsesCountsTitle() {
        val list = listOf(
            task("1", fileName = "movie.mp4", total = 1000L, completed = 250L, active = true),
            task("2", fileName = "song.mp3", total = 1000L, completed = 750L, active = true),
            task("3", complete = true),
        )
        val result = NotificationSummaryFormatter.formatProgressContent(
            tasks = list,
            totalSpeedBytesPerSec = 1024L * 1024L,
            combineNotifications = true,
            detailedMode = true,
            showFilenameInTitle = false,
        )
        assertEquals("T:3 D:2 Q:0 F:1 P:0 E:0", result.title)
        assertEquals(50, result.progressPercent)
        assertFalse(result.indeterminate)
    }

    @Test
    fun formatProgressContent_singleActiveWithShowFilenameUsesFilename() {
        val list = listOf(
            task("1", fileName = "archive.zip", total = 0L, completed = 0L, active = true),
            task("2", queued = true),
        )
        val result = NotificationSummaryFormatter.formatProgressContent(
            tasks = list,
            totalSpeedBytesPerSec = 512_000L,
            combineNotifications = true,
            detailedMode = true,
            showFilenameInTitle = true,
        )
        assertEquals("archive.zip", result.title)
        assertTrue(result.text.contains("T:2 D:1 Q:1 F:0 P:0 E:0"))
        assertTrue(result.indeterminate)
    }
}
