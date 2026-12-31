package com.ariaboost.app.component.downloads

import java.util.Locale

data class CaptureRuleConfig(
    val skipEditor: Boolean = false,
    val autoStartOnSkip: Boolean = true,
    val showDialogWhenUnknownSize: Boolean = false,
    val showDialogWhenNotWifi: Boolean = false,
    val showDialogWhenLargeFile: Boolean = false,
    val largeFileThresholdBytes: Long = 100L * 1024L * 1024L,
    val showDialogWhenPasswordProtected: Boolean = false,
    val showDialogWhenTorrent: Boolean = false,
    val excludedExtensionsRaw: String = "",
)

data class CaptureCandidate(
    val url: String,
    val kind: DownloadKind = DownloadKind.URI,
    val contentLengthBytes: Long = -1L,
    val isWifiConnected: Boolean = true,
    val requiresPassword: Boolean = false,
)

enum class CaptureDecision {
    SKIP_AND_START,
    SKIP_AND_QUEUE_PAUSED,
    SHOW_EDITOR,
}

object CaptureRules {
    private val htmlExtensions = setOf("html", "htm", "php", "asp", "aspx", "jsp")

    fun parseExcludedExtensions(raw: String): Set<String> = raw
        .split(Regex("[,\\s;]+"))
        .map { it.trim().removePrefix(".").lowercase(Locale.US) }
        .filter { it.isNotEmpty() }
        .toSet()

    fun isExtensionExcluded(urlOrFilename: String, excludedExtensions: Set<String>): Boolean {
        if (excludedExtensions.isEmpty()) return false
        val path = urlOrFilename.substringBefore('?').substringBefore('#')
        val name = path.substringAfterLast('/')
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.lastIndex) return false
        val ext = name.substring(dot + 1).lowercase(Locale.US)
        return ext in excludedExtensions
    }

    fun isLikelyHtmlUrl(url: String): Boolean {
        val clean = url.trim().substringBefore('?').substringBefore('#')
        val last = clean.substringAfterLast('/')
        val dot = last.lastIndexOf('.')
        if (dot <= 0) return false
        val ext = last.substring(dot + 1).lowercase(Locale.US)
        return ext in htmlExtensions
    }

    fun shouldShowActionDialog(candidate: CaptureCandidate, config: CaptureRuleConfig): Boolean {
        if (config.showDialogWhenUnknownSize && candidate.contentLengthBytes <= 0L) return true
        if (config.showDialogWhenNotWifi && !candidate.isWifiConnected) return true
        if (config.showDialogWhenLargeFile &&
            candidate.contentLengthBytes > config.largeFileThresholdBytes
        ) {
            return true
        }
        if (config.showDialogWhenPasswordProtected && candidate.requiresPassword) return true
        if (config.showDialogWhenTorrent &&
            (candidate.kind == DownloadKind.TORRENT || candidate.kind == DownloadKind.MAGNET)
        ) {
            return true
        }
        return false
    }

    fun decide(candidate: CaptureCandidate, config: CaptureRuleConfig): CaptureDecision {
        if (!config.skipEditor) return CaptureDecision.SHOW_EDITOR
        if (shouldShowActionDialog(candidate, config)) return CaptureDecision.SHOW_EDITOR
        return if (config.autoStartOnSkip) {
            CaptureDecision.SKIP_AND_START
        } else {
            CaptureDecision.SKIP_AND_QUEUE_PAUSED
        }
    }
}
