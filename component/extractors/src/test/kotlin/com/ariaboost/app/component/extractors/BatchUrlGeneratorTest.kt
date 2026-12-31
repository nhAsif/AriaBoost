package com.ariaboost.app.component.extractors

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigInteger

class BatchUrlGeneratorTest {

    @Test
    fun generatesZeroPaddedSequence() {
        val config = BatchPatternConfig(
            pattern = "https://example.com/img*.jpg",
            from = BigInteger.ONE,
            to = BigInteger.valueOf(12),
            digits = 3,
        )
        val urls = BatchUrlGenerator.generateSequence(config).toList()
        assertEquals(12, urls.size)
        assertEquals("https://example.com/img001.jpg", urls.first())
        assertEquals("https://example.com/img012.jpg", urls.last())
    }

    @Test
    fun generatesLargeBigIntegerRangeWithoutOverflow() {
        val start = BigInteger("100000000000")
        val end = BigInteger("100000000005")
        val config = BatchPatternConfig(
            pattern = "https://example.com/file_*.bin",
            from = start,
            to = end,
            digits = 1,
        )
        val urls = BatchUrlGenerator.generateSequence(config).toList()
        assertEquals(6, urls.size)
        assertEquals("https://example.com/file_100000000000.bin", urls.first())
        assertEquals("https://example.com/file_100000000005.bin", urls.last())
    }

    @Test
    fun replacesMultipleWildcards() {
        val config = BatchPatternConfig(
            pattern = "https://example.com/dir*/item*.png",
            from = BigInteger.valueOf(2),
            to = BigInteger.valueOf(3),
            digits = 2,
        )
        val urls = BatchUrlGenerator.generateSequence(config).toList()
        assertEquals(
            listOf(
                "https://example.com/dir02/item02.png",
                "https://example.com/dir03/item03.png",
            ),
            urls,
        )
    }

    @Test
    fun previewReturnsFirstLastAndTotalCount() {
        val config = BatchPatternConfig(
            pattern = "https://example.com/p*.webp",
            from = BigInteger.ZERO,
            to = BigInteger.valueOf(100),
            digits = 3,
        )
        val preview = BatchUrlGenerator.preview(config)
        assertTrue(preview.isValid)
        assertNull(preview.error)
        assertEquals(BigInteger.valueOf(101), preview.totalCount)
        assertEquals("https://example.com/p000.webp", preview.firstUrl)
        assertEquals("https://example.com/p100.webp", preview.lastUrl)
        assertEquals(5, preview.sampleUrls.size)
    }

    @Test
    fun validatesInvalidPatterns() {
        val noWildcard = BatchUrlGenerator.preview(
            BatchPatternConfig(pattern = "https://example.com/img.jpg"),
        )
        assertFalse(noWildcard.isValid)
        assertNotNull(noWildcard.error)

        val reversed = BatchUrlGenerator.preview(
            BatchPatternConfig(
                pattern = "https://example.com/img*.jpg",
                from = BigInteger.TEN,
                to = BigInteger.ONE,
            ),
        )
        assertFalse(reversed.isValid)
        assertNotNull(reversed.error)

        val badScheme = BatchUrlGenerator.preview(
            BatchPatternConfig(pattern = "javascript:alert(*)"),
        )
        assertFalse(badScheme.isValid)
        assertNotNull(badScheme.error)
    }

    @Test
    fun generatesInChunks() {
        val config = BatchPatternConfig(
            pattern = "https://example.com/*.dat",
            from = BigInteger.ONE,
            to = BigInteger.valueOf(5),
            digits = 1,
        )
        val chunks = BatchUrlGenerator.generateChunked(config, chunkSize = 2).toList()
        assertEquals(3, chunks.size)
        assertEquals(listOf("https://example.com/1.dat", "https://example.com/2.dat"), chunks[0])
        assertEquals(listOf("https://example.com/3.dat", "https://example.com/4.dat"), chunks[1])
        assertEquals(listOf("https://example.com/5.dat"), chunks[2])
    }
}
