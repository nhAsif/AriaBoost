package com.ariaboost.app.intent

import com.ariaboost.app.component.downloads.DownloadKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingIntentParserTest {

    @Test
    fun unwrap1dmSchemeFromQueryParam() {
        val result = IncomingIntentParser.parseRaw(
            dataUri = "1dmdownload://open?url=https%3A%2F%2Fexample.com%2Ffiles%2Farchive.zip",
        )
        assertEquals(1, result.size)
        assertEquals("https://example.com/files/archive.zip", result.first().url)
        assertEquals(DownloadKind.URI, result.first().kind)
    }

    @Test
    fun unwrap1dmSchemeFromRemainder() {
        val result = IncomingIntentParser.parseRaw(
            dataUri = "1dmdownload://https://example.com/video.mp4",
        )
        assertEquals(1, result.size)
        assertEquals("https://example.com/video.mp4", result.first().url)
    }

    @Test
    fun unwrapIdmSchemeCaseInsensitive() {
        val queryResult = IncomingIntentParser.parseRaw(
            dataUri = "IDMDownload://add?foo=1&url=http%3A%2F%2Fexample.org%2Fapp.apk",
        )
        assertEquals(1, queryResult.size)
        assertEquals("http://example.org/app.apk", queryResult.first().url)

        val directResult = IncomingIntentParser.parseRaw(
            dataUri = "idmdownload://ftp://files.example.org/pub/readme.txt",
        )
        assertEquals(1, directResult.size)
        assertEquals("ftp://files.example.org/pub/readme.txt", directResult.first().url)
    }

    @Test
    fun parseSupportedSchemesAndKinds() {
        val magnet = IncomingIntentParser.parseRaw(
            dataUri = "magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567&dn=Sample",
        )
        assertEquals(1, magnet.size)
        assertEquals(DownloadKind.MAGNET, magnet.first().kind)

        val torrent = IncomingIntentParser.parseRaw(
            dataUri = "https://example.com/linux.iso.torrent?token=abc",
        )
        assertEquals(1, torrent.size)
        assertEquals(DownloadKind.TORRENT, torrent.first().kind)

        val sftp = IncomingIntentParser.parseRaw(
            dataUri = "sftp://server.example.com/backups/data.tar.gz",
        )
        assertEquals(1, sftp.size)
        assertEquals(DownloadKind.URI, sftp.first().kind)
    }

    @Test
    fun parseMultiLinkDelimitedWithFilenamesDirsAndObjectHeaders() {
        val result = IncomingIntentParser.parseRaw(
            urlListDelimited = "https://example.com/a.zip\nhttps://example.com/b.iso",
            fileNameListDelimited = "first.zip\nsecond.iso",
            dirListDelimited = "/storage/emulated/0/Download/First\n/storage/emulated/0/Download/Second",
            headersJson = """{"Referer":"https://example.com/page","Cookie":"sid=123"}""",
        )

        assertEquals(2, result.size)
        assertEquals("https://example.com/a.zip", result[0].url)
        assertEquals("first.zip", result[0].fileName)
        assertEquals("/storage/emulated/0/Download/First", result[0].saveDir)
        assertEquals("https://example.com/page", result[0].referer)
        assertEquals(listOf("Referer: https://example.com/page", "Cookie: sid=123"), result[0].headers)

        assertEquals("https://example.com/b.iso", result[1].url)
        assertEquals("second.iso", result[1].fileName)
        assertEquals("/storage/emulated/0/Download/Second", result[1].saveDir)
    }

    @Test
    fun parseMultiLinkWithSingleSharedDirAndArrayHeaders() {
        val result = IncomingIntentParser.parseRaw(
            urlListDelimited = "https://example.com/1.bin\r\nhttps://example.com/2.bin",
            dirListDelimited = "/storage/emulated/0/Download/Batch",
            headersJson = """["User-Agent: AriaBoost/1.0","referer: https://origin.example.com/"]""",
        )

        assertEquals(2, result.size)
        assertEquals("/storage/emulated/0/Download/Batch", result[0].saveDir)
        assertEquals("/storage/emulated/0/Download/Batch", result[1].saveDir)
        assertEquals("https://origin.example.com/", result[0].referer)
        assertEquals(2, result[0].headers.size)
    }

    @Test
    fun parseSharedTextExtractsFirstValidUrl() {
        val result = IncomingIntentParser.parseRaw(
            sharedText = "Check this file: https://example.com/doc.pdf thanks!",
        )
        assertEquals(1, result.size)
        assertEquals("https://example.com/doc.pdf", result.first().url)
    }

    @Test
    fun resolvesFileNameFrom1dmCompatibleExtrasInPriorityOrder() {
        val byExtraFilename = IncomingIntentParser.parseRaw(
            dataUri = "https://cdn.example.com/blob/12345",
            extras = mapOf(
                "extra_filename" to "preferred.zip",
                "com.android.extra.filename" to "secondary.zip",
                "title" to "fallback-title.zip",
            ),
        )
        assertEquals("preferred.zip", byExtraFilename.first().fileName)

        val byAndroidExtra = IncomingIntentParser.parseRaw(
            dataUri = "https://cdn.example.com/blob/12345",
            extras = mapOf(
                "COM.ANDROID.EXTRA.FILENAME" to "browser-name.apk",
                "filename" to "generic.apk",
            ),
        )
        assertEquals("browser-name.apk", byAndroidExtra.first().fileName)

        val ignoresUrlLikeExtras = IncomingIntentParser.parseRaw(
            dataUri = "https://cdn.example.com/blob/12345",
            extras = mapOf(
                "title" to "https://cdn.example.com/blob/12345",
                "android.intent.extra.SUBJECT" to "archive-from-subject.tar.gz",
            ),
        )
        assertEquals("archive-from-subject.tar.gz", ignoresUrlLikeExtras.first().fileName)
    }

    @Test
    fun rejectsDisallowedAndMalformedSchemes() {
        val rejected = listOf(
            "javascript:alert(1)",
            "content://com.android.providers.downloads/document/1",
            "file:///sdcard/test.apk",
            "data:text/plain;base64,SGVsbG8=",
            "1dmdownload://javascript:alert(1)",
            "idmdownload://open?url=file%3A%2F%2F%2Fetc%2Fpasswd",
            "http://",
            "   ",
        )
        for (input in rejected) {
            val parsed = IncomingIntentParser.parseRaw(dataUri = input)
            assertTrue("Expected '$input' to be rejected, got $parsed", parsed.isEmpty())
        }
    }
}
