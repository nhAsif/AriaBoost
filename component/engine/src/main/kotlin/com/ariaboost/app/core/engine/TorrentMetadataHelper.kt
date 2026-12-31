package com.ariaboost.app.component.engine

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class ParsedMagnet(
    val infoHash: String,
    val displayName: String? = null,
    val trackers: List<String> = emptyList(),
)

object TorrentMetadataHelper {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    private val HEX_40_REGEX = Regex("^[0-9a-fA-F]{40}$")
    private val BASE32_32_REGEX = Regex("^[A-Za-z2-7]{32}$")

    fun parseMagnet(magnetUri: String): ParsedMagnet? {
        val trimmed = magnetUri.trim()
        if (!trimmed.startsWith("magnet:?", ignoreCase = true)) return null
        val query = trimmed.substringAfter('?', "")
        if (query.isEmpty()) return null

        var infoHash: String? = null
        var displayName: String? = null
        val trackers = ArrayList<String>()

        for (pair in query.split('&')) {
            val key = pair.substringBefore('=').lowercase()
            val rawValue = pair.substringAfter('=', "")
            val value = runCatching {
                URLDecoder.decode(rawValue, StandardCharsets.UTF_8.name())
            }.getOrDefault(rawValue)

            when (key) {
                "xt" -> {
                    val extracted = extractInfoHashFromXt(value)
                    if (extracted != null) infoHash = extracted
                }
                "dn" -> if (value.isNotBlank()) displayName = value
                "tr" -> if (TrackerManager.isValidTrackerUrl(value)) trackers.add(value.trim())
            }
        }

        val resolvedHash = infoHash ?: return null
        return ParsedMagnet(
            infoHash = resolvedHash,
            displayName = displayName,
            trackers = trackers.distinct(),
        )
    }

    fun extractInfoHash(magnetUri: String): String? = parseMagnet(magnetUri)?.infoHash

    fun extractInfoHashFromXt(xtValue: String): String? {
        val prefix = "urn:btih:"
        if (!xtValue.startsWith(prefix, ignoreCase = true)) return null
        val hash = xtValue.substring(prefix.length).trim()
        return normalizeInfoHash(hash)
    }

    fun normalizeInfoHash(raw: String): String? {
        val trimmed = raw.trim()
        return when {
            HEX_40_REGEX.matches(trimmed) -> trimmed.lowercase()
            BASE32_32_REGEX.matches(trimmed) -> base32ToHex(trimmed)
            else -> null
        }
    }

    fun base32ToHex(base32: String): String? {
        val upper = base32.trim().uppercase()
        if (!BASE32_32_REGEX.matches(upper)) return null
        var buffer = 0
        var bitsLeft = 0
        val out = ArrayList<Byte>(20)
        for (ch in upper) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) return null
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                out.add(((buffer shr bitsLeft) and 0xFF).toByte())
            }
        }
        if (out.size != 20) return null
        return out.joinToString("") { "%02x".format(it) }
    }

    fun buildMagnetUri(
        infoHash: String,
        displayName: String? = null,
        trackers: List<String> = emptyList(),
    ): String {
        val normalized = normalizeInfoHash(infoHash) ?: infoHash.lowercase()
        return buildString {
            append("magnet:?xt=urn:btih:")
            append(normalized)
            if (!displayName.isNullOrBlank()) {
                append("&dn=")
                append(URLEncoder.encode(displayName, StandardCharsets.UTF_8.name()))
            }
            for (tracker in trackers.distinct()) {
                if (TrackerManager.isValidTrackerUrl(tracker)) {
                    append("&tr=")
                    append(URLEncoder.encode(tracker.trim(), StandardCharsets.UTF_8.name()))
                }
            }
        }
    }

    /**
     * Merges [extraTrackers] into an existing magnet URI without duplicating entries.
     */
    fun appendTrackersToMagnet(magnetUri: String, extraTrackers: List<String>): String {
        val parsed = parseMagnet(magnetUri) ?: return magnetUri
        val merged = TrackerManager.mergeTrackers(parsed.trackers, extraTrackers)
        return buildMagnetUri(parsed.infoHash, parsed.displayName, merged)
    }

    fun isSameInfoHash(a: String?, b: String?): Boolean {
        if (a.isNullOrBlank() || b.isNullOrBlank()) return false
        val na = normalizeInfoHash(a) ?: return false
        val nb = normalizeInfoHash(b) ?: return false
        return na == nb
    }
}
