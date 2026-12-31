package com.ariaboost.app.component.engine

/**
 * Engine-facing snapshot of BitTorrent preferences mapped to aria2c options.
 * Kept decoupled from :component:settings so :component:engine remains reusable.
 */
data class TorrentEngineConfig(
    val disabled: Boolean = false,
    val clientName: String = "",
    val randomPort: Boolean = true,
    val listenPort: Int = 6881,
    val dhtEnabled: Boolean = true,
    val lsdEnabled: Boolean = false,
    val pexEnabled: Boolean = true,
    val utpEnabled: Boolean = false,
    val upnpEnabled: Boolean = true,
    val natPmpEnabled: Boolean = true,
    val contactAllTrackers: Boolean = true,
    val defaultTrackers: List<String> = emptyList(),
    val validateHttpsTrackers: Boolean = false,
    val encryptIncomingCode: Int = ENCRYPT_PREFER,
    val encryptOutgoingCode: Int = ENCRYPT_PREFER,
    val encryptLevelCode: Int = LEVEL_BOTH,
    val maxConnections: Int = 500,
    val maxPeers: Int = 500,
    val seedFinished: Boolean = false,
    val seedRatio: Double = 1.0,
    val seedTimeMinutes: Int = 60,
    val diskCacheBytes: Int = 16 * 1024 * 1024,
) {
    /** aria2 requires `bt-require-crypto=true` when either direction forbids plaintext. */
    fun requiresCrypto(): Boolean =
        encryptIncomingCode == ENCRYPT_REQUIRE || encryptOutgoingCode == ENCRYPT_REQUIRE

    /** Maps 1DM encryption level codes to aria2's `bt-min-crypto-level` (`plain` or `arc4`). */
    fun minCryptoLevel(): String = when (encryptLevelCode) {
        LEVEL_FULL_STREAM_ONLY -> "arc4"
        LEVEL_BOTH_PREFER_FULL -> if (requiresCrypto()) "arc4" else "plain"
        else -> "plain"
    }

    /** Formats aria2's `listen-port` option. */
    fun listenPortSpec(): String = if (randomPort) {
        "6881-6999"
    } else {
        listenPort.coerceIn(1024, 65535).toString()
    }

    /** Formats aria2's `disk-cache` option from bytes (clamped to a safe mobile ceiling). */
    fun diskCacheSpec(): String {
        val bytes = diskCacheBytes.coerceIn(0, 64 * 1024 * 1024)
        return when {
            bytes == 0 -> "0"
            bytes % (1024 * 1024) == 0 -> "${bytes / (1024 * 1024)}M"
            bytes % 1024 == 0 -> "${bytes / 1024}K"
            else -> bytes.toString()
        }
    }

    /** Safe peer-agent header value (newlines/control chars stripped). */
    fun sanitizedPeerAgent(): String = clientName
        .replace(Regex("[\\r\\n\\t]"), " ")
        .trim()
        .take(64)

    companion object {
        const val ENCRYPT_PREFER = 0
        const val ENCRYPT_REQUIRE = 1
        const val ENCRYPT_DISABLE = 2

        const val LEVEL_BOTH = 0
        const val LEVEL_BOTH_PREFER_FULL = 1
        const val LEVEL_HANDSHAKE_ONLY = 2
        const val LEVEL_FULL_STREAM_ONLY = 3
    }
}
