package app.ariaboost.core.data

import java.net.InetAddress
import java.net.URI
import java.net.URLDecoder
import java.util.Locale

object DownloadUtils {
    private val allowedSchemes = setOf("http", "https", "ftp", "sftp", "magnet")
    private val forbiddenChars = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F\\u007F]")

    fun isAllowedScheme(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val colonIndex = trimmed.indexOf(':')
        if (colonIndex <= 0) return false
        val scheme = trimmed.substring(0, colonIndex).lowercase(Locale.US)
        return scheme in allowedSchemes
    }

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

    fun isLocalNetworkUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (!isAllowedScheme(trimmed) || trimmed.startsWith("magnet:", ignoreCase = true)) return false
        val host = runCatching { URI(trimmed).host?.lowercase(Locale.US) }.getOrNull() ?: return false
        if (host == "localhost" || host.endsWith(".local") || host.endsWith(".lan")) return true
        val cleanedHost = host.removePrefix("[").removeSuffix("]")
        val numericIp = parseIpv4OrNull(cleanedHost)
        if (numericIp != null) {
            val (a, b) = numericIp
            return a == 127 || a == 10 ||
                (a == 172 && b in 16..31) ||
                (a == 192 && b == 168) ||
                (a == 169 && b == 254)
        }
        return runCatching {
            val addr = InetAddress.getByName(cleanedHost)
            addr.isLoopbackAddress || addr.isLinkLocalAddress || addr.isSiteLocalAddress
        }.getOrDefault(false)
    }

    private fun parseIpv4OrNull(host: String): Pair<Int, Int>? {
        val parts = host.split('.')
        if (parts.size != 4) return null
        val nums = parts.map { it.toIntOrNull() ?: return null }
        if (nums.any { it !in 0..255 }) return null
        return nums[0] to nums[1]
    }

    fun sanitizeFilename(raw: String, fallback: String = "download"): String {
        var name = raw.replace('\\', '/')
            .substringAfterLast('/')
            .trim()
        name = name.replace("..", "_")
        name = name.replace(forbiddenChars, "_")
        name = name.trim(' ', '.', '_')
        if (name.isEmpty()) return fallback
        if (name.length > 180) {
            val dot = name.lastIndexOf('.')
            name = if (dot > 0 && name.length - dot <= 16) {
                val ext = name.substring(dot)
                name.substring(0, 180 - ext.length) + ext
            } else {
                name.take(180)
            }
        }
        return name.ifBlank { fallback }
    }

    fun extractFilenameFromUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.startsWith("magnet:", ignoreCase = true)) {
            val query = trimmed.substringAfter('?', "")
            val dn = query.split('&')
                .firstOrNull { it.startsWith("dn=", ignoreCase = true) }
                ?.substringAfter('=')
            val decoded = dn?.let { runCatching { URLDecoder.decode(it, "UTF-8") }.getOrNull() }
            if (!decoded.isNullOrBlank()) return sanitizeFilename(decoded, "magnet-download")
            val xt = query.split('&')
                .firstOrNull { it.startsWith("xt=", ignoreCase = true) }
                ?.substringAfterLast(':')
                ?.take(8)
            return if (!xt.isNullOrBlank()) "torrent-$xt" else "magnet-download"
        }
        val path = runCatching { URI(trimmed).path }.getOrNull()
            ?: trimmed.substringBefore('?').substringBefore('#')
        val candidate = path.substringAfterLast('/')
        val decoded = runCatching { URLDecoder.decode(candidate, "UTF-8") }.getOrDefault(candidate)
        return sanitizeFilename(decoded, "download")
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

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        return if (unit == 0) {
            "${bytes} B"
        } else {
            String.format(Locale.US, if (value >= 100) "%.0f %s" else "%.1f %s", value, units[unit])
        }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        return if (bytesPerSec <= 0L) "0 B/s" else "${formatBytes(bytesPerSec)}/s"
    }

    fun formatEta(remainingBytes: Long, speedBytesPerSec: Long): String {
        if (remainingBytes <= 0L || speedBytesPerSec <= 0L) return "--"
        val seconds = remainingBytes / speedBytesPerSec
        return when {
            seconds < 60 -> "${seconds}s"
            seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
            seconds < 86_400 -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
            else -> "${seconds / 86_400}d ${(seconds % 86_400) / 3600}h"
        }
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return ""
        val fmt = java.text.SimpleDateFormat("MMM d, HH:mm", Locale.US)
        return fmt.format(java.util.Date(millis))
    }

    fun buildAria2OptionsFromRequest(
        request: AddDownloadRequest,
        saveDir: String,
    ): Map<String, String> = buildMap {
        put("dir", saveDir)
        if (request.fileName.isNotBlank() && request.kind == DownloadKind.URI) {
            put("out", sanitizeFilename(request.fileName))
        }
        val conns = request.connections.coerceIn(1, 16)
        put("split", conns.toString())
        put("max-connection-per-server", conns.toString())
        if (request.maxSpeedBytesPerSec > 0L) {
            put("max-download-limit", request.maxSpeedBytesPerSec.toString())
        }
        if (request.startPaused) {
            put("pause", "true")
        }
        if (request.referer.isNotBlank()) {
            put("referer", request.referer.trim())
        }
        if (request.userAgent.isNotBlank()) {
            put("user-agent", request.userAgent.trim())
        }
        if (request.httpUser.isNotBlank()) {
            put("http-user", request.httpUser.trim())
        }
        if (request.httpPass.isNotBlank()) {
            put("http-passwd", request.httpPass)
        }
        val allHeaders = buildList {
            request.headers.map { it.trim() }.filter { it.isNotEmpty() }.forEach(::add)
            if (request.cookie.isNotBlank()) {
                add("Cookie: ${request.cookie.trim()}")
            }
        }
        if (allHeaders.isNotEmpty()) {
            put("header", allHeaders.joinToString("\n"))
        }
        if (request.checksum.isNotBlank()) {
            put("checksum", "${request.checksumType.trim().lowercase(Locale.US)}=${request.checksum.trim()}")
        }
    }
}
