package com.ariaboost.app.integration.downloadengine

import com.ariaboost.app.component.downloads.DomainPartLimitEntity
import com.ariaboost.app.component.downloads.DownloadStatus
import com.ariaboost.app.component.downloads.DownloadTask
import com.ariaboost.app.component.downloads.SavedHttpCredentialEntity
import com.ariaboost.app.component.downloads.WebsiteDownloadLimitEntity
import java.net.URI
import java.util.Locale

object DomainLimiter {
    fun extractHost(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("magnet:", ignoreCase = true)) return null
        val host = runCatching { URI(trimmed).host }.getOrNull() ?: return null
        return host.removePrefix("[").removeSuffix("]").lowercase(Locale.US).takeIf { it.isNotBlank() }
    }

    fun matchesHost(host: String, pattern: String, includeSubdomains: Boolean = true): Boolean {
        val normalizedHost = host.trim().lowercase(Locale.US).trimEnd('.')
        val normalizedPattern = pattern.trim().lowercase(Locale.US).trimStart('.').trimEnd('.')
        if (normalizedHost.isEmpty() || normalizedPattern.isEmpty()) return false
        if (normalizedHost == normalizedPattern) return true
        return includeSubdomains && normalizedHost.endsWith(".$normalizedPattern")
    }

    fun resolveMaxParts(
        host: String?,
        requestedParts: Int,
        limits: List<DomainPartLimitEntity>,
    ): Int {
        if (host.isNullOrBlank() || limits.isEmpty()) return requestedParts
        val match = limits
            .filter { matchesHost(host, it.domain, includeSubdomains = true) }
            .maxByOrNull { it.domain.length }
            ?: return requestedParts
        return requestedParts.coerceAtMost(match.maxParts.coerceAtLeast(1))
    }

    fun canStartForHost(
        host: String?,
        existingTasks: List<DownloadTask>,
        limits: List<WebsiteDownloadLimitEntity>,
    ): Boolean {
        if (host.isNullOrBlank() || limits.isEmpty()) return true
        val match = limits
            .filter { matchesHost(host, it.domain, includeSubdomains = true) }
            .maxByOrNull { it.domain.length }
            ?: return true
        val activeCount = existingTasks.count { task ->
            task.status == DownloadStatus.ACTIVE &&
                extractHost(task.url)?.let { matchesHost(it, match.domain, includeSubdomains = true) } == true
        }
        return activeCount < match.maxConcurrent.coerceAtLeast(1)
    }

    fun findMatchingCredential(
        host: String?,
        credentials: List<SavedHttpCredentialEntity>,
    ): SavedHttpCredentialEntity? {
        if (host.isNullOrBlank() || credentials.isEmpty()) return null
        return credentials
            .filter { matchesHost(host, it.hostPattern, includeSubdomains = it.includeSubdomains) }
            .maxByOrNull { it.hostPattern.length }
    }
}
