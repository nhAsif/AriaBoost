package com.ariaboost.app.component.downloads

import java.io.File
import java.util.Locale

object DownloadClassifiers {
    fun detectKind(rawUrl: String): DownloadKind {
        val trimmed = rawUrl.trim().lowercase(Locale.US)
        return when {
            trimmed.startsWith("magnet:") -> DownloadKind.MAGNET
            trimmed.substringBefore('?').endsWith(".torrent") -> DownloadKind.TORRENT
            trimmed.substringBefore('?').endsWith(".metalink") ||
                trimmed.substringBefore('?').endsWith(".meta4") -> DownloadKind.METALINK
            else -> DownloadKind.URI
        }
    }

    fun categorize(fileName: String, kind: DownloadKind): DownloadCategory {
        if (kind == DownloadKind.MAGNET || kind == DownloadKind.TORRENT) return DownloadCategory.TORRENTS
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "mp4", "mkv", "avi", "mov", "webm", "flv", "m4v", "ts", "wmv", "3gp" -> DownloadCategory.VIDEO
            "mp3", "flac", "wav", "aac", "ogg", "opus", "m4a", "wma", "alac" -> DownloadCategory.AUDIO
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif", "avif", "jxl", "svg" -> DownloadCategory.IMAGES
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "epub", "csv", "rtf", "odt" -> DownloadCategory.DOCUMENTS
            "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso", "zst" -> DownloadCategory.ARCHIVES
            "apk", "apks", "xapk", "aab", "exe", "dmg", "deb", "rpm", "appimage", "msi" -> DownloadCategory.APPS
            "srt", "vtt", "ass", "ssa", "idx", "sub" -> DownloadCategory.SUBTITLES
            "torrent" -> DownloadCategory.TORRENTS
            else -> DownloadCategory.OTHER
        }
    }

    fun resolveTargetDir(
        baseDir: File,
        privateDir: File,
        category: DownloadCategory,
        catalogingEnabled: Boolean,
        hiddenFile: Boolean,
    ): File {
        if (hiddenFile) return privateDir
        if (!catalogingEnabled || category == DownloadCategory.ALL) return baseDir
        return File(baseDir, category.folderName)
    }

    fun resolveConflictFile(
        dir: File,
        sanitizedName: String,
        expectedSize: Long,
        overwrite: Boolean,
    ): File {
        val candidate = File(dir, sanitizedName)
        if (overwrite || !candidate.exists()) return candidate
        if (expectedSize > 0L && candidate.length() == expectedSize) return candidate
        val dot = sanitizedName.lastIndexOf('.')
        val stem = if (dot > 0) sanitizedName.substring(0, dot) else sanitizedName
        val ext = if (dot > 0) sanitizedName.substring(dot) else ""
        var index = 1
        while (true) {
            val next = File(dir, "$stem ($index)$ext")
            if (!next.exists()) return next
            index++
        }
    }
}
