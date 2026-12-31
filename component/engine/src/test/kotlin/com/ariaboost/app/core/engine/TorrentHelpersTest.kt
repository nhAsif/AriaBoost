package com.ariaboost.app.component.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TorrentHelpersTest {

    @Test
    fun parseTrackerListStripsCommentsBlanksAndInvalidSchemes() {
        val raw = """
            # Best trackers
            // Another comment
            udp://tracker.opentrackr.org:1337/announce

            https://tracker.example.com/announce
            ftp://invalid.example.com/announce
            udp://tracker.opentrackr.org:1337/announce
            not a url
            ws://tracker.ws.example:8000/announce
        """.trimIndent()

        val parsed = TrackerManager.parseTrackerList(raw)
        assertEquals(
            listOf(
                "udp://tracker.opentrackr.org:1337/announce",
                "https://tracker.example.com/announce",
                "ws://tracker.ws.example:8000/announce",
            ),
            parsed,
        )
    }

    @Test
    fun extractInfoHashSupportsHexAndBase32() {
        val hexHash = "0123456789abcdef0123456789abcdef01234567"
        val magnetHex = "magnet:?xt=urn:btih:${hexHash.uppercase()}&dn=Ubuntu+ISO&tr=udp%3A%2F%2Ft.example%3A6969%2Fannounce"
        val parsedHex = TorrentMetadataHelper.parseMagnet(magnetHex)
        assertNotNull(parsedHex)
        assertEquals(hexHash, parsedHex?.infoHash)
        assertEquals("Ubuntu ISO", parsedHex?.displayName)
        assertEquals(listOf("udp://t.example:6969/announce"), parsedHex?.trackers)

        // Base32 encoding of 20 zero bytes is 32 'A' characters
        val base32Zeros = "A".repeat(32)
        val magnetB32 = "magnet:?xt=urn:btih:$base32Zeros&dn=Test"
        assertEquals("0".repeat(40), TorrentMetadataHelper.extractInfoHash(magnetB32))

        // Invalid hash
        assertNull(TorrentMetadataHelper.extractInfoHash("magnet:?xt=urn:btih:tooshort"))
    }

    @Test
    fun duplicateDetectionNormalizesCaseAndEncoding() {
        val hex = "0".repeat(40)
        val b32 = "A".repeat(32)
        assertTrue(TorrentMetadataHelper.isSameInfoHash(hex, b32))
        assertTrue(TorrentMetadataHelper.isSameInfoHash(hex.uppercase(), hex))
        assertFalse(TorrentMetadataHelper.isSameInfoHash(hex, "1".repeat(40)))
    }

    @Test
    fun appendTrackersToMagnetDeduplicates() {
        val magnet = "magnet:?xt=urn:btih:0123456789abcdef0123456789abcdef01234567&dn=File&tr=udp%3A%2F%2Ft1.example%3A6969"
        val updated = TorrentMetadataHelper.appendTrackersToMagnet(
            magnet,
            listOf("udp://t1.example:6969", "https://t2.example/announce"),
        )
        val parsed = TorrentMetadataHelper.parseMagnet(updated)
        assertEquals(
            listOf("udp://t1.example:6969", "https://t2.example/announce"),
            parsed?.trackers,
        )
    }

    @Test
    fun ipFilterParsesDatAndP2pAndCountsSkipped() {
        val input = """
            # Comment line
            001.002.003.004 - 001.002.003.255 , 000 , Bogon range
            Bad Org:10.0.0.1-10.0.0.255
            invalid line here
            999.0.0.1 - 999.0.0.2 , 000 , Out of range
        """.trimIndent()

        val result = IpFilterParser.parse(input)
        assertEquals(2, result.rules.size)
        assertEquals(2, result.skippedLines)
        assertEquals("1.2.3.4", result.rules[0].startIp)
        assertEquals("1.2.3.255", result.rules[0].endIp)
        assertEquals("Bogon range", result.rules[0].description)
        assertEquals("10.0.0.1", result.rules[1].startIp)
        assertEquals("Bad Org", result.rules[1].description)
    }
}
