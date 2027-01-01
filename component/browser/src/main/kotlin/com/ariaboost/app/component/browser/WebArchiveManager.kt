package com.ariaboost.app.component.browser

import android.content.Context
import android.webkit.WebView
import java.io.File

/**
 * Manages offline saved web pages (MHT via WebView.saveWebArchive or single-file HTML snapshots).
 */
class WebArchiveManager(
    private val context: Context,
) {
    fun defaultArchiveDir(): File = File(context.filesDir, "saved_pages").apply { mkdirs() }

    fun resolveArchiveDir(customPath: String?): File {
        if (!customPath.isNullOrBlank()) {
            val dir = File(customPath)
            if (dir.exists() || dir.mkdirs()) return dir
        }
        return defaultArchiveDir()
    }

    fun buildTargetFile(
        title: String,
        sourceUrl: String,
        useTitleAsFilename: Boolean,
        customDir: String? = null,
        extension: String = "mht",
    ): File {
        val dir = resolveArchiveDir(customDir)
        val baseName = if (useTitleAsFilename && title.isNotBlank()) {
            sanitizeFilename(title)
        } else {
            sanitizeFilename(sourceUrl.substringAfter("://").substringBefore('?').ifBlank { "page" })
        }
        var candidate = File(dir, "$baseName.$extension")
        var suffix = 1
        while (candidate.exists()) {
            candidate = File(dir, "${baseName}_$suffix.$extension")
            suffix++
        }
        return candidate
    }

    fun saveWebViewArchive(
        webView: WebView,
        title: String,
        sourceUrl: String,
        useTitleAsFilename: Boolean = true,
        customDir: String? = null,
        onComplete: (Result<SavedPageEntity>) -> Unit,
    ) {
        val target = buildTargetFile(
            title = title,
            sourceUrl = sourceUrl,
            useTitleAsFilename = useTitleAsFilename,
            customDir = customDir,
            extension = "mht",
        )
        webView.saveWebArchive(target.absolutePath, false) { savedPath ->
            if (savedPath.isNullOrBlank()) {
                onComplete(Result.failure(IllegalStateException("Failed to save web archive")))
                return@saveWebArchive
            }
            val savedFile = File(savedPath)
            onComplete(
                Result.success(
                    SavedPageEntity(
                        title = title.ifBlank { sourceUrl },
                        sourceUrl = sourceUrl,
                        localPath = savedFile.absolutePath,
                        sizeBytes = if (savedFile.exists()) savedFile.length() else 0L,
                        mimeType = "multipart/related",
                    ),
                ),
            )
        }
    }

    fun saveHtmlSnapshot(
        html: String,
        title: String,
        sourceUrl: String,
        useTitleAsFilename: Boolean = true,
        customDir: String? = null,
    ): Result<SavedPageEntity> = runCatching {
        val target = buildTargetFile(
            title = title,
            sourceUrl = sourceUrl,
            useTitleAsFilename = useTitleAsFilename,
            customDir = customDir,
            extension = "html",
        )
        target.writeText(html, Charsets.UTF_8)
        SavedPageEntity(
            title = title.ifBlank { sourceUrl },
            sourceUrl = sourceUrl,
            localPath = target.absolutePath,
            sizeBytes = target.length(),
            mimeType = "text/html",
        )
    }

    fun deleteArchiveFile(localPath: String): Boolean = runCatching {
        val file = File(localPath)
        !file.exists() || file.delete()
    }.getOrDefault(false)

    companion object {
        private val invalidFilenameChars = Regex("""[\\/:*?"<>|\s]+""")

        fun sanitizeFilename(raw: String, maxLength: Int = 80): String = raw
            .trim()
            .replace(invalidFilenameChars, "_")
            .trim('_', '.')
            .take(maxLength)
            .ifBlank { "saved_page" }

        /**
         * Time range presets for Clear History dialog (ms offset from now, or null for all time).
         */
        fun cutoffTimestampMs(range: HistoryClearRange, nowMs: Long = System.currentTimeMillis()): Long = when (range) {
            HistoryClearRange.LAST_HOUR -> nowMs - 3_600_000L
            HistoryClearRange.LAST_24_HOURS -> nowMs - 86_400_000L
            HistoryClearRange.LAST_7_DAYS -> nowMs - 7L * 86_400_000L
            HistoryClearRange.LAST_4_WEEKS -> nowMs - 28L * 86_400_000L
            HistoryClearRange.ALL_TIME -> 0L
        }
    }
}

enum class HistoryClearRange(val label: String) {
    LAST_HOUR("Last hour"),
    LAST_24_HOURS("Last 24 hours"),
    LAST_7_DAYS("Last 7 days"),
    LAST_4_WEEKS("Last 4 weeks"),
    ALL_TIME("All time"),
}
