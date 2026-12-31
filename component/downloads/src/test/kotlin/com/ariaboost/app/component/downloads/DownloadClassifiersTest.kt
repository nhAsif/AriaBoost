package com.ariaboost.app.component.downloads

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.file.Files

class DownloadClassifiersTest {

    @Test
    fun categorizesModernImageVideoAndSubtitleExtensions() {
        assertEquals(DownloadCategory.IMAGES, DownloadClassifiers.categorize("photo.avif", DownloadKind.URI))
        assertEquals(DownloadCategory.IMAGES, DownloadClassifiers.categorize("shot.heic", DownloadKind.URI))
        assertEquals(DownloadCategory.IMAGES, DownloadClassifiers.categorize("shot.heif", DownloadKind.URI))
        assertEquals(DownloadCategory.IMAGES, DownloadClassifiers.categorize("art.jxl", DownloadKind.URI))
        assertEquals(DownloadCategory.VIDEO, DownloadClassifiers.categorize("movie.mkv", DownloadKind.URI))
        assertEquals(DownloadCategory.SUBTITLES, DownloadClassifiers.categorize("en.srt", DownloadKind.URI))
        assertEquals(DownloadCategory.SUBTITLES, DownloadClassifiers.categorize("en.vtt", DownloadKind.URI))
        assertEquals(DownloadCategory.SUBTITLES, DownloadClassifiers.categorize("en.ass", DownloadKind.URI))
        assertEquals(DownloadCategory.SUBTITLES, DownloadClassifiers.categorize("en.idx", DownloadKind.URI))
        assertEquals(DownloadCategory.SUBTITLES, DownloadClassifiers.categorize("en.sub", DownloadKind.URI))
    }

    @Test
    fun resolvesCatalogedAndHiddenDirectories() {
        val base = File("/downloads/AriaBoost")
        val priv = File("/data/data/com.ariaboost.app/files/private_downloads")

        assertEquals(
            File(base, "Subtitles"),
            DownloadClassifiers.resolveTargetDir(base, priv, DownloadCategory.SUBTITLES, catalogingEnabled = true, hiddenFile = false),
        )
        assertEquals(
            base,
            DownloadClassifiers.resolveTargetDir(base, priv, DownloadCategory.VIDEO, catalogingEnabled = false, hiddenFile = false),
        )
        assertEquals(
            priv,
            DownloadClassifiers.resolveTargetDir(base, priv, DownloadCategory.VIDEO, catalogingEnabled = true, hiddenFile = true),
        )
    }

    @Test
    fun resolvesFilenameConflictsForAutoRenameAndOverwrite() {
        val tempDir = Files.createTempDirectory("ariaboost_conflict_test").toFile()
        try {
            val existing = File(tempDir, "archive.zip").apply { writeBytes(ByteArray(10)) }
            assertEquals(
                existing,
                DownloadClassifiers.resolveConflictFile(tempDir, "archive.zip", expectedSize = 20L, overwrite = true),
            )
            assertEquals(
                File(tempDir, "archive (1).zip"),
                DownloadClassifiers.resolveConflictFile(tempDir, "archive.zip", expectedSize = 20L, overwrite = false),
            )
            assertEquals(
                existing,
                DownloadClassifiers.resolveConflictFile(tempDir, "archive.zip", expectedSize = 10L, overwrite = false),
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
