package app.ariaboost.core.engine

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
    val maxOverallDownloadLimitBytes: Long = 0L,
    val maxOverallUploadLimitBytes: Long = 0L,
    val seedRatio: Double = 1.0,
    val seedTimeMinutes: Int = 60,
    val allowLocalPeerDiscovery: Boolean = false,
)

object Aria2ConfigGenerator {
    fun buildConfigText(config: EngineLaunchConfig): String = buildString {
        appendLine("enable-rpc=true")
        appendLine("rpc-listen-all=false")
        appendLine("rpc-allow-origin-all=false")
        appendLine("rpc-listen-port=${config.rpcPort}")
        appendLine("rpc-secret=${config.rpcSecret}")
        appendLine("rpc-max-request-size=64M")
        appendLine("stop-with-process=${config.appPid}")
        appendLine("dir=${config.defaultDownloadDir.absolutePath}")
        appendLine("continue=true")
        appendLine("auto-file-renaming=true")
        appendLine("content-disposition-default-utf8=true")
        appendLine("remote-time=true")
        appendLine("file-allocation=trunc")
        appendLine("disk-cache=16M")
        appendLine("max-concurrent-downloads=${config.maxConcurrentDownloads.coerceIn(1, 16)}")
        appendLine("split=${config.defaultConnections.coerceIn(1, 16)}")
        appendLine("max-connection-per-server=${config.defaultConnections.coerceIn(1, 16)}")
        appendLine("min-split-size=1M")
        appendLine("max-overall-download-limit=${config.maxOverallDownloadLimitBytes.coerceAtLeast(0L)}")
        appendLine("max-overall-upload-limit=${config.maxOverallUploadLimitBytes.coerceAtLeast(0L)}")
        appendLine("max-tries=5")
        appendLine("retry-wait=3")
        appendLine("connect-timeout=20")
        appendLine("timeout=30")
        appendLine("check-certificate=true")
        config.caBundleFile?.takeIf { it.exists() && it.length() > 0 }?.let {
            appendLine("ca-certificate=${it.absolutePath}")
        }
        // Android has no /etc/resolv.conf; pass active DNS servers to c-ares when known.
        val validDns = config.dnsServers.filter { it.isNotBlank() && !it.contains(" ") }.distinct()
        if (validDns.isNotEmpty()) {
            appendLine("async-dns=true")
            appendLine("async-dns-server=${validDns.joinToString(",")}")
        } else {
            appendLine("async-dns=false")
        }
        appendLine("enable-dht=true")
        appendLine("enable-dht6=false")
        appendLine("enable-peer-exchange=true")
        appendLine("bt-enable-lpd=${config.allowLocalPeerDiscovery}")
        appendLine("bt-save-metadata=true")
        appendLine("bt-load-saved-metadata=true")
        appendLine("follow-torrent=true")
        appendLine("follow-metalink=true")
        appendLine("seed-ratio=${"%.2f".format(java.util.Locale.US, config.seedRatio.coerceAtLeast(0.0))}")
        appendLine("seed-time=${config.seedTimeMinutes.coerceAtLeast(0)}")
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
