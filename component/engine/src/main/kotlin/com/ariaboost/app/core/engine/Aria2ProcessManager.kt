package com.ariaboost.app.component.engine

import android.content.Context
import android.net.ConnectivityManager
import android.os.Environment
import android.os.Process as AndroidProcess
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.security.SecureRandom
import java.util.ArrayDeque

class Aria2ProcessManager(
    private val context: Context,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val startMutex = Mutex()
    private val logLock = Any()
    private val logRing = ArrayDeque<String>(MAX_LOG_LINES)

    private var process: java.lang.Process? = null
    private var logReaderJob: Job? = null
    private var eventForwardJob: Job? = null
    private var currentSecret: String? = null

    @Volatile
    var rpcClient: Aria2RpcClient? = null
        private set

    private val _state = MutableStateFlow<EngineState>(EngineState.Stopped)
    val state: StateFlow<EngineState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<Aria2Event>(extraBufferCapacity = 64)
    val events: SharedFlow<Aria2Event> = _events.asSharedFlow()

    private val _logs = MutableStateFlow<List<String>>(emptyList())
    val logs: StateFlow<List<String>> = _logs.asStateFlow()

    val aria2Dir: File get() = File(context.filesDir, "aria2").apply { mkdirs() }
    val sessionFile: File get() = File(aria2Dir, "aria2.session")
    val configFile: File get() = File(aria2Dir, "aria2.conf")
    val logFile: File get() = File(aria2Dir, "aria2.log")

    private fun defaultDownloadDir(): File {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val appDir = File(downloads, "AriaBoost")
        return if (appDir.exists() || appDir.mkdirs()) appDir else context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
    }

    private fun pickLoopbackPort(): Int {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { socket ->
            return socket.localPort
        }
    }

    private fun generateSecret(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun activeDnsServers(): List<String> {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return emptyList()
            val network = cm.activeNetwork ?: return emptyList()
            val props = cm.getLinkProperties(network) ?: return emptyList()
            props.dnsServers.mapNotNull { it.hostAddress }.take(4)
        }.getOrDefault(emptyList())
    }

    private fun appendLog(line: String) {
        val sanitized = redactSecrets(line, currentSecret)
        synchronized(logLock) {
            if (logRing.size >= MAX_LOG_LINES) logRing.removeFirst()
            logRing.addLast(sanitized)
            _logs.value = logRing.toList()
        }
        Log.d(TAG, sanitized)
    }

    suspend fun ensureRunning(
        maxConcurrentDownloads: Int = 3,
        defaultConnections: Int = 8,
        maxOverallDownloadLimitBytes: Long = 0L,
        maxOverallUploadLimitBytes: Long = 0L,
        seedRatio: Double = 1.0,
        seedTimeMinutes: Int = 60,
        allowLocalPeerDiscovery: Boolean = false,
        torrentConfig: TorrentEngineConfig? = null,
    ): Aria2RpcClient = startMutex.withLock {
        val existingClient = rpcClient
        if (existingClient != null && process?.isAlive == true && _state.value is EngineState.Running) {
            return existingClient
        }

        stopInternal()
        _state.value = EngineState.Starting

        val binary = File(context.applicationInfo.nativeLibraryDir, "libaria2c.so")
        if (!binary.exists()) {
            val msg = "Engine binary missing from ${binary.parent}."
            _state.value = EngineState.Error(msg)
            appendLog(msg)
            throw IllegalStateException(msg)
        }
        if (!binary.canExecute()) {
            binary.setExecutable(true, true)
        }

        val port = pickLoopbackPort()
        val secret = generateSecret()
        currentSecret = secret

        val caBundle = withContext(Dispatchers.IO) { CaCertExporter.ensureBundle(aria2Dir) }
        val config = EngineLaunchConfig(
            rpcPort = port,
            rpcSecret = secret,
            appPid = AndroidProcess.myPid(),
            sessionFile = sessionFile,
            logFile = logFile,
            defaultDownloadDir = defaultDownloadDir(),
            caBundleFile = caBundle,
            dnsServers = activeDnsServers(),
            maxConcurrentDownloads = maxConcurrentDownloads,
            defaultConnections = defaultConnections,
            maxOverallDownloadLimitBytes = maxOverallDownloadLimitBytes,
            maxOverallUploadLimitBytes = maxOverallUploadLimitBytes,
            seedRatio = seedRatio,
            seedTimeMinutes = seedTimeMinutes,
            allowLocalPeerDiscovery = allowLocalPeerDiscovery,
            torrentConfig = torrentConfig,
        )
        Aria2ConfigGenerator.writePrivateConfig(configFile, config)

        val pb = ProcessBuilder(binary.absolutePath, "--conf-path=${configFile.absolutePath}")
            .directory(aria2Dir)
            .redirectErrorStream(true)
        pb.environment()["HOME"] = aria2Dir.absolutePath

        val proc = try {
            pb.start()
        } catch (t: Throwable) {
            val msg = "Failed to launch engine: ${redactSecrets(t.message ?: t.javaClass.simpleName, secret)}"
            _state.value = EngineState.Error(msg)
            appendLog(msg)
            throw t
        }
        process = proc

        logReaderJob = scope.launch {
            runCatching {
                BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                    while (isActive) {
                        val line = reader.readLine() ?: break
                        appendLog(line)
                    }
                }
            }
            val exit = runCatching { proc.waitFor() }.getOrDefault(-1)
            Log.w(TAG, "aria2 process exited with code $exit (isCurrent=${process === proc}, state=${_state.value})")
            if (process === proc) {
                rpcClient = null
                process = null
                if (_state.value is EngineState.Running) {
                    appendLog("Engine exited with code $exit")
                    _state.value = EngineState.Stopped
                }
            }
        }

        val client = Aria2RpcClient(port = port, secret = secret, onLog = ::appendLog)
        var lastError: Throwable? = null
        var version: Aria2Version? = null
        repeat(25) {
            if (!proc.isAlive) {
                val exit = runCatching { proc.exitValue() }.getOrDefault(-1)
                val msg = "Engine exited immediately (code $exit)."
                _state.value = EngineState.Error(msg)
                appendLog(msg)
                client.close()
                throw IllegalStateException(msg)
            }
            try {
                version = client.getVersion()
                return@repeat
            } catch (t: Throwable) {
                lastError = t
                delay(160L)
            }
        }

        val resolvedVersion = version
        if (resolvedVersion == null) {
            val msg = "Engine RPC did not respond: ${redactSecrets(lastError?.message ?: "timeout", secret)}"
            _state.value = EngineState.Error(msg)
            appendLog(msg)
            client.close()
            proc.destroyForcibly()
            process = null
            throw IllegalStateException(msg, lastError)
        }

        rpcClient = client
        eventForwardJob?.cancel()
        eventForwardJob = scope.launch {
            client.events.collect { _events.emit(it) }
        }
        _state.value = EngineState.Running(version = resolvedVersion.version, port = port)
        appendLog("aria2 ${resolvedVersion.version} ready on loopback port $port")
        client
    }

    suspend fun saveSessionSafe() {
        runCatching { rpcClient?.saveSession() }
    }

    suspend fun stop() = startMutex.withLock {
        stopInternal()
    }

    private suspend fun stopInternal() {
        Log.w(TAG, "stopInternal() called (hasProc=${process != null}, alive=${process?.isAlive})")
        val client = rpcClient
        rpcClient = null
        eventForwardJob?.cancel()
        eventForwardJob = null
        if (client != null) {
            runCatching { client.saveSession() }
            runCatching { client.shutdown() }
        }
        val proc = process
        process = null
        if (proc != null && proc.isAlive) {
            val exited = withContext(Dispatchers.IO) {
                runCatching {
                    proc.waitFor(2, java.util.concurrent.TimeUnit.SECONDS)
                }.getOrDefault(false)
            }
            if (!exited) {
                proc.destroyForcibly()
            }
        }
        logReaderJob?.cancel()
        logReaderJob = null
        client?.close()
        currentSecret = null
        if (_state.value !is EngineState.Error) {
            _state.value = EngineState.Stopped
        }
    }

    fun readRecentEngineLogLines(maxLines: Int = 80): List<String> {
        val fileLines = runCatching {
            if (!logFile.exists()) emptyList() else logFile.readLines().takeLast(maxLines).map { redactSecrets(it, currentSecret) }
        }.getOrDefault(emptyList())
        val memLines = synchronized(logLock) { logRing.toList() }
        return (memLines + fileLines).takeLast(maxLines)
    }

    companion object {
        private const val TAG = "Aria2Process"
        private const val MAX_LOG_LINES = 150
    }
}
