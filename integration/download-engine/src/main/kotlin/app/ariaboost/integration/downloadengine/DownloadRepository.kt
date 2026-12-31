package app.ariaboost.integration.downloadengine

import android.content.Context
import android.os.Environment
import android.util.Log
import app.ariaboost.component.engine.Aria2Event
import app.ariaboost.component.engine.Aria2File
import app.ariaboost.component.engine.Aria2GlobalStat
import app.ariaboost.component.engine.Aria2Peer
import app.ariaboost.component.engine.Aria2ProcessManager
import app.ariaboost.component.engine.Aria2RpcClient
import app.ariaboost.component.engine.Aria2Status
import app.ariaboost.component.engine.EngineState
import app.ariaboost.component.engine.mapAria2ErrorMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import app.ariaboost.common.utils.DownloadUtils
import app.ariaboost.component.downloads.AddDownloadRequest
import app.ariaboost.component.downloads.CredentialVault
import app.ariaboost.component.downloads.DownloadCategory
import app.ariaboost.component.downloads.DownloadClassifiers
import app.ariaboost.component.downloads.DownloadDao
import app.ariaboost.component.downloads.DownloadEntity
import app.ariaboost.component.downloads.DownloadKind
import app.ariaboost.component.downloads.DownloadStatus
import app.ariaboost.component.downloads.DownloadTask
import app.ariaboost.component.downloads.TaskAuthSecrets
import app.ariaboost.component.settings.AppSettings
import app.ariaboost.component.settings.SettingsDataStore
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class DownloadRepository(
    private val context: Context,
    private val dao: DownloadDao,
    val settingsStore: SettingsDataStore,
    val engineManager: Aria2ProcessManager,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true }
    private val speedSamplesMap = ConcurrentHashMap<String, ArrayDeque<Long>>()
    private val copyingIds = ConcurrentHashMap.newKeySet<String>()

    var onDownloadCompleted: ((DownloadTask) -> Unit)? = null
    var onQueueActivityChanged: ((Boolean) -> Unit)? = null
    var safCopyHandler: (suspend (DownloadTask, File) -> Result<String>)? = null
    var mediaScanHandler: ((File) -> Unit)? = null

    private var pollJob: Job? = null
    @Volatile
    private var uiVisible: Boolean = false
    @Volatile
    private var lastQueueActive: Boolean = false

    val engineState: StateFlow<EngineState> = engineManager.state
    val engineLogs: StateFlow<List<String>> = engineManager.logs

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(scope, SharingStarted.Eagerly, AppSettings())

    val tasks: StateFlow<List<DownloadTask>> = dao.observeAll()
        .map { entities -> entities.map { it.toDomain() } }
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    private val _globalStat = MutableStateFlow(Aria2GlobalStat())
    val globalStat: StateFlow<Aria2GlobalStat> = _globalStat.asStateFlow()

    private val _speedHistory = MutableStateFlow<Map<String, List<Long>>>(emptyMap())
    val speedHistory: StateFlow<Map<String, List<Long>>> = _speedHistory.asStateFlow()

    private val _hasLoaded = MutableStateFlow(false)
    val hasLoaded: StateFlow<Boolean> = _hasLoaded.asStateFlow()

    init {
        scope.launch {
            dao.getAll()
            _hasLoaded.value = true
        }
        scope.launch {
            engineManager.events.collect { event ->
                handleEngineEvent(event)
            }
        }
    }

    fun setUiVisible(visible: Boolean) {
        uiVisible = visible
        ensurePollingLoop()
    }

    fun defaultPublicDownloadDir(): File {
        val publicDownloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val folder = File(publicDownloads, "AriaBoost")
        return if (folder.exists() || folder.mkdirs()) {
            folder
        } else {
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        }
    }

    fun stagingDirForTask(taskId: String): File {
        return File(context.getExternalFilesDir("staging") ?: File(context.filesDir, "staging"), taskId).apply {
            mkdirs()
        }
    }

    private suspend fun ensureEngine(): Aria2RpcClient {
        val s = settingsStore.settingsFlow.first()
        val client = engineManager.ensureRunning(
            maxConcurrentDownloads = s.maxConcurrentDownloads,
            defaultConnections = s.defaultConnections,
            maxOverallDownloadLimitBytes = s.globalDownloadLimitKbps * 1024L,
            maxOverallUploadLimitBytes = s.globalUploadLimitKbps * 1024L,
            seedRatio = s.seedRatio,
            seedTimeMinutes = s.seedTimeMinutes,
            allowLocalPeerDiscovery = s.allowLocalPeerDiscovery,
        )
        ensurePollingLoop()
        return client
    }

    private fun ensurePollingLoop() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            while (isActive) {
                val client = engineManager.rpcClient
                val hasActive = tasks.value.any { it.isInProgress }
                if (client != null && (hasActive || uiVisible)) {
                    runCatching { syncFromEngine(client) }
                        .onFailure { Log.e(TAG, "syncFromEngine failed", it) }
                    delay(if (uiVisible) 1_000L else 3_500L)
                } else {
                    if (lastQueueActive && !hasActive) {
                        lastQueueActive = false
                        onQueueActivityChanged?.invoke(false)
                    }
                    delay(if (uiVisible) 1_500L else 5_000L)
                }
            }
        }
    }

    private suspend fun handleEngineEvent(event: Aria2Event) {
        val client = engineManager.rpcClient ?: return
        runCatching { syncFromEngine(client) }
            .onFailure { Log.e(TAG, "syncFromEngine on event $event failed", it) }
        if (event is Aria2Event.Completed || event is Aria2Event.BtCompleted) {
            val entity = dao.getByGid(event.gid) ?: return
            handleTaskCompleted(entity)
        }
    }

    private suspend fun handleTaskCompleted(entity: DownloadEntity) {
        val task = entity.toDomain()
        if (!task.safTreeUri.isNullOrBlank() && !task.stagingDir.isNullOrBlank()) {
            if (!copyingIds.add(task.id)) return
            try {
                dao.update(entity.copy(status = DownloadStatus.COPYING.name, updatedAt = System.currentTimeMillis()))
                val stagingRoot = File(task.stagingDir)
                val targetFile = File(stagingRoot, task.fileName).takeIf { it.exists() }
                    ?: stagingRoot.walkTopDown().firstOrNull { it.isFile && !it.name.endsWith(".aria2") }
                if (targetFile != null && safCopyHandler != null) {
                    val result = safCopyHandler!!.invoke(task, targetFile)
                    val now = System.currentTimeMillis()
                    if (result.isSuccess) {
                        dao.update(
                            entity.copy(
                                status = DownloadStatus.COMPLETE.name,
                                completedBytes = entity.totalBytes.coerceAtLeast(targetFile.length()),
                                downloadSpeed = 0L,
                                uploadSpeed = 0L,
                                stagingDir = null,
                                errorCode = null,
                                errorMessage = null,
                                updatedAt = now,
                                completedAt = now,
                            ),
                        )
                        stagingRoot.deleteRecursively()
                        onDownloadCompleted?.invoke(task.copy(status = DownloadStatus.COMPLETE))
                    } else {
                        dao.update(
                            entity.copy(
                                status = DownloadStatus.ERROR.name,
                                downloadSpeed = 0L,
                                errorMessage = "Failed to copy file to selected folder: ${result.exceptionOrNull()?.message ?: "unknown error"}",
                                updatedAt = now,
                            ),
                        )
                    }
                }
            } finally {
                copyingIds.remove(task.id)
            }
        } else {
            val downloadedFile = File(task.saveDir, task.fileName)
            if (downloadedFile.exists()) {
                mediaScanHandler?.invoke(downloadedFile)
            }
            onDownloadCompleted?.invoke(task.copy(status = DownloadStatus.COMPLETE))
        }
    }

    suspend fun syncOnce() {
        val client = engineManager.rpcClient ?: return
        syncFromEngine(client)
    }

    private suspend fun syncFromEngine(client: Aria2RpcClient) {
        val active = client.tellActive()
        val waiting = client.tellWaiting(0, 200)
        val stopped = client.tellStopped(0, 200)
        val stat = client.getGlobalStat()
        _globalStat.value = stat

        val allStatuses = active + waiting + stopped
        val byGid = allStatuses.associateBy { it.gid }
        val dbEntities = dao.getAll()
        val now = System.currentTimeMillis()
        var anyActive = false

        for (entity in dbEntities) {
            if (entity.status == DownloadStatus.COPYING.name) {
                anyActive = true
                continue
            }
            val gid = entity.aria2Gid ?: continue
            var ariaStatus = byGid[gid] ?: continue

            // Magnet metadata tasks transition to a follow-up torrent GID.
            var resolvedGid = gid
            if (ariaStatus.followedBy.isNotEmpty()) {
                val followGid = ariaStatus.followedBy.first()
                resolvedGid = followGid
                byGid[followGid]?.let { ariaStatus = it }
            }

            val mappedStatus = when (ariaStatus.status) {
                "active" -> DownloadStatus.ACTIVE
                "waiting" -> DownloadStatus.QUEUED
                "paused" -> DownloadStatus.PAUSED
                "complete" -> DownloadStatus.COMPLETE
                "error" -> DownloadStatus.ERROR
                "removed" -> DownloadStatus.PAUSED
                else -> runCatching { DownloadStatus.valueOf(entity.status) }.getOrDefault(DownloadStatus.PAUSED)
            }

            if (mappedStatus == DownloadStatus.ACTIVE || mappedStatus == DownloadStatus.QUEUED) {
                anyActive = true
            }

            val resolvedName = extractDisplayName(ariaStatus, entity.fileName)
            val resolvedTotal = ariaStatus.totalBytes.takeIf { it > 0L } ?: entity.totalBytes
            val resolvedCompleted = ariaStatus.completedBytes
            val errMsg = if (mappedStatus == DownloadStatus.ERROR) {
                mapAria2ErrorMessage(ariaStatus.errorCode, ariaStatus.errorMessage)
            } else {
                null
            }

            val isTransitionToComplete = entity.status != DownloadStatus.COMPLETE.name && mappedStatus == DownloadStatus.COMPLETE
            val nextStatus = if (isTransitionToComplete && !entity.safTreeUri.isNullOrBlank()) {
                DownloadStatus.COPYING
            } else {
                mappedStatus
            }

            val updated = entity.copy(
                aria2Gid = resolvedGid,
                fileName = resolvedName,
                category = DownloadClassifiers.categorize(resolvedName, runCatching { DownloadKind.valueOf(entity.kind) }.getOrDefault(DownloadKind.URI)).name,
                status = nextStatus.name,
                totalBytes = resolvedTotal,
                completedBytes = resolvedCompleted,
                uploadedBytes = ariaStatus.uploadedBytes,
                downloadSpeed = ariaStatus.downloadSpeedBytesPerSec,
                uploadSpeed = ariaStatus.uploadSpeedBytesPerSec,
                activeConnections = ariaStatus.activeConnections,
                seeders = ariaStatus.seeders,
                errorCode = ariaStatus.errorCode?.takeIf { mappedStatus == DownloadStatus.ERROR },
                errorMessage = errMsg,
                infoHash = ariaStatus.infoHash ?: entity.infoHash,
                updatedAt = now,
                completedAt = if (mappedStatus == DownloadStatus.COMPLETE) entity.completedAt ?: now else entity.completedAt,
            )

            if (updated != entity) {
                dao.update(updated)
            }

            if (mappedStatus == DownloadStatus.ACTIVE) {
                recordSpeedSample(entity.id, ariaStatus.downloadSpeedBytesPerSec)
            }

            if (isTransitionToComplete) {
                handleTaskCompleted(updated)
            }
        }

        if (anyActive != lastQueueActive) {
            lastQueueActive = anyActive
            onQueueActivityChanged?.invoke(anyActive)
        }
    }

    private fun extractDisplayName(status: Aria2Status, fallback: String): String {
        val btName = status.bittorrent?.info?.name?.takeIf { it.isNotBlank() }
        if (btName != null) return DownloadUtils.sanitizeFilename(btName, fallback)
        val firstPath = status.files.firstOrNull()?.path?.takeIf { it.isNotBlank() }
        if (firstPath != null && !firstPath.startsWith("[METADATA]")) {
            return DownloadUtils.sanitizeFilename(firstPath.substringAfterLast('/'), fallback)
        }
        return fallback
    }

    private fun recordSpeedSample(taskId: String, speedBytesPerSec: Long) {
        val deque = speedSamplesMap.computeIfAbsent(taskId) { ArrayDeque(MAX_SPEED_SAMPLES) }
        synchronized(deque) {
            if (deque.size >= MAX_SPEED_SAMPLES) deque.removeFirst()
            deque.addLast(speedBytesPerSec)
            _speedHistory.value = _speedHistory.value + (taskId to deque.toList())
        }
    }

    suspend fun addDownload(request: AddDownloadRequest): Result<String> = runCatching {
        val id = UUID.randomUUID().toString()
        val s = settingsStore.settingsFlow.first()
        val safUri = request.safTreeUri ?: s.defaultSafTreeUri
        val useSaf = !safUri.isNullOrBlank()
        val staging = if (useSaf) stagingDirForTask(id) else null
        val targetDir = when {
            useSaf && staging != null -> staging.absolutePath
            request.saveDir.isNotBlank() -> request.saveDir.also { File(it).mkdirs() }
            else -> defaultPublicDownloadDir().absolutePath
        }

        val kind = request.kind
        val displayName = DownloadUtils.sanitizeFilename(
            request.fileName.ifBlank { DownloadUtils.extractFilenameFromUrl(request.url) },
        )
        val options = buildAria2OptionsFromRequest(request, targetDir)
        val client = ensureEngine()

        val gid = when (kind) {
            DownloadKind.TORRENT -> {
                val payload = request.payloadBase64 ?: error("Missing torrent data.")
                client.addTorrent(payload, request.mirrors, options)
            }
            DownloadKind.METALINK -> {
                val payload = request.payloadBase64 ?: error("Missing metalink data.")
                client.addMetalink(payload, options).firstOrNull() ?: error("Metalink contained no entries.")
            }
            DownloadKind.MAGNET, DownloadKind.URI -> {
                val uris = (listOf(request.url.trim()) + request.mirrors.map { it.trim() })
                    .filter { it.isNotEmpty() && DownloadUtils.isAllowedScheme(it) }
                require(uris.isNotEmpty()) { "Unsupported or empty download address." }
                client.addUri(uris, options)
            }
        }

        val authSecrets = TaskAuthSecrets(
            headers = request.headers,
            cookie = request.cookie,
            referer = request.referer,
            userAgent = request.userAgent,
            httpUser = request.httpUser,
            httpPass = request.httpPass,
        )
        val hasSecrets = authSecrets.headers.isNotEmpty() || authSecrets.cookie.isNotBlank() ||
            authSecrets.referer.isNotBlank() || authSecrets.userAgent.isNotBlank() ||
            authSecrets.httpUser.isNotBlank() || authSecrets.httpPass.isNotBlank()
        val encryptedAuth = if (hasSecrets) {
            CredentialVault.encrypt(json.encodeToString(authSecrets))
        } else {
            ""
        }

        val now = System.currentTimeMillis()
        val nextOrder = dao.maxQueueOrder() + 1
        val entity = DownloadEntity(
            id = id,
            aria2Gid = gid,
            url = request.url.trim(),
            mirrorsJson = json.encodeToString(request.mirrors),
            fileName = displayName,
            saveDir = if (useSaf) defaultPublicDownloadDir().absolutePath else targetDir,
            safTreeUri = safUri,
            stagingDir = staging?.absolutePath,
            category = DownloadClassifiers.categorize(displayName, kind).name,
            kind = kind.name,
            status = if (request.startPaused) DownloadStatus.PAUSED.name else DownloadStatus.QUEUED.name,
            totalBytes = 0L,
            completedBytes = 0L,
            uploadedBytes = 0L,
            downloadSpeed = 0L,
            uploadSpeed = 0L,
            connections = request.connections.coerceIn(1, 16),
            activeConnections = 0,
            seeders = 0,
            maxSpeedBytesPerSec = request.maxSpeedBytesPerSec.coerceAtLeast(0L),
            queueOrder = nextOrder,
            errorCode = null,
            errorMessage = null,
            encryptedAuthJson = encryptedAuth,
            infoHash = null,
            seedRatio = s.seedRatio,
            seedTimeMinutes = s.seedTimeMinutes,
            createdAt = now,
            updatedAt = now,
            completedAt = null,
        )
        dao.upsert(entity)
        lastQueueActive = true
        onQueueActivityChanged?.invoke(true)
        engineManager.saveSessionSafe()
        runCatching { syncFromEngine(client) }
        id
    }

    suspend fun pauseTask(id: String) {
        val entity = dao.getById(id) ?: return
        val gid = entity.aria2Gid
        if (gid != null) {
            runCatching { engineManager.rpcClient?.pause(gid) }
        }
        dao.update(entity.copy(status = DownloadStatus.PAUSED.name, downloadSpeed = 0L, updatedAt = System.currentTimeMillis()))
        engineManager.saveSessionSafe()
    }

    suspend fun resumeTask(id: String): Result<Unit> = runCatching {
        val entity = dao.getById(id) ?: return@runCatching
        val client = ensureEngine()
        val gid = entity.aria2Gid
        val resumed = if (gid != null) {
            runCatching { client.unpause(gid) }.isSuccess
        } else {
            false
        }
        if (resumed) {
            dao.update(entity.copy(status = DownloadStatus.QUEUED.name, errorCode = null, errorMessage = null, updatedAt = System.currentTimeMillis()))
            lastQueueActive = true
            onQueueActivityChanged?.invoke(true)
            runCatching { syncFromEngine(client) }
                .onFailure { Log.e(TAG, "syncFromEngine after resume failed", it) }
        } else {
            requeueTask(entity)
        }
    }

    suspend fun retryTask(id: String, newUrl: String? = null): Result<Unit> = runCatching {
        val entity = dao.getById(id) ?: return@runCatching
        requeueTask(if (newUrl != null) entity.copy(url = newUrl.trim()) else entity)
    }

    private suspend fun requeueTask(entity: DownloadEntity) {
        val kind = runCatching { DownloadKind.valueOf(entity.kind) }.getOrDefault(DownloadKind.URI)
        if (kind == DownloadKind.TORRENT || kind == DownloadKind.METALINK) {
            val client = ensureEngine()
            entity.aria2Gid?.let { runCatching { client.unpause(it) } }
            return
        }
        val secrets = if (entity.encryptedAuthJson.isNotEmpty()) {
            runCatching { json.decodeFromString<TaskAuthSecrets>(CredentialVault.decrypt(entity.encryptedAuthJson)) }.getOrNull()
        } else {
            null
        }
        val mirrors = runCatching { json.decodeFromString<List<String>>(entity.mirrorsJson) }.getOrDefault(emptyList())
        val req = AddDownloadRequest(
            url = entity.url,
            mirrors = mirrors,
            fileName = entity.fileName,
            saveDir = entity.stagingDir ?: entity.saveDir,
            safTreeUri = entity.safTreeUri,
            connections = entity.connections,
            maxSpeedBytesPerSec = entity.maxSpeedBytesPerSec,
            headers = secrets?.headers.orEmpty(),
            cookie = secrets?.cookie.orEmpty(),
            referer = secrets?.referer.orEmpty(),
            userAgent = secrets?.userAgent.orEmpty(),
            httpUser = secrets?.httpUser.orEmpty(),
            httpPass = secrets?.httpPass.orEmpty(),
            kind = kind,
        )
        val client = ensureEngine()
        entity.aria2Gid?.let { oldGid ->
            runCatching { client.forceRemove(oldGid) }
            runCatching { client.removeDownloadResult(oldGid) }
        }
        val uris = (listOf(req.url) + mirrors).filter { it.isNotBlank() && DownloadUtils.isAllowedScheme(it) }
        if (uris.isEmpty()) return
        val newGid = client.addUri(uris, buildAria2OptionsFromRequest(req, entity.stagingDir ?: entity.saveDir))
        dao.update(
            entity.copy(
                aria2Gid = newGid,
                url = req.url,
                status = DownloadStatus.QUEUED.name,
                errorCode = null,
                errorMessage = null,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        lastQueueActive = true
        onQueueActivityChanged?.invoke(true)
        engineManager.saveSessionSafe()
    }

    suspend fun pauseAllActive() {
        runCatching { engineManager.rpcClient?.pauseAll() }
        val now = System.currentTimeMillis()
        dao.getAll().filter { it.status == DownloadStatus.ACTIVE.name || it.status == DownloadStatus.QUEUED.name }
            .forEach { dao.update(it.copy(status = DownloadStatus.PAUSED.name, downloadSpeed = 0L, updatedAt = now)) }
        engineManager.saveSessionSafe()
    }

    suspend fun resumeAllPaused() {
        val paused = dao.getAll().filter { it.status == DownloadStatus.PAUSED.name }
        if (paused.isEmpty()) return
        paused.forEach { resumeTask(it.id) }
    }

    suspend fun removeTask(id: String, deleteFiles: Boolean) {
        val entity = dao.getById(id) ?: return
        entity.aria2Gid?.let { gid ->
            runCatching { engineManager.rpcClient?.forceRemove(gid) }
            runCatching { engineManager.rpcClient?.removeDownloadResult(gid) }
        }
        if (deleteFiles) {
            runCatching {
                File(entity.saveDir, entity.fileName).delete()
                File(entity.saveDir, "${entity.fileName}.aria2").delete()
                entity.stagingDir?.let { File(it).deleteRecursively() }
            }
        }
        speedSamplesMap.remove(id)
        _speedHistory.value = _speedHistory.value - id
        dao.deleteById(id)
        engineManager.saveSessionSafe()
    }

    suspend fun restoreTask(task: DownloadTask) {
        dao.upsert(task.toEntity())
    }

    suspend fun reorderQueue(id: String, delta: Int) {
        val entity = dao.getById(id) ?: return
        val gid = entity.aria2Gid ?: return
        runCatching {
            val client = ensureEngine()
            val pos = client.changePosition(gid, delta, "POS_CUR")
            dao.update(entity.copy(queueOrder = pos, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun updateTaskSpeedLimit(id: String, limitKbps: Int) {
        val entity = dao.getById(id) ?: return
        val bytes = limitKbps.coerceAtLeast(0) * 1024L
        entity.aria2Gid?.let { gid ->
            runCatching {
                engineManager.rpcClient?.changeOption(gid, mapOf("max-download-limit" to bytes.toString()))
            }
        }
        dao.update(entity.copy(maxSpeedBytesPerSec = bytes, updatedAt = System.currentTimeMillis()))
    }

    suspend fun updateTorrentFileSelection(id: String, selectedIndices: Set<Int>) {
        val entity = dao.getById(id) ?: return
        val gid = entity.aria2Gid ?: return
        if (selectedIndices.isEmpty()) return
        val value = selectedIndices.sorted().joinToString(",")
        runCatching {
            engineManager.rpcClient?.changeOption(gid, mapOf("select-file" to value))
        }
    }

    suspend fun applyGlobalOptions(settings: AppSettings) {
        runCatching {
            engineManager.rpcClient?.changeGlobalOption(
                mapOf(
                    "max-concurrent-downloads" to settings.maxConcurrentDownloads.coerceIn(1, 16).toString(),
                    "max-overall-download-limit" to (settings.globalDownloadLimitKbps * 1024L).toString(),
                    "max-overall-upload-limit" to (settings.globalUploadLimitKbps * 1024L).toString(),
                    "bt-enable-lpd" to settings.allowLocalPeerDiscovery.toString(),
                ),
            )
        }
    }

    suspend fun getFiles(id: String): List<Aria2File> {
        val gid = dao.getById(id)?.aria2Gid ?: return emptyList()
        return runCatching { engineManager.rpcClient?.getFiles(gid).orEmpty() }.getOrDefault(emptyList())
    }

    suspend fun getPeers(id: String): List<Aria2Peer> {
        val gid = dao.getById(id)?.aria2Gid ?: return emptyList()
        return runCatching { engineManager.rpcClient?.getPeers(gid).orEmpty() }.getOrDefault(emptyList())
    }

    suspend fun handleNetworkChanged() {
        val client = engineManager.rpcClient ?: return
        val s = settingsStore.settingsFlow.first()
        if (s.wifiOnly || s.pauseOnMetered) {
            runCatching { syncFromEngine(client) }
            return
        }
        val active = runCatching { client.tellActive(listOf("gid")) }.getOrDefault(emptyList())
        if (active.isEmpty()) return
        active.forEach { runCatching { client.pause(it.gid) } }
        delay(500L)
        active.forEach { runCatching { client.unpause(it.gid) } }
    }

    private fun DownloadEntity.toDomain(): DownloadTask = DownloadTask(
        id = id,
        aria2Gid = aria2Gid,
        url = url,
        mirrors = runCatching { json.decodeFromString<List<String>>(mirrorsJson) }.getOrDefault(emptyList()),
        fileName = fileName,
        saveDir = saveDir,
        safTreeUri = safTreeUri,
        stagingDir = stagingDir,
        category = runCatching { DownloadCategory.valueOf(category) }.getOrDefault(DownloadCategory.OTHER),
        kind = runCatching { DownloadKind.valueOf(kind) }.getOrDefault(DownloadKind.URI),
        status = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.PAUSED),
        totalBytes = totalBytes,
        completedBytes = completedBytes,
        uploadedBytes = uploadedBytes,
        downloadSpeed = downloadSpeed,
        uploadSpeed = uploadSpeed,
        connections = connections,
        activeConnections = activeConnections,
        seeders = seeders,
        maxSpeedBytesPerSec = maxSpeedBytesPerSec,
        queueOrder = queueOrder,
        errorCode = errorCode,
        errorMessage = errorMessage,
        infoHash = infoHash,
        seedRatio = seedRatio,
        seedTimeMinutes = seedTimeMinutes,
        createdAt = createdAt,
        updatedAt = updatedAt,
        completedAt = completedAt,
    )

    private fun DownloadTask.toEntity(): DownloadEntity = DownloadEntity(
        id = id,
        aria2Gid = aria2Gid,
        url = url,
        mirrorsJson = json.encodeToString(mirrors),
        fileName = fileName,
        saveDir = saveDir,
        safTreeUri = safTreeUri,
        stagingDir = stagingDir,
        category = category.name,
        kind = kind.name,
        status = status.name,
        totalBytes = totalBytes,
        completedBytes = completedBytes,
        uploadedBytes = uploadedBytes,
        downloadSpeed = downloadSpeed,
        uploadSpeed = uploadSpeed,
        connections = connections,
        activeConnections = activeConnections,
        seeders = seeders,
        maxSpeedBytesPerSec = maxSpeedBytesPerSec,
        queueOrder = queueOrder,
        errorCode = errorCode,
        errorMessage = errorMessage,
        encryptedAuthJson = "",
        infoHash = infoHash,
        seedRatio = seedRatio,
        seedTimeMinutes = seedTimeMinutes,
        createdAt = createdAt,
        updatedAt = updatedAt,
        completedAt = completedAt,
    )

    companion object {
        private const val TAG = "DownloadRepo"
        private const val MAX_SPEED_SAMPLES = 40
    }
}
