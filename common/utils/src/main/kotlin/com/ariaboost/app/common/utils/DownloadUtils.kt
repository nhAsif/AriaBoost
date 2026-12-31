package com.ariaboost.app.common.utils

import java.net.InetAddress
import java.net.URI
import java.net.URLDecoder
import java.util.Locale

object DownloadUtils {
    private val allowedSchemes = setOf("http", "https", "ftp", "sftp", "magnet")
    private val forbiddenChars = Regex("[\\\\/:*?\"<>|\\u0000-\\u001F\\u007F]")
    private val bidiAndZeroWidthChars = Regex("[\\u200B-\\u200F\\u202A-\\u202E\\u2060\\u2066-\\u2069\\u061C\\uFEFF]")

    fun isAllowedScheme(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return false
        val colonIndex = trimmed.indexOf(':')
        if (colonIndex <= 0) return false
        val scheme = trimmed.substring(0, colonIndex).lowercase(Locale.US)
        return scheme in allowedSchemes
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
        var name = raw.replace(bidiAndZeroWidthChars, "")
            .replace('\\', '/')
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

    private val contentDispositionFilenameStarRegex = Regex(
        """filename\*\s*=\s*(?:[A-Za-z0-9-]+'[^']*')?([^;\r\n]+)""",
        RegexOption.IGNORE_CASE,
    )
    private val contentDispositionFilenameRegex = Regex(
        """filename\s*=\s*(?:"([^"]*)"|([^;\r\n]+))""",
        RegexOption.IGNORE_CASE,
    )

    fun extractFilenameFromUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.startsWith("magnet:", ignoreCase = true)) {
            val query = trimmed.substringAfter('?', "")
            val dn = query.split('&')
                .firstOrNull { it.startsWith("dn=", ignoreCase = true) }
                ?.substringAfter('=')
            val decoded = dn?.let { safeUrlDecode(it) }
            if (!decoded.isNullOrBlank()) return sanitizeFilename(decoded, "magnet-download")
            val xt = query.split('&')
                .firstOrNull { it.startsWith("xt=", ignoreCase = true) }
                ?.substringAfterLast(':')
                ?.take(8)
            return if (!xt.isNullOrBlank()) "torrent-$xt" else "magnet-download"
        }

        val query = trimmed.substringAfter('?', "").substringBefore('#')
        if (query.isNotEmpty()) {
            val queryParams = parseQueryParams(query)
            val disposition = queryParams["response-content-disposition"]
                ?: queryParams["content-disposition"]
            if (!disposition.isNullOrBlank()) {
                extractFilenameFromContentDisposition(disposition)?.let { return it }
            }
            val pathPart = runCatching { URI(trimmed).rawPath }.getOrNull()
                ?: trimmed.substringBefore('?').substringBefore('#')
            val pathSegment = pathPart.substringAfterLast('/')
            if (pathSegment.isBlank() || !pathSegment.contains('.')) {
                val queryFileName = queryParams["filename"]
                    ?: queryParams["file"]
                    ?: queryParams["name"]
                if (!queryFileName.isNullOrBlank()) {
                    return sanitizeFilename(queryFileName, "download")
                }
            }
        }

        val rawPath = runCatching { URI(trimmed).rawPath }.getOrNull()
            ?: trimmed.substringBefore('?').substringBefore('#')
        val candidate = rawPath.substringAfterLast('/')
        // Preserve literal '+' in URL paths; spaces in paths are encoded as %20.
        val decoded = safeUrlDecode(candidate.replace("+", "%2B"))
        return sanitizeFilename(decoded, "download")
    }

    private fun extractFilenameFromContentDisposition(rawDisposition: String): String? {
        val starMatch = contentDispositionFilenameStarRegex.find(rawDisposition)
            ?.groupValues?.getOrNull(1)?.trim()?.trim('"')
        if (!starMatch.isNullOrBlank()) {
            return sanitizeFilename(safeUrlDecode(starMatch), fallback = "").ifEmpty { null }
        }
        val plainMatch = contentDispositionFilenameRegex.find(rawDisposition)
        val rawName = plainMatch?.groupValues?.getOrNull(1)?.takeIf { it.isNotEmpty() }
            ?: plainMatch?.groupValues?.getOrNull(2)?.trim()
        if (!rawName.isNullOrBlank()) {
            return sanitizeFilename(rawName, fallback = "").ifEmpty { null }
        }
        return null
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        val result = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            if (eq <= 0) continue
            val key = safeUrlDecode(pair.substring(0, eq)).lowercase(Locale.US)
            val value = safeUrlDecode(pair.substring(eq + 1))
            if (value.isNotEmpty()) {
                result[key] = value
            }
        }
        return result
    }

    private fun safeUrlDecode(value: String): String =
        runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)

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

    fun formatSpeed(bytesPerSec: Long, useBitsPerSecond: Boolean = false): String {
        if (bytesPerSec <= 0L) return if (useBitsPerSecond) "0 bps" else "0 B/s"
        if (!useBitsPerSecond) return "${formatBytes(bytesPerSec)}/s"
        val bitsPerSec = bytesPerSec * 8.0
        val units = arrayOf("bps", "Kbps", "Mbps", "Gbps", "Tbps")
        var value = bitsPerSec
        var unit = 0
        while (value >= 1000.0 && unit < units.lastIndex) {
            value /= 1000.0
            unit++
        }
        return if (unit == 0) {
            "${bytesPerSec * 8L} bps"
        } else {
            String.format(Locale.US, if (value >= 100) "%.0f %s" else "%.1f %s", value, units[unit])
        }
    }

    fun formatDuration(millis: Long): String {
        if (millis <= 0L) return "0s"
        val seconds = millis / 1000L
        return when {
            seconds < 60 -> "${seconds}s"
            seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
            seconds < 86_400 -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
            else -> "${seconds / 86_400}d ${(seconds % 86_400) / 3600}h"
        }
    }

    fun formatEta(remainingBytes: Long, speedBytesPerSec: Long): String {
        if (remainingBytes <= 0L || speedBytesPerSec <= 0L) return "--"
        val seconds = remainingBytes / speedBytesPerSec
        return formatDuration(seconds * 1000L)
    }

    fun formatProgressText(
        template: String,
        completedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        activeTimeMs: Long = 0L,
        fileName: String = "",
        useBitsPerSecond: Boolean = false,
        includeActiveTimeInEta: Boolean = false,
    ): String {
        val percent = if (totalBytes > 0L) {
            ((completedBytes.toDouble() / totalBytes.toDouble()) * 100.0).coerceIn(0.0, 100.0)
        } else {
            0.0
        }
        val percentStr = if (totalBytes > 0L) String.format(Locale.US, "%.0f%%", percent) else "--%"
        val sizeStr = if (totalBytes > 0L) {
            "${formatBytes(completedBytes)} / ${formatBytes(totalBytes)}"
        } else {
            formatBytes(completedBytes)
        }
        val speedStr = formatSpeed(speedBytesPerSec, useBitsPerSecond)
        val rawEta = formatEta((totalBytes - completedBytes).coerceAtLeast(0L), speedBytesPerSec)
        val etaStr = if (includeActiveTimeInEta && activeTimeMs > 0L) {
            "$rawEta (${formatDuration(activeTimeMs)})"
        } else {
            rawEta
        }
        return template
            .replace("{percent}", percentStr)
            .replace("{size}", sizeStr)
            .replace("{done}", formatBytes(completedBytes))
            .replace("{total}", if (totalBytes > 0L) formatBytes(totalBytes) else "Unknown")
            .replace("{speed}", speedStr)
            .replace("{eta}", etaStr)
            .replace("{name}", fileName)
            .replace("  ", " ")
            .trim()
    }

    fun replaceOrAppendExtension(rawFileName: String, rawExtension: String): String {
        val cleanExt = rawExtension.trim().removePrefix(".").lowercase(Locale.US)
        if (cleanExt.isEmpty()) return sanitizeFilename(rawFileName)
        val base = sanitizeFilename(rawFileName, "download")
        val dot = base.lastIndexOf('.')
        val stem = if (dot > 0 && base.length - dot <= 12) base.substring(0, dot) else base
        return sanitizeFilename("$stem.$cleanExt", "download.$cleanExt")
    }

    fun isSecureUrl(rawUrl: String): Boolean {
        val lower = rawUrl.trim().lowercase(Locale.US)
        return lower.startsWith("https://") || lower.startsWith("sftp://")
    }

    fun formatTimestamp(millis: Long): String {
        if (millis <= 0L) return ""
        val fmt = java.text.SimpleDateFormat("MMM d, HH:mm", Locale.US)
        return fmt.format(java.util.Date(millis))
    }
}
