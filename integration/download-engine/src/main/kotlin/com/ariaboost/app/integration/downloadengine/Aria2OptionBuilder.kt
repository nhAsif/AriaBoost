package com.ariaboost.app.integration.downloadengine

import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.AddDownloadRequest
import com.ariaboost.app.component.downloads.DownloadKind
import java.util.Locale

fun buildAria2OptionsFromRequest(
    request: AddDownloadRequest,
    saveDir: String,
): Map<String, String> = buildMap {
    put("dir", saveDir)
    if (request.fileName.isNotBlank() && request.kind == DownloadKind.URI) {
        put("out", DownloadUtils.sanitizeFilename(request.fileName))
    }
    val conns = request.connections.coerceIn(1, 16)
    put("split", conns.toString())
    put("max-connection-per-server", conns.toString())
    if (request.maxSpeedBytesPerSec > 0L) {
        put("max-download-limit", request.maxSpeedBytesPerSec.toString())
    }
    if (request.uploadLimitBytesPerSec > 0L) {
        put("max-upload-limit", request.uploadLimitBytesPerSec.toString())
    }
    if (!request.retryEnabled) {
        put("max-tries", "1")
    } else if (request.retryCount >= 0) {
        put("max-tries", request.retryCount.toString())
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
