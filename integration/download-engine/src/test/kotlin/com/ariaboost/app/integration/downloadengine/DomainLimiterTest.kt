package com.ariaboost.app.integration.downloadengine

import com.ariaboost.app.component.downloads.DomainPartLimitEntity
import com.ariaboost.app.component.downloads.DownloadCategory
import com.ariaboost.app.component.downloads.DownloadKind
import com.ariaboost.app.component.downloads.DownloadStatus
import com.ariaboost.app.component.downloads.DownloadTask
import com.ariaboost.app.component.downloads.SavedHttpCredentialEntity
import com.ariaboost.app.component.downloads.WebsiteDownloadLimitEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainLimiterTest {

    @Test
    fun matchesExactAndSubdomainHosts() {
        assertTrue(DomainLimiter.matchesHost("cdn.example.com", "example.com", includeSubdomains = true))
        assertFalse(DomainLimiter.matchesHost("cdn.example.com", "example.com", includeSubdomains = false))
        assertTrue(DomainLimiter.matchesHost("example.com", "example.com", includeSubdomains = false))
        assertFalse(DomainLimiter.matchesHost("notexample.com", "example.com", includeSubdomains = true))
    }

    @Test
    fun capsConnectionsByMostSpecificDomainRule() {
        val rules = listOf(
            DomainPartLimitEntity(domain = "example.com", maxParts = 4),
            DomainPartLimitEntity(domain = "fast.example.com", maxParts = 6),
        )
        assertEquals(4, DomainLimiter.resolveMaxParts("cdn.example.com", 16, rules))
        assertEquals(6, DomainLimiter.resolveMaxParts("fast.example.com", 16, rules))
        assertEquals(16, DomainLimiter.resolveMaxParts("other.org", 16, rules))
    }

    @Test
    fun gatesConcurrentTasksPerDomain() {
        val limits = listOf(WebsiteDownloadLimitEntity(domain = "mirror.example.com", maxConcurrent = 1))
        val active = listOf(fakeTask("https://mirror.example.com/a.iso", DownloadStatus.ACTIVE))
        val paused = listOf(fakeTask("https://mirror.example.com/a.iso", DownloadStatus.PAUSED))

        assertFalse(DomainLimiter.canStartForHost("mirror.example.com", active, limits))
        assertTrue(DomainLimiter.canStartForHost("mirror.example.com", paused, limits))
        assertTrue(DomainLimiter.canStartForHost("other.example.org", active, limits))
    }

    @Test
    fun matchesSavedCredentialsRespectingSubdomainFlag() {
        val creds = listOf(
            SavedHttpCredentialEntity("1", "example.com", includeSubdomains = false, username = "root", encryptedPassword = "x"),
            SavedHttpCredentialEntity("2", "dl.example.com", includeSubdomains = true, username = "dluser", encryptedPassword = "y"),
        )
        assertEquals("root", DomainLimiter.findMatchingCredential("example.com", creds)?.username)
        assertEquals("dluser", DomainLimiter.findMatchingCredential("eu.dl.example.com", creds)?.username)
        assertNull(DomainLimiter.findMatchingCredential("api.example.com", creds))
    }

    private fun fakeTask(url: String, status: DownloadStatus) = DownloadTask(
        id = "1",
        aria2Gid = null,
        url = url,
        mirrors = emptyList(),
        fileName = "a.iso",
        saveDir = "/tmp",
        safTreeUri = null,
        stagingDir = null,
        category = DownloadCategory.ARCHIVES,
        kind = DownloadKind.URI,
        status = status,
        totalBytes = 0,
        completedBytes = 0,
        uploadedBytes = 0,
        downloadSpeed = 0,
        uploadSpeed = 0,
        connections = 1,
        activeConnections = 0,
        seeders = 0,
        maxSpeedBytesPerSec = 0,
        queueOrder = 0,
        errorCode = null,
        errorMessage = null,
        infoHash = null,
        seedRatio = 0.0,
        seedTimeMinutes = 0,
        createdAt = 0,
        updatedAt = 0,
        completedAt = null,
    )
}
