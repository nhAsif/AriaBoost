package com.ariaboost.app.common.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadUtilsTest {

    @Test
    fun sanitizesPathTraversalAndInvalidCharacters() {
        assertEquals("report.pdf", DownloadUtils.sanitizeFilename("../../etc/passwd/report.pdf"))
        assertEquals("file_name_1.zip", DownloadUtils.sanitizeFilename("file:name?1.zip"))
        assertEquals("download", DownloadUtils.sanitizeFilename("   ...   "))
    }

    @Test
    fun stripsBidiOverridesAndZeroWidthCharacters() {
        assertEquals("invoicefdp.exe", DownloadUtils.sanitizeFilename("invoice\u202Efdp.exe"))
        assertEquals("photo.png", DownloadUtils.sanitizeFilename("\u2066photo\u200B\uFEFF.png\u2069"))
    }

    @Test
    fun detectsAllowedSchemesOnly() {
        assertTrue(DownloadUtils.isAllowedScheme("https://example.com/file.iso"))
        assertTrue(DownloadUtils.isAllowedScheme("http://example.com/a.zip"))
        assertTrue(DownloadUtils.isAllowedScheme("ftp://example.com/pub/file"))
        assertTrue(DownloadUtils.isAllowedScheme("sftp://host/file"))
        assertTrue(DownloadUtils.isAllowedScheme("magnet:?xt=urn:btih:abcdef"))
        assertFalse(DownloadUtils.isAllowedScheme("javascript:alert(1)"))
        assertFalse(DownloadUtils.isAllowedScheme("file:///etc/passwd"))
        assertFalse(DownloadUtils.isAllowedScheme("content://com.android.provider/1"))
    }

    @Test
    fun detectsLocalNetworkAddresses() {
        assertTrue(DownloadUtils.isLocalNetworkUrl("http://192.168.1.10:8080/file.bin"))
        assertTrue(DownloadUtils.isLocalNetworkUrl("http://10.0.0.5/data"))
        assertTrue(DownloadUtils.isLocalNetworkUrl("http://localhost/test.zip"))
        assertTrue(DownloadUtils.isLocalNetworkUrl("http://nas.local/movie.mkv"))
        assertFalse(DownloadUtils.isLocalNetworkUrl("https://github.com/aria2/aria2"))
        assertFalse(DownloadUtils.isLocalNetworkUrl("magnet:?xt=urn:btih:123456"))
    }

    @Test
    fun extractsMagnetDisplayName() {
        val magnet = "magnet:?xt=urn:btih:1234567890abcdef&dn=Ubuntu+24.04+Desktop.iso"
        assertEquals("Ubuntu 24.04 Desktop.iso", DownloadUtils.extractFilenameFromUrl(magnet))
    }

    @Test
    fun extractsFilenameFromQueryAndContentDisposition() {
        val s3 = "https://cdn.example.com/object-id?response-content-disposition=attachment%3B%20filename%3D%22Release%20v1.2.zip%22&X-Amz-Signature=abc"
        assertEquals("Release v1.2.zip", DownloadUtils.extractFilenameFromUrl(s3))

        val star = "https://cdn.example.com/dl?response-content-disposition=attachment%3B%20filename*%3DUTF-8''my%2520file.apk"
        assertEquals("my file.apk", DownloadUtils.extractFilenameFromUrl(star))

        val queryName = "https://example.com/download?filename=report.pdf&token=xyz"
        assertEquals("report.pdf", DownloadUtils.extractFilenameFromUrl(queryName))

        val plusInPath = "https://example.com/files/app+v2%20final.apk"
        assertEquals("app+v2 final.apk", DownloadUtils.extractFilenameFromUrl(plusInPath))
    }

    @Test
    fun formatsBytesSpeedAndEta() {
        assertEquals("0 B", DownloadUtils.formatBytes(0))
        assertEquals("1.5 MB", DownloadUtils.formatBytes(1_572_864))
        assertEquals("2.0 MB/s", DownloadUtils.formatSpeed(2 * 1024 * 1024L))
        assertEquals("0 bps", DownloadUtils.formatSpeed(0, useBitsPerSecond = true))
        assertEquals("8.0 Mbps", DownloadUtils.formatSpeed(1_000_000L, useBitsPerSecond = true))
        assertEquals("2m 0s", DownloadUtils.formatEta(120_000L, 1_000L))
        assertEquals("1h 1m", DownloadUtils.formatDuration(3_660_000L))
    }

    @Test
    fun formatsProgressTemplateAndExtensions() {
        val text = DownloadUtils.formatProgressText(
            template = "{percent} - {size} - {speed} - {eta}",
            completedBytes = 500_000L,
            totalBytes = 1_000_000L,
            speedBytesPerSec = 100_000L,
            activeTimeMs = 12_000L,
            useBitsPerSecond = true,
            includeActiveTimeInEta = true,
        )
        assertTrue(text.startsWith("50%"))
        assertTrue(text.contains("800 Kbps"))
        assertTrue(text.contains("5s (12s)"))

        assertEquals("movie.mkv", DownloadUtils.replaceOrAppendExtension("movie.mp4", ".mkv"))
        assertEquals("archive.zip", DownloadUtils.replaceOrAppendExtension("archive", "zip"))
        assertTrue(DownloadUtils.isSecureUrl("https://example.com/a"))
        assertTrue(DownloadUtils.isSecureUrl("sftp://example.com/a"))
        assertFalse(DownloadUtils.isSecureUrl("http://example.com/a"))
    }
}
