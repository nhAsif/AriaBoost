package com.ariaboost.app.component.engine

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EngineModelsTest {

    @Test
    fun redactsRpcSecretAndAuthHeaders() {
        val input = "Failed Authorization: Bearer abc123 Cookie: sid=xyz secret=mysecret123 token:mysecret123"
        val result = redactSecrets(input, "mysecret123")
        assertFalse(result.contains("mysecret123"))
        assertFalse(result.contains("Bearer abc123"))
        assertFalse(result.contains("sid=xyz"))
        assertTrue(result.contains("[REDACTED]"))
    }

    @Test
    fun parsesDownloadCompleteEvent() {
        val params: JsonArray = buildJsonArray {
            add(buildJsonObject { put("gid", "a1b2c3d4") })
        }
        val event = parseAria2Event("aria2.onDownloadComplete", params)
        assertNotNull(event)
        assertTrue(event is Aria2Event.Completed)
        assertEquals("a1b2c3d4", event?.gid)
    }

    @Test
    fun configBindsLoopbackAndOmitsStopWithProcess() {
        val cfg = Aria2ConfigGenerator.buildConfigText(
            EngineLaunchConfig(
                rpcPort = 16800,
                rpcSecret = "testsecret",
                appPid = 4321,
                sessionFile = File("/tmp/nonexistent-session"),
                logFile = File("/tmp/aria2.log"),
                defaultDownloadDir = File("/tmp/downloads"),
                caBundleFile = null,
                dnsServers = listOf("1.1.1.1", "8.8.8.8"),
            ),
        )
        assertTrue(cfg.contains("rpc-listen-all=false"))
        assertTrue(cfg.contains("rpc-listen-port=16800"))
        assertFalse(cfg.contains("stop-with-process="))
        assertTrue(cfg.contains("check-certificate=true"))
        assertTrue(cfg.contains("bt-enable-lpd=false"))
        assertTrue(cfg.contains("async-dns=false"))
        assertTrue(cfg.contains("file-allocation=trunc"))
        assertTrue(cfg.contains("max-overall-download-limit=0"))
        assertTrue(cfg.contains("max-overall-upload-limit=0"))
    }

    @Test
    fun configAppliesRetryTimeoutPreAllocateAndSpeedLimitToggles() {
        val unlimited = Aria2ConfigGenerator.buildConfigText(
            EngineLaunchConfig(
                rpcPort = 16800,
                rpcSecret = "secret",
                appPid = 1,
                sessionFile = File("/tmp/nonexistent-session"),
                logFile = File("/tmp/aria2.log"),
                defaultDownloadDir = File("/tmp/downloads"),
                caBundleFile = null,
                defaultConnections = 32,
                speedLimitEnabled = false,
                maxOverallDownloadLimitBytes = 512_000L,
                maxOverallUploadLimitBytes = 128_000L,
                preAllocate = false,
                autoFileRenaming = false,
                connectionTimeoutSec = 90,
                retryEnabled = true,
                retryCount = 0,
                retryIntervalSec = 10,
            ),
        )
        assertTrue(unlimited.contains("split=16"))
        assertTrue(unlimited.contains("max-connection-per-server=16"))
        assertTrue(unlimited.contains("file-allocation=none"))
        assertTrue(unlimited.contains("auto-file-renaming=false"))
        assertTrue(unlimited.contains("max-overall-download-limit=0"))
        assertTrue(unlimited.contains("max-overall-upload-limit=0"))
        assertTrue(unlimited.contains("max-tries=0"))
        assertTrue(unlimited.contains("retry-wait=10"))
        assertTrue(unlimited.contains("connect-timeout=90"))
        assertTrue(unlimited.contains("timeout=90"))

        val limitedAndNoRetry = Aria2ConfigGenerator.buildConfigText(
            EngineLaunchConfig(
                rpcPort = 16800,
                rpcSecret = "secret",
                appPid = 1,
                sessionFile = File("/tmp/nonexistent-session"),
                logFile = File("/tmp/aria2.log"),
                defaultDownloadDir = File("/tmp/downloads"),
                caBundleFile = null,
                speedLimitEnabled = true,
                maxOverallDownloadLimitBytes = 512_000L,
                maxOverallUploadLimitBytes = 128_000L,
                retryEnabled = false,
                retryCount = 0,
            ),
        )
        assertTrue(limitedAndNoRetry.contains("max-overall-download-limit=512000"))
        assertTrue(limitedAndNoRetry.contains("max-overall-upload-limit=128000"))
        assertTrue(limitedAndNoRetry.contains("max-tries=1"))
    }

    @Test
    fun configAppliesTorrentPrivacyEncryptionAndTrackers() {
        val cfg = Aria2ConfigGenerator.buildConfigText(
            EngineLaunchConfig(
                rpcPort = 16800,
                rpcSecret = "secret",
                appPid = 1,
                sessionFile = File("/tmp/nonexistent-session"),
                logFile = File("/tmp/aria2.log"),
                defaultDownloadDir = File("/tmp/downloads"),
                caBundleFile = null,
                torrentConfig = TorrentEngineConfig(
                    clientName = "AriaBoost/1.0\nInjected",
                    randomPort = false,
                    listenPort = 51413,
                    dhtEnabled = false,
                    lsdEnabled = true,
                    pexEnabled = false,
                    encryptIncomingCode = TorrentEngineConfig.ENCRYPT_REQUIRE,
                    encryptOutgoingCode = TorrentEngineConfig.ENCRYPT_PREFER,
                    encryptLevelCode = TorrentEngineConfig.LEVEL_FULL_STREAM_ONLY,
                    maxPeers = 120,
                    seedFinished = false,
                    seedRatio = 2.0,
                    seedTimeMinutes = 90,
                    defaultTrackers = listOf("udp://tracker.example:6969/announce", "https://t2.example/announce"),
                    diskCacheBytes = 4 * 1024 * 1024,
                ),
            ),
        )
        assertTrue(cfg.contains("listen-port=51413"))
        assertTrue(cfg.contains("enable-dht=false"))
        assertTrue(cfg.contains("bt-enable-lpd=true"))
        assertTrue(cfg.contains("enable-peer-exchange=false"))
        assertTrue(cfg.contains("bt-require-crypto=true"))
        assertTrue(cfg.contains("bt-min-crypto-level=arc4"))
        assertTrue(cfg.contains("bt-max-peers=120"))
        assertTrue(cfg.contains("peer-agent=AriaBoost/1.0 Injected"))
        assertTrue(cfg.contains("bt-tracker=udp://tracker.example:6969/announce,https://t2.example/announce"))
        assertTrue(cfg.contains("seed-time=0"))
        assertTrue(cfg.contains("disk-cache=4M"))
    }
}
