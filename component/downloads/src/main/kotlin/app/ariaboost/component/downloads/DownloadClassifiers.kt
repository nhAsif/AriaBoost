package app.ariaboost.component.downloads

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
            "mp4", "mkv", "avi", "mov", "webm", "flv", "m4v", "ts" -> DownloadCategory.VIDEO
            "mp3", "flac", "wav", "aac", "ogg", "opus", "m4a" -> DownloadCategory.AUDIO
            "jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "svg" -> DownloadCategory.IMAGES
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "epub", "csv" -> DownloadCategory.DOCUMENTS
            "zip", "rar", "7z", "tar", "gz", "bz2", "xz", "iso" -> DownloadCategory.ARCHIVES
            "apk", "apks", "xapk", "aab", "exe", "dmg", "deb", "rpm", "appimage" -> DownloadCategory.APPS
            "torrent" -> DownloadCategory.TORRENTS
            else -> DownloadCategory.OTHER
        }
    }
}
