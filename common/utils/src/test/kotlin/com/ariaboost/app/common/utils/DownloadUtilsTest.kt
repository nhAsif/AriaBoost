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
    fun formatsBytesSpeedAndEta() {
        assertEquals("0 B", DownloadUtils.formatBytes(0))
        assertEquals("1.5 MB", DownloadUtils.formatBytes(1_572_864))
        assertEquals("2.0 MB/s", DownloadUtils.formatSpeed(2 * 1024 * 1024L))
        assertEquals("2m 0s", DownloadUtils.formatEta(120_000L, 1_000L))
    }
}
