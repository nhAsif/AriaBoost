package com.ariaboost.app.component.system

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DiagnosticsLoggerTest {
    @Before
    fun setUp() {
        DiagnosticsLogger.clear()
        DiagnosticsLogger.enabled = true
    }

    @Test
    fun redactsUrlsPathsAndFilenames() {
        DiagnosticsLogger.log(
            tag = "Downloader",
            message = "Started https://example.com/secret/video.mp4 saving to /storage/emulated/0/Download/movie.mkv (sample_file.zip)",
        )
        val formatted = DiagnosticsLogger.formatForShare()
        assertFalse("URL should be redacted", formatted.contains("https://example.com"))
        assertFalse("Path should be redacted", formatted.contains("/storage/emulated/0"))
        assertFalse("Filename should be redacted", formatted.contains("movie.mkv"))
        assertFalse("Zip filename should be redacted", formatted.contains("sample_file.zip"))
        assertTrue(formatted.contains("[REDACTED_URL]"))
        assertTrue(formatted.contains("[REDACTED_PATH]"))
        assertTrue(formatted.contains("[REDACTED_FILE]"))
    }

    @Test
    fun ignoresEventsWhenDisabled() {
        DiagnosticsLogger.enabled = false
        DiagnosticsLogger.log("Engine", "Should not be recorded")
        assertTrue(DiagnosticsLogger.snapshot().isEmpty())
    }
}
