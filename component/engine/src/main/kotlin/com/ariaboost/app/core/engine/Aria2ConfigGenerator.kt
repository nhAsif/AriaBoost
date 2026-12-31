package com.ariaboost.app.component.engine

import java.io.File

data class EngineLaunchConfig(
    val rpcPort: Int,
    val rpcSecret: String,
    val appPid: Int,
    val sessionFile: File,
    val logFile: File,
    val defaultDownloadDir: File,
    val caBundleFile: File?,
    val dnsServers: List<String> = emptyList(),
    val maxConcurrentDownloads: Int = 3,
    val defaultConnections: Int = 8,
    val speedLimitEnabled: Boolean = false,
    val maxOverallDownloadLimitBytes: Long = 0L,
    val maxOverallUploadLimitBytes: Long = 0L,
    val seedRatio: Double = 1.0,
    val seedTimeMinutes: Int = 60,
    val allowLocalPeerDiscovery: Boolean = false,
    val preAllocate: Boolean = true,
    val autoFileRenaming: Boolean = true,
    val connectionTimeoutSec: Int = 60,
    val retryEnabled: Boolean = true,
    val retryCount: Int = 5,
    val retryIntervalSec: Int = 3,
    val torrentConfig: TorrentEngineConfig? = null,
)

object Aria2ConfigGenerator {
    const val ARIA2_MAX_SPLIT = 16

    fun buildConfigText(config: EngineLaunchConfig): String = buildString {
        appendLine("enable-rpc=true")
        appendLine("rpc-listen-all=false")
        appendLine("rpc-allow-origin-all=false")
        appendLine("rpc-listen-port=${config.rpcPort}")
        appendLine("rpc-secret=${config.rpcSecret}")
        appendLine("rpc-max-request-size=64M")
        // Do not pass stop-with-process on Android; aria2's WatchProcessCommand exits early (~1s) under untrusted_app.
        appendLine("dir=${config.defaultDownloadDir.absolutePath}")
        appendLine("continue=true")
        appendLine("auto-file-renaming=${config.autoFileRenaming}")
        appendLine("content-disposition-default-utf8=true")
        appendLine("remote-time=true")
        appendLine("file-allocation=${if (config.preAllocate) "trunc" else "none"}")
        val tc = config.torrentConfig
        appendLine("disk-cache=${tc?.diskCacheSpec() ?: "16M"}")
        appendLine("max-concurrent-downloads=${config.maxConcurrentDownloads.coerceIn(1, 16)}")
        val clampedConnections = config.defaultConnections.coerceIn(1, ARIA2_MAX_SPLIT)
        appendLine("split=$clampedConnections")
        appendLine("max-connection-per-server=$clampedConnections")
        appendLine("min-split-size=1M")
        val dlLimit = if (config.speedLimitEnabled) config.maxOverallDownloadLimitBytes.coerceAtLeast(0L) else 0L
        val ulLimit = if (config.speedLimitEnabled) config.maxOverallUploadLimitBytes.coerceAtLeast(0L) else 0L
        appendLine("max-overall-download-limit=$dlLimit")
        appendLine("max-overall-upload-limit=$ulLimit")
        // In aria2c, max-tries=0 means unlimited retries; when retry is disabled use 1 attempt.
        val maxTries = if (!config.retryEnabled) 1 else config.retryCount.coerceAtLeast(0)
        val timeout = config.connectionTimeoutSec.coerceIn(5, 600)
        appendLine("max-tries=$maxTries")
        appendLine("retry-wait=${config.retryIntervalSec.coerceIn(0, 3600)}")
        appendLine("connect-timeout=$timeout")
        appendLine("timeout=$timeout")
        appendLine("check-certificate=true")
        config.caBundleFile?.takeIf { it.exists() && it.length() > 0 }?.let {
            appendLine("ca-certificate=${it.absolutePath}")
        }
        // Use Android's system resolver (getaddrinfo via netd) instead of c-ares so VPN/Private DNS work reliably.
        appendLine("async-dns=false")
        val dhtEnabled = tc?.dhtEnabled ?: true
        val pexEnabled = tc?.pexEnabled ?: true
        val lpdEnabled = tc?.lsdEnabled ?: config.allowLocalPeerDiscovery
        val effectiveSeedRatio = tc?.seedRatio ?: config.seedRatio
        val effectiveSeedTime = if (tc != null && !tc.seedFinished) 0 else (tc?.seedTimeMinutes ?: config.seedTimeMinutes)
        appendLine("enable-dht=$dhtEnabled")
        appendLine("enable-dht6=false")
        appendLine("enable-peer-exchange=$pexEnabled")
        appendLine("bt-enable-lpd=$lpdEnabled")
        if (tc != null) {
            appendLine("listen-port=${tc.listenPortSpec()}")
            appendLine("bt-require-crypto=${tc.requiresCrypto()}")
            appendLine("bt-min-crypto-level=${tc.minCryptoLevel()}")
            appendLine("bt-max-peers=${tc.maxPeers.coerceIn(0, 5000)}")
            val agent = tc.sanitizedPeerAgent()
            if (agent.isNotEmpty()) {
                appendLine("peer-agent=$agent")
            }
            if (tc.defaultTrackers.isNotEmpty()) {
                appendLine("bt-tracker=${tc.defaultTrackers.joinToString(",")}")
            }
        }
        appendLine("bt-save-metadata=true")
        appendLine("bt-load-saved-metadata=true")
        appendLine("follow-torrent=true")
        appendLine("follow-metalink=true")
        appendLine("seed-ratio=${"%.2f".format(java.util.Locale.US, effectiveSeedRatio.coerceAtLeast(0.0))}")
        appendLine("seed-time=${effectiveSeedTime.coerceAtLeast(0)}")
        appendLine("save-session=${config.sessionFile.absolutePath}")
        appendLine("save-session-interval=30")
        if (config.sessionFile.exists() && config.sessionFile.length() > 0) {
            appendLine("input-file=${config.sessionFile.absolutePath}")
        }
        appendLine("log=${config.logFile.absolutePath}")
        appendLine("log-level=notice")
        appendLine("console-log-level=warn")
    }

    fun writePrivateConfig(configFile: File, config: EngineLaunchConfig) {
        configFile.parentFile?.mkdirs()
        configFile.writeText(buildConfigText(config), Charsets.UTF_8)
        configFile.setReadable(false, false)
        configFile.setReadable(true, true)
        configFile.setWritable(false, false)
        configFile.setWritable(true, true)
    }
}
