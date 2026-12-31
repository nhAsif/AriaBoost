package com.ariaboost.app.component.engine

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

class Aria2RpcClient(
    private val port: Int,
    private val secret: String,
    private val onLog: (String) -> Unit = {},
) {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private val requestId = AtomicLong(1L)
    private val pending = ConcurrentHashMap<String, CompletableDeferred<JsonElement>>()
    private val connectMutex = Mutex()
    @Volatile
    private var webSocket: WebSocket? = null
    @Volatile
    private var connected: Boolean = false

    private val _events = MutableSharedFlow<Aria2Event>(extraBufferCapacity = 64)
    val events: SharedFlow<Aria2Event> = _events.asSharedFlow()

    private suspend fun ensureConnected(): WebSocket = connectMutex.withLock {
        val current = webSocket
        if (current != null && connected) return current

        val opened = CompletableDeferred<Unit>()
        val request = Request.Builder()
            .url("ws://127.0.0.1:$port/jsonrpc")
            .build()

        val ws = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    connected = true
                    opened.complete(Unit)
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleIncoming(text)
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    connected = false
                    this@Aria2RpcClient.webSocket = null
                    val safeMsg = redactSecrets(t.message ?: "WebSocket connection failed", secret)
                    if (!opened.isCompleted) {
                        opened.completeExceptionally(IOException(safeMsg, t))
                    }
                    failAllPending(IOException(safeMsg))
                    onLog("RPC disconnected: $safeMsg")
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    connected = false
                    this@Aria2RpcClient.webSocket = null
                    failAllPending(IOException("RPC closed ($code)"))
                }
            },
        )
        webSocket = ws
        withTimeout(5_000L) { opened.await() }
        ws
    }

    private fun handleIncoming(text: String) {
        val response = runCatching { json.decodeFromString<Aria2RpcResponse>(text) }.getOrNull() ?: return
        val id = response.id
        if (id != null) {
            val deferred = pending.remove(id) ?: return
            val err = response.error
            if (err != null) {
                deferred.completeExceptionally(Aria2RpcException(err.code, redactSecrets(err.message, secret)))
            } else {
                deferred.complete(response.result ?: JsonPrimitive(""))
            }
            return
        }
        val event = parseAria2Event(response.method, response.params)
        if (event != null) {
            _events.tryEmit(event)
        }
    }

    private fun failAllPending(error: Throwable) {
        val iterator = pending.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            entry.value.completeExceptionally(error)
            iterator.remove()
        }
    }

    suspend fun call(method: String, params: JsonArray = JsonArray(emptyList())): JsonElement {
        val ws = ensureConnected()
        val id = requestId.getAndIncrement().toString()
        val authParams = buildJsonArray {
            add(JsonPrimitive("token:$secret"))
            params.forEach { add(it) }
        }
        val payload = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", id)
            put("method", method)
            put("params", authParams)
        }
        val deferred = CompletableDeferred<JsonElement>()
        pending[id] = deferred
        val sent = ws.send(payload.toString())
        if (!sent) {
            pending.remove(id)
            throw IOException("Failed to send RPC frame for $method")
        }
        return try {
            withTimeout(15_000L) { deferred.await() }
        } catch (t: Throwable) {
            pending.remove(id)
            throw t
        }
    }

    private fun optionsToJson(options: Map<String, String>): JsonObject = buildJsonObject {
        options.forEach { (k, v) -> put(k, v) }
    }

    suspend fun getVersion(): Aria2Version =
        json.decodeFromJsonElement(call("aria2.getVersion"))

    suspend fun addUri(uris: List<String>, options: Map<String, String> = emptyMap()): String {
        val params = buildJsonArray {
            add(buildJsonArray { uris.forEach { add(JsonPrimitive(it)) } })
            if (options.isNotEmpty()) add(optionsToJson(options))
        }
        return json.decodeFromJsonElement(call("aria2.addUri", params))
    }

    suspend fun addTorrent(
        torrentBase64: String,
        uris: List<String> = emptyList(),
        options: Map<String, String> = emptyMap(),
    ): String {
        val params = buildJsonArray {
            add(JsonPrimitive(torrentBase64))
            add(buildJsonArray { uris.forEach { add(JsonPrimitive(it)) } })
            if (options.isNotEmpty()) add(optionsToJson(options))
        }
        return json.decodeFromJsonElement(call("aria2.addTorrent", params))
    }

    suspend fun addMetalink(
        metalinkBase64: String,
        options: Map<String, String> = emptyMap(),
    ): List<String> {
        val params = buildJsonArray {
            add(JsonPrimitive(metalinkBase64))
            if (options.isNotEmpty()) add(optionsToJson(options))
        }
        return json.decodeFromJsonElement(call("aria2.addMetalink", params))
    }

    suspend fun pause(gid: String): String =
        json.decodeFromJsonElement(call("aria2.pause", buildJsonArray { add(JsonPrimitive(gid)) }))

    suspend fun forcePause(gid: String): String =
        json.decodeFromJsonElement(call("aria2.forcePause", buildJsonArray { add(JsonPrimitive(gid)) }))

    suspend fun pauseAll(): String =
        json.decodeFromJsonElement(call("aria2.pauseAll"))

    suspend fun unpause(gid: String): String =
        json.decodeFromJsonElement(call("aria2.unpause", buildJsonArray { add(JsonPrimitive(gid)) }))

    suspend fun unpauseAll(): String =
        json.decodeFromJsonElement(call("aria2.unpauseAll"))

    suspend fun remove(gid: String): String =
        json.decodeFromJsonElement(call("aria2.remove", buildJsonArray { add(JsonPrimitive(gid)) }))

    suspend fun forceRemove(gid: String): String =
        json.decodeFromJsonElement(call("aria2.forceRemove", buildJsonArray { add(JsonPrimitive(gid)) }))

    suspend fun removeDownloadResult(gid: String): String =
        json.decodeFromJsonElement(call("aria2.removeDownloadResult", buildJsonArray { add(JsonPrimitive(gid)) }))

    suspend fun tellStatus(gid: String, keys: List<String> = Aria2StatusKeys.SUMMARY): Aria2Status {
        val params = buildJsonArray {
            add(JsonPrimitive(gid))
            if (keys.isNotEmpty()) add(buildJsonArray { keys.forEach { add(JsonPrimitive(it)) } })
        }
        return json.decodeFromJsonElement(call("aria2.tellStatus", params))
    }

    suspend fun tellActive(keys: List<String> = Aria2StatusKeys.SUMMARY): List<Aria2Status> {
        val params = buildJsonArray {
            if (keys.isNotEmpty()) add(buildJsonArray { keys.forEach { add(JsonPrimitive(it)) } })
        }
        return json.decodeFromJsonElement(call("aria2.tellActive", params))
    }

    suspend fun tellWaiting(offset: Int = 0, num: Int = 100, keys: List<String> = Aria2StatusKeys.SUMMARY): List<Aria2Status> {
        val params = buildJsonArray {
            add(JsonPrimitive(offset))
            add(JsonPrimitive(num))
            if (keys.isNotEmpty()) add(buildJsonArray { keys.forEach { add(JsonPrimitive(it)) } })
        }
        return json.decodeFromJsonElement(call("aria2.tellWaiting", params))
    }

    suspend fun tellStopped(offset: Int = 0, num: Int = 100, keys: List<String> = Aria2StatusKeys.SUMMARY): List<Aria2Status> {
        val params = buildJsonArray {
            add(JsonPrimitive(offset))
            add(JsonPrimitive(num))
            if (keys.isNotEmpty()) add(buildJsonArray { keys.forEach { add(JsonPrimitive(it)) } })
        }
        return json.decodeFromJsonElement(call("aria2.tellStopped", params))
    }

    suspend fun getFiles(gid: String): List<Aria2File> =
        json.decodeFromJsonElement(call("aria2.getFiles", buildJsonArray { add(JsonPrimitive(gid)) }))

    suspend fun getPeers(gid: String): List<Aria2Peer> =
        json.decodeFromJsonElement(call("aria2.getPeers", buildJsonArray { add(JsonPrimitive(gid)) }))

    suspend fun getGlobalStat(): Aria2GlobalStat =
        json.decodeFromJsonElement(call("aria2.getGlobalStat"))

    suspend fun changeOption(gid: String, options: Map<String, String>): String {
        val params = buildJsonArray {
            add(JsonPrimitive(gid))
            add(optionsToJson(options))
        }
        return json.decodeFromJsonElement(call("aria2.changeOption", params))
    }

    suspend fun changeGlobalOption(options: Map<String, String>): String {
        val params = buildJsonArray { add(optionsToJson(options)) }
        return json.decodeFromJsonElement(call("aria2.changeGlobalOption", params))
    }

    suspend fun changePosition(gid: String, pos: Int, how: String = "POS_SET"): Int {
        val params = buildJsonArray {
            add(JsonPrimitive(gid))
            add(JsonPrimitive(pos))
            add(JsonPrimitive(how))
        }
        return json.decodeFromJsonElement(call("aria2.changePosition", params))
    }

    suspend fun saveSession(): String =
        json.decodeFromJsonElement(call("aria2.saveSession"))

    suspend fun shutdown(): String =
        json.decodeFromJsonElement(call("aria2.shutdown"))

    suspend fun forceShutdown(): String =
        json.decodeFromJsonElement(call("aria2.forceShutdown"))

    fun close() {
        connected = false
        webSocket?.close(1000, "Client closing")
        webSocket = null
        failAllPending(IOException("Client closed"))
        client.dispatcher.executorService.shutdown()
        client.connectionPool.evictAll()
    }
}
