package app.ariaboost.core.engine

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
    fun configBindsLoopbackAndPassesStopWithProcess() {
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
        assertTrue(cfg.contains("stop-with-process=4321"))
        assertTrue(cfg.contains("check-certificate=true"))
        assertTrue(cfg.contains("bt-enable-lpd=false"))
        assertTrue(cfg.contains("async-dns-server=1.1.1.1,8.8.8.8"))
    }
}
