package com.ariaboost.app.integration.downloadengine

import android.content.Context
import android.os.Environment
import android.util.Log
import com.ariaboost.app.component.engine.Aria2Event
import com.ariaboost.app.component.engine.Aria2File
import com.ariaboost.app.component.engine.Aria2GlobalStat
import com.ariaboost.app.component.engine.Aria2Peer
import com.ariaboost.app.component.engine.Aria2ProcessManager
import com.ariaboost.app.component.engine.Aria2RpcClient
import com.ariaboost.app.component.engine.Aria2Status
import com.ariaboost.app.component.engine.Aria2TorrentAdapter
import com.ariaboost.app.component.engine.EngineState
import com.ariaboost.app.component.engine.TorrentEngineAdapter
import com.ariaboost.app.component.engine.TorrentEngineConfig
import com.ariaboost.app.component.engine.TorrentMetadataHelper
import com.ariaboost.app.component.engine.TorrentStatusSnapshot
import com.ariaboost.app.component.engine.TrackerManager
import com.ariaboost.app.component.engine.mapAria2ErrorMessage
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
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.AddDownloadRequest
import com.ariaboost.app.component.downloads.CredentialVault
import com.ariaboost.app.component.downloads.DomainPartLimitDao
import com.ariaboost.app.component.downloads.DomainPartLimitEntity
import com.ariaboost.app.component.downloads.DownloadCategory
import com.ariaboost.app.component.downloads.DownloadClassifiers
import com.ariaboost.app.component.downloads.DownloadDao
import com.ariaboost.app.component.downloads.DownloadEntity
import com.ariaboost.app.component.downloads.DownloadKind
import com.ariaboost.app.component.downloads.DownloadStatus
import com.ariaboost.app.component.downloads.DownloadTask
import com.ariaboost.app.component.downloads.EngineType
import com.ariaboost.app.component.downloads.SavedHttpCredentialDao
import com.ariaboost.app.component.downloads.SavedHttpCredentialEntity
import com.ariaboost.app.component.downloads.TaskAuthSecrets
import com.ariaboost.app.component.downloads.WebsiteDownloadLimitDao
import com.ariaboost.app.component.downloads.WebsiteDownloadLimitEntity
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.SettingsDataStore
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class DownloadRepository(
    private val context: Context,
    private val dao: DownloadDao,
    val settingsStore: SettingsDataStore,
    val engineManager: Aria2ProcessManager,
    private val domainPartLimitDao: DomainPartLimitDao? = null,
    private val websiteDownloadLimitDao: WebsiteDownloadLimitDao? = null,
    private val savedHttpCredentialDao: SavedHttpCredentialDao? = null,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val taskJobScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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
    val torrentAdapter: TorrentEngineAdapter = Aria2TorrentAdapter { engineManager.rpcClient }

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
            val existing = dao.getAll()
            _hasLoaded.value = true
            val interrupted = existing.filter {
                it.status == DownloadStatus.ACTIVE.name || it.status == DownloadStatus.QUEUED.name
            }
            if (interrupted.isNotEmpty()) {
                taskJobScope.launch {
                    interrupted.forEach { entity ->
                        runCatching { resumeTask(entity.id) }
                    }
                }
            }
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

    fun privateDownloadDir(): File = File(context.filesDir, "private_downloads").apply { mkdirs() }

    fun stagingDirForTask(taskId: String): File {
        return File(context.getExternalFilesDir("staging") ?: File(context.filesDir, "staging"), taskId).apply {
            mkdirs()
        }
    }

    private fun AppSettings.toTorrentEngineConfig(): TorrentEngineConfig = TorrentEngineConfig(
        disabled = torrentDisabled,
        clientName = torrentClientName,
        randomPort = torrentRandomPort,
        listenPort = torrentListenPort,
        dhtEnabled = torrentDhtEnabled,
        lsdEnabled = torrentLsdEnabled,
        pexEnabled = torrentPexEnabled,
        utpEnabled = torrentUtpEnabled,
        upnpEnabled = torrentUpnpEnabled,
        natPmpEnabled = torrentNatPmpEnabled,
        contactAllTrackers = torrentContactAllTrackers,
        defaultTrackers = TrackerManager.parseTrackerList(torrentDefaultTrackers),
        validateHttpsTrackers = torrentValidateHttpsTrackers,
        encryptIncomingCode = torrentEncryptIncoming.code,
        encryptOutgoingCode = torrentEncryptOutgoing.code,
        encryptLevelCode = torrentEncryptLevel.code,
        maxConnections = torrentMaxConnections,
        maxPeers = torrentMaxPeers,
        seedFinished = torrentSeedFinished,
        seedRatio = seedRatio,
        seedTimeMinutes = seedTimeMinutes,
        diskCacheBytes = if (torrentMergeDiskWriteBufferBytes > 0) torrentMergeDiskWriteBufferBytes else 16 * 1024 * 1024,
    )

    private suspend fun ensureEngine(): Aria2RpcClient {
        val s = settingsStore.settingsFlow.first()
        val client = engineManager.ensureRunning(
            maxConcurrentDownloads = s.maxConcurrentDownloads,
            defaultConnections = s.defaultConnections,
            maxOverallDownloadLimitBytes = s.globalDownloadLimitKbps * 1024L,
            maxOverallUploadLimitBytes = s.globalUploadLimitKbps * 1024L,
            seedRatio = s.seedRatio,
            seedTimeMinutes = s.seedTimeMinutes,
            allowLocalPeerDiscovery = s.torrentLsdEnabled || s.allowLocalPeerDiscovery,
            torrentConfig = s.toTorrentEngineConfig(),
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
        val kind = request.kind
        val displayName = DownloadUtils.sanitizeFilename(
            request.fileName.ifBlank { DownloadUtils.extractFilenameFromUrl(request.url) },
        )
        val category = DownloadClassifiers.categorize(displayName, kind)
        val safUri = if (request.hiddenFile) null else (request.safTreeUri ?: s.defaultSafTreeUri)
        val useSaf = !safUri.isNullOrBlank()
        val staging = if (useSaf) stagingDirForTask(id) else null
        val targetDir = when {
            request.hiddenFile -> privateDownloadDir().absolutePath
            useSaf && staging != null -> staging.absolutePath
            request.saveDir.isNotBlank() -> {
                DownloadClassifiers.resolveTargetDir(
                    baseDir = File(request.saveDir),
                    privateDir = privateDownloadDir(),
                    category = category,
                    catalogingEnabled = s.fileCatalogingEnabled,
                    hiddenFile = false,
                ).apply { mkdirs() }.absolutePath
            }
            else -> {
                DownloadClassifiers.resolveTargetDir(
                    baseDir = defaultPublicDownloadDir(),
                    privateDir = privateDownloadDir(),
                    category = category,
                    catalogingEnabled = s.fileCatalogingEnabled,
                    hiddenFile = false,
                ).apply { mkdirs() }.absolutePath
            }
        }

        val host = DomainLimiter.extractHost(request.url)
        val domainPartLimits = domainPartLimitDao?.getAll().orEmpty()
        val effectiveConnections = DomainLimiter.resolveMaxParts(
            host = host,
            requestedParts = request.connections.coerceIn(1, 32),
            limits = domainPartLimits,
        )
        val websiteLimits = websiteDownloadLimitDao?.getAll().orEmpty()
        val shouldDeferForDomain = !request.startPaused && !DomainLimiter.canStartForHost(
            host = host,
            existingTasks = tasks.value,
            limits = websiteLimits,
        )

        val matchedCred = if (request.httpUser.isBlank() && request.httpPass.isBlank() && savedHttpCredentialDao != null) {
            DomainLimiter.findMatchingCredential(host, savedHttpCredentialDao.getAll())
        } else {
            null
        }
        val isTorrentKind = kind == DownloadKind.TORRENT || kind == DownloadKind.MAGNET
        if (isTorrentKind && s.torrentDisabled) {
            throw IllegalStateException("BitTorrent support is disabled in Torrent Settings.")
        }
        val parsedMagnet = if (kind == DownloadKind.MAGNET) {
            TorrentMetadataHelper.parseMagnet(request.url)
        } else null
        val defaultTrackers = if (isTorrentKind) {
            TrackerManager.parseTrackerList(s.torrentDefaultTrackers)
        } else emptyList()
        if (parsedMagnet != null) {
            val duplicate = tasks.value.firstOrNull { existing ->
                TorrentMetadataHelper.isSameInfoHash(existing.infoHash, parsedMagnet.infoHash)
            }
            if (duplicate != null) {
                if (s.torrentAddTrackersToDuplicate && parsedMagnet.trackers.isNotEmpty()) {
                    val gid = duplicate.aria2Gid
                    if (!gid.isNullOrBlank()) {
                        val existingTrackers = torrentAdapter.getTrackers(gid)
                        val merged = TrackerManager.mergeTrackers(existingTrackers, parsedMagnet.trackers)
                        torrentAdapter.updateTrackers(gid, merged)
                    }
                    return Result.success(duplicate.id)
                }
                throw IllegalStateException("Torrent is already in your queue (${duplicate.fileName}).")
            }
        }
        if (kind == DownloadKind.TORRENT && s.torrentAutoSaveTorrentFile && !request.payloadBase64.isNullOrBlank()) {
            runCatching {
                val saveDirPath = s.torrentAutoSaveTorrentDir?.takeIf { it.isNotBlank() }
                    ?: File(defaultPublicDownloadDir(), "Torrents").absolutePath
                val saveFolder = File(saveDirPath).apply { mkdirs() }
                if (saveFolder.isDirectory && saveFolder.canWrite()) {
                    val safeName = displayName.replace(Regex("[^A-Za-z0-9._-]"), "_").removeSuffix(".torrent")
                    val target = File(saveFolder, "$safeName.torrent")
                    val bytes = android.util.Base64.decode(request.payloadBase64, android.util.Base64.DEFAULT)
                    target.writeBytes(bytes)
                }
            }
        }

        val magnetWithDefaults = if (kind == DownloadKind.MAGNET && defaultTrackers.isNotEmpty()) {
            TorrentMetadataHelper.appendTrackersToMagnet(request.url.trim(), defaultTrackers)
        } else {
            request.url.trim()
        }

        val effectiveRequest = request.copy(
            url = if (kind == DownloadKind.MAGNET) magnetWithDefaults else request.url,
            connections = effectiveConnections,
            httpUser = request.httpUser.ifBlank { matchedCred?.username.orEmpty() },
            httpPass = request.httpPass.ifBlank { matchedCred?.decryptedPassword().orEmpty() },
            userAgent = request.userAgent.ifBlank { s.resolveUserAgent() },
            startPaused = request.startPaused || shouldDeferForDomain,
        )
        val options = buildAria2OptionsFromRequest(effectiveRequest, targetDir).toMutableMap()
        if (isTorrentKind && defaultTrackers.isNotEmpty()) {
            options["bt-tracker"] = defaultTrackers.joinToString(",")
        }
        val client = ensureEngine()

        val gid = when (kind) {
            DownloadKind.TORRENT -> {
                val payload = effectiveRequest.payloadBase64 ?: error("Missing torrent data.")
                client.addTorrent(payload, effectiveRequest.mirrors, options)
            }
            DownloadKind.METALINK -> {
                val payload = effectiveRequest.payloadBase64 ?: error("Missing metalink data.")
                client.addMetalink(payload, options).firstOrNull() ?: error("Metalink contained no entries.")
            }
            DownloadKind.MAGNET, DownloadKind.URI -> {
                val uris = (listOf(effectiveRequest.url.trim()) + effectiveRequest.mirrors.map { it.trim() })
                    .filter { it.isNotEmpty() && DownloadUtils.isAllowedScheme(it) }
                require(uris.isNotEmpty()) { "Unsupported or empty download address." }
                client.addUri(uris, options)
            }
        }

        val authSecrets = TaskAuthSecrets(
            headers = effectiveRequest.headers,
            cookie = effectiveRequest.cookie,
            referer = effectiveRequest.referer,
            userAgent = effectiveRequest.userAgent,
            httpUser = effectiveRequest.httpUser,
            httpPass = effectiveRequest.httpPass,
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
            url = effectiveRequest.url.trim(),
            mirrorsJson = json.encodeToString(effectiveRequest.mirrors),
            fileName = displayName,
            saveDir = if (useSaf) defaultPublicDownloadDir().absolutePath else targetDir,
            safTreeUri = safUri,
            stagingDir = staging?.absolutePath,
            category = category.name,
            kind = kind.name,
            status = when {
                request.startPaused -> DownloadStatus.PAUSED.name
                else -> DownloadStatus.QUEUED.name
            },
            totalBytes = 0L,
            completedBytes = 0L,
            uploadedBytes = 0L,
            downloadSpeed = 0L,
            uploadSpeed = 0L,
            connections = effectiveConnections.coerceIn(1, 32),
            activeConnections = 0,
            seeders = 0,
            maxSpeedBytesPerSec = effectiveRequest.maxSpeedBytesPerSec.coerceAtLeast(0L),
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
            referer = effectiveRequest.referer,
            userAgentPreset = effectiveRequest.userAgentPreset,
            retryEnabled = effectiveRequest.retryEnabled,
            retryCount = effectiveRequest.retryCount,
            useProxy = effectiveRequest.useProxy,
            wifiOnly = effectiveRequest.wifiOnly,
            hiddenFile = effectiveRequest.hiddenFile,
            disableFileMove = effectiveRequest.disableFileMove,
            useSystemDownloader = effectiveRequest.useSystemDownloader,
            advanceMethod = effectiveRequest.advanceMethod,
            isScheduled = effectiveRequest.isScheduled || s.schedulerAutoAddNewLinks,
            scheduleId = effectiveRequest.scheduleId ?: if (s.schedulerAutoAddNewLinks) "default" else null,
            sequential = effectiveRequest.sequential,
            firstLastPieces = effectiveRequest.firstLastPieces,
            uploadLimitBytesPerSec = effectiveRequest.uploadLimitBytesPerSec,
            usePageTitle = effectiveRequest.usePageTitle,
            engineType = effectiveRequest.engineType.name,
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
        val useSaf = !entity.hiddenFile && !entity.safTreeUri.isNullOrBlank()
        val staging = if (useSaf) {
            entity.stagingDir?.let { File(it).apply { mkdirs() } } ?: stagingDirForTask(entity.id)
        } else {
            null
        }
        val targetDir = when {
            entity.hiddenFile -> privateDownloadDir().absolutePath
            useSaf && staging != null -> staging.absolutePath
            else -> entity.saveDir
        }
        val isFreshRestart = entity.status == DownloadStatus.COMPLETE.name || (useSaf && entity.stagingDir == null)
        val req = AddDownloadRequest(
            url = entity.url,
            mirrors = mirrors,
            fileName = entity.fileName,
            saveDir = targetDir,
            safTreeUri = entity.safTreeUri,
            connections = entity.connections,
            maxSpeedBytesPerSec = entity.maxSpeedBytesPerSec,
            uploadLimitBytesPerSec = entity.uploadLimitBytesPerSec,
            headers = secrets?.headers.orEmpty(),
            cookie = secrets?.cookie.orEmpty(),
            referer = secrets?.referer.orEmpty(),
            userAgent = secrets?.userAgent.orEmpty(),
            httpUser = secrets?.httpUser.orEmpty(),
            httpPass = secrets?.httpPass.orEmpty(),
            retryEnabled = entity.retryEnabled,
            retryCount = entity.retryCount,
            hiddenFile = entity.hiddenFile,
            kind = kind,
        )
        val client = ensureEngine()
        entity.aria2Gid?.let { oldGid ->
            runCatching { client.forceRemove(oldGid) }
            runCatching { client.removeDownloadResult(oldGid) }
        }
        val uris = (listOf(req.url) + mirrors).filter { it.isNotBlank() && DownloadUtils.isAllowedScheme(it) }
        if (uris.isEmpty()) return
        val newGid = client.addUri(uris, buildAria2OptionsFromRequest(req, targetDir))
        dao.update(
            entity.copy(
                aria2Gid = newGid,
                url = req.url,
                stagingDir = staging?.absolutePath,
                status = DownloadStatus.QUEUED.name,
                completedBytes = if (isFreshRestart) 0L else entity.completedBytes,
                downloadSpeed = 0L,
                uploadSpeed = 0L,
                errorCode = null,
                errorMessage = null,
                completedAt = if (isFreshRestart) null else entity.completedAt,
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
        val ids = dao.getAll()
            .filter { it.status == DownloadStatus.ACTIVE.name || it.status == DownloadStatus.QUEUED.name }
            .map { it.id }
        ids.chunked(500).forEach { chunk ->
            dao.updateStatusBatch(chunk, DownloadStatus.PAUSED.name, now)
        }
        engineManager.saveSessionSafe()
    }

    suspend fun resumeAllPaused() {
        val paused = dao.getAll().filter { it.status == DownloadStatus.PAUSED.name }
        if (paused.isEmpty()) return
        val now = System.currentTimeMillis()
        paused.map { it.id }.chunked(500).forEach { chunk ->
            dao.updateStatusBatch(chunk, DownloadStatus.QUEUED.name, now)
        }
        runCatching { engineManager.rpcClient?.unpauseAll() }
        paused.filter { it.aria2Gid == null }.forEach { runCatching { requeueTask(it) } }
        lastQueueActive = true
        onQueueActivityChanged?.invoke(true)
        engineManager.saveSessionSafe()
    }

    suspend fun removeAllTasks(deleteFiles: Boolean) {
        val all = dao.getAll()
        if (deleteFiles) {
            all.forEach { entity ->
                runCatching {
                    File(entity.saveDir, entity.fileName).delete()
                    File(entity.saveDir, "${entity.fileName}.aria2").delete()
                    entity.stagingDir?.let { File(it).deleteRecursively() }
                }
            }
        }
        all.mapNotNull { it.aria2Gid }.forEach { gid ->
            runCatching { engineManager.rpcClient?.forceRemove(gid) }
            runCatching { engineManager.rpcClient?.removeDownloadResult(gid) }
        }
        speedSamplesMap.clear()
        _speedHistory.value = emptyMap()
        dao.deleteAll()
        engineManager.saveSessionSafe()
    }

    suspend fun removeAllFinished(deleteFiles: Boolean) {
        val done = dao.getAll().filter { it.status == DownloadStatus.COMPLETE.name }
        if (deleteFiles) {
            done.forEach { entity ->
                runCatching { File(entity.saveDir, entity.fileName).delete() }
            }
        }
        done.mapNotNull { it.aria2Gid }.forEach { gid ->
            runCatching { engineManager.rpcClient?.removeDownloadResult(gid) }
        }
        dao.deleteAllComplete()
    }

    suspend fun moveTaskCustomOrder(id: String, direction: Int, currentOrderedIds: List<String>) {
        val mutable = currentOrderedIds.toMutableList()
        val idx = mutable.indexOf(id)
        if (idx < 0) return
        val target = (idx + direction).coerceIn(0, mutable.lastIndex)
        if (target == idx) return
        val item = mutable.removeAt(idx)
        mutable.add(target, item)
        mutable.forEachIndexed { index, taskId ->
            dao.updateCustomOrder(taskId, index)
        }
    }

    suspend fun updateTaskReferer(id: String, referer: String) {
        val entity = dao.getById(id) ?: return
        dao.update(entity.copy(referer = referer.trim(), updatedAt = System.currentTimeMillis()))
    }

    suspend fun forceStartTask(id: String): Result<Unit> = runCatching {
        val entity = dao.getById(id) ?: return@runCatching
        val client = ensureEngine()
        val gid = entity.aria2Gid
        if (gid != null) {
            runCatching { client.changePosition(gid, 0, "POS_SET") }
            runCatching { client.unpause(gid) }
        } else {
            requeueTask(entity)
        }
        dao.update(
            entity.copy(
                status = DownloadStatus.QUEUED.name,
                errorCode = null,
                errorMessage = null,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        lastQueueActive = true
        onQueueActivityChanged?.invoke(true)
    }

    suspend fun updateTaskOptions(id: String, request: AddDownloadRequest): Result<Unit> = runCatching {
        val entity = dao.getById(id) ?: return@runCatching
        val cleanName = DownloadUtils.sanitizeFilename(request.fileName.ifBlank { entity.fileName }, entity.fileName)
        val updated = entity.copy(
            url = request.url.trim().ifBlank { entity.url },
            fileName = cleanName,
            connections = request.connections.coerceIn(1, 32),
            maxSpeedBytesPerSec = request.maxSpeedBytesPerSec.coerceAtLeast(0L),
            uploadLimitBytesPerSec = request.uploadLimitBytesPerSec.coerceAtLeast(0L),
            referer = request.referer.trim(),
            userAgentPreset = request.userAgentPreset,
            retryEnabled = request.retryEnabled,
            retryCount = request.retryCount,
            useProxy = request.useProxy,
            wifiOnly = request.wifiOnly,
            hiddenFile = request.hiddenFile,
            disableFileMove = request.disableFileMove,
            useSystemDownloader = request.useSystemDownloader,
            advanceMethod = request.advanceMethod,
            sequential = request.sequential,
            firstLastPieces = request.firstLastPieces,
            usePageTitle = request.usePageTitle,
            updatedAt = System.currentTimeMillis(),
        )
        dao.update(updated)
        entity.aria2Gid?.let { gid ->
            runCatching {
                engineManager.rpcClient?.changeOption(
                    gid,
                    mapOf(
                        "max-download-limit" to updated.maxSpeedBytesPerSec.toString(),
                        "max-upload-limit" to updated.uploadLimitBytesPerSec.toString(),
                    ),
                )
            }
        }
    }

    suspend fun renameTaskFile(id: String, newName: String): Result<Unit> = runCatching {
        val entity = dao.getById(id) ?: return@runCatching
        val clean = DownloadUtils.sanitizeFilename(newName, entity.fileName)
        val oldFile = File(entity.saveDir, entity.fileName)
        val newFile = File(entity.saveDir, clean)
        if (oldFile.exists() && oldFile != newFile) {
            check(oldFile.renameTo(newFile)) { "Could not rename file on disk." }
        }
        dao.update(entity.copy(fileName = clean, updatedAt = System.currentTimeMillis()))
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
        torrentAdapter.updateFileSelection(gid, selectedIndices)
    }

    suspend fun getTorrentStatus(id: String): TorrentStatusSnapshot? {
        val gid = dao.getById(id)?.aria2Gid ?: return null
        return torrentAdapter.getStatus(gid)
    }

    suspend fun getTorrentTrackers(id: String): List<String> {
        val gid = dao.getById(id)?.aria2Gid ?: return emptyList()
        return torrentAdapter.getTrackers(gid)
    }

    suspend fun updateTorrentTrackers(id: String, trackers: List<String>): Result<Unit> {
        val gid = dao.getById(id)?.aria2Gid
            ?: return Result.failure(IllegalStateException("Torrent is not active in engine."))
        return torrentAdapter.updateTrackers(gid, trackers)
    }

    suspend fun forceReannounceTorrent(id: String): Result<Unit> {
        val gid = dao.getById(id)?.aria2Gid
            ?: return Result.failure(IllegalStateException("Torrent is not active in engine."))
        return torrentAdapter.forceReannounce(gid)
    }

    suspend fun forceRecheckTorrent(id: String): Result<Unit> {
        val gid = dao.getById(id)?.aria2Gid
            ?: return Result.failure(IllegalStateException("Torrent is not active in engine."))
        return torrentAdapter.forceRecheck(gid)
    }

    suspend fun applyGlobalOptions(settings: AppSettings) {
        runCatching {
            engineManager.rpcClient?.changeGlobalOption(
                mapOf(
                    "max-concurrent-downloads" to settings.maxConcurrentDownloads.coerceIn(1, 16).toString(),
                    "max-overall-download-limit" to (settings.globalDownloadLimitKbps * 1024L).toString(),
                    "max-overall-upload-limit" to (settings.globalUploadLimitKbps * 1024L).toString(),
                    "bt-enable-lpd" to (settings.torrentLsdEnabled || settings.allowLocalPeerDiscovery).toString(),
                ),
            )
        }
    }

    suspend fun getFiles(id: String): List<Aria2File> {
        val gid = dao.getById(id)?.aria2Gid ?: return emptyList()
        return torrentAdapter.getFiles(gid)
    }

    suspend fun getPeers(id: String): List<Aria2Peer> {
        val gid = dao.getById(id)?.aria2Gid ?: return emptyList()
        return torrentAdapter.getPeers(gid)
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

    suspend fun onSystemDownloadUpdated(
        systemDownloadId: Long,
        succeeded: Boolean,
        totalBytes: Long,
        downloadedBytes: Long,
        errorMessage: String?,
    ) {
        val entity = dao.getBySystemDownloadId(systemDownloadId) ?: return
        val now = System.currentTimeMillis()
        val updated = if (succeeded) {
            entity.copy(
                status = DownloadStatus.COMPLETE.name,
                totalBytes = totalBytes.coerceAtLeast(entity.totalBytes),
                completedBytes = downloadedBytes.coerceAtLeast(totalBytes),
                downloadSpeed = 0L,
                errorCode = null,
                errorMessage = null,
                updatedAt = now,
                completedAt = now,
            )
        } else {
            entity.copy(
                status = DownloadStatus.ERROR.name,
                totalBytes = totalBytes.coerceAtLeast(entity.totalBytes),
                completedBytes = downloadedBytes,
                downloadSpeed = 0L,
                errorMessage = errorMessage ?: "System download failed",
                updatedAt = now,
            )
        }
        dao.update(updated)
        if (succeeded) {
            onDownloadCompleted?.invoke(updated.toDomain())
        }
    }

    val domainPartLimits: StateFlow<List<DomainPartLimitEntity>> =
        domainPartLimitDao?.observeAll()?.stateIn(scope, SharingStarted.Eagerly, emptyList())
            ?: MutableStateFlow(emptyList())

    val websiteDownloadLimits: StateFlow<List<WebsiteDownloadLimitEntity>> =
        websiteDownloadLimitDao?.observeAll()?.stateIn(scope, SharingStarted.Eagerly, emptyList())
            ?: MutableStateFlow(emptyList())

    val savedHttpCredentials: StateFlow<List<SavedHttpCredentialEntity>> =
        savedHttpCredentialDao?.observeAll()?.stateIn(scope, SharingStarted.Eagerly, emptyList())
            ?: MutableStateFlow(emptyList())

    suspend fun upsertDomainPartLimit(domain: String, maxParts: Int) {
        domainPartLimitDao?.upsert(DomainPartLimitEntity(domain.trim().lowercase(), maxParts.coerceIn(1, 32)))
    }

    suspend fun upsertAllDomainPartLimits(items: List<DomainPartLimitEntity>) {
        domainPartLimitDao?.upsertAll(items)
    }

    suspend fun deleteDomainPartLimit(domain: String) {
        domainPartLimitDao?.deleteByDomain(domain)
    }

    suspend fun deleteAllDomainPartLimits() {
        domainPartLimitDao?.deleteAll()
    }

    suspend fun upsertWebsiteDownloadLimit(domain: String, maxConcurrent: Int) {
        websiteDownloadLimitDao?.upsert(WebsiteDownloadLimitEntity(domain.trim().lowercase(), maxConcurrent.coerceIn(1, 16)))
    }

    suspend fun upsertAllWebsiteDownloadLimits(items: List<WebsiteDownloadLimitEntity>) {
        websiteDownloadLimitDao?.upsertAll(items)
    }

    suspend fun deleteWebsiteDownloadLimit(domain: String) {
        websiteDownloadLimitDao?.deleteByDomain(domain)
    }

    suspend fun deleteAllWebsiteDownloadLimits() {
        websiteDownloadLimitDao?.deleteAll()
    }

    suspend fun upsertSavedCredential(entity: SavedHttpCredentialEntity) {
        savedHttpCredentialDao?.upsert(entity)
    }

    suspend fun deleteSavedCredential(id: String) {
        savedHttpCredentialDao?.deleteById(id)
    }

    suspend fun deleteAllSavedCredentials() {
        savedHttpCredentialDao?.deleteAll()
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
        referer = referer,
        userAgentPreset = userAgentPreset,
        retryEnabled = retryEnabled,
        retryCount = retryCount,
        useProxy = useProxy,
        wifiOnly = wifiOnly,
        hiddenFile = hiddenFile,
        disableFileMove = disableFileMove,
        useSystemDownloader = useSystemDownloader,
        advanceMethod = advanceMethod,
        sequential = sequential,
        firstLastPieces = firstLastPieces,
        uploadLimitBytesPerSec = uploadLimitBytesPerSec,
        decryptionKeyBase64 = decryptionKeyBase64,
        decryptionIvBase64 = decryptionIvBase64,
        usePageTitle = usePageTitle,
        engineType = runCatching { EngineType.valueOf(engineType) }.getOrDefault(EngineType.ARIA2),
        systemDownloadId = systemDownloadId,
        averageSpeed = averageSpeed,
        totalActiveTimeMs = totalActiveTimeMs,
        customOrder = customOrder,
        isScheduled = isScheduled,
        scheduleId = scheduleId,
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
        referer = referer,
        userAgentPreset = userAgentPreset,
        retryEnabled = retryEnabled,
        retryCount = retryCount,
        useProxy = useProxy,
        wifiOnly = wifiOnly,
        hiddenFile = hiddenFile,
        disableFileMove = disableFileMove,
        useSystemDownloader = useSystemDownloader,
        advanceMethod = advanceMethod,
        sequential = sequential,
        firstLastPieces = firstLastPieces,
        uploadLimitBytesPerSec = uploadLimitBytesPerSec,
        decryptionKeyBase64 = decryptionKeyBase64,
        decryptionIvBase64 = decryptionIvBase64,
        usePageTitle = usePageTitle,
        engineType = engineType.name,
        systemDownloadId = systemDownloadId,
        averageSpeed = averageSpeed,
        totalActiveTimeMs = totalActiveTimeMs,
        customOrder = customOrder,
        isScheduled = isScheduled,
        scheduleId = scheduleId,
    )

    suspend fun startScheduledDownloads(
        scheduleId: String = "default",
        speedLimitKbps: Int = 0,
        customRetryCount: Int = 0,
    ) {
        val scheduled = tasks.value.filter {
            it.isScheduled && (it.scheduleId == null || it.scheduleId == scheduleId) &&
                (it.status == DownloadStatus.PAUSED || it.status == DownloadStatus.ERROR || it.status == DownloadStatus.QUEUED)
        }
        if (speedLimitKbps > 0) {
            runCatching {
                engineManager.rpcClient?.changeGlobalOption(
                    mapOf("max-overall-download-limit" to "${speedLimitKbps}K"),
                )
            }
        }
        scheduled.forEach { task ->
            if (customRetryCount > 0) {
                val entity = dao.getById(task.id)
                if (entity != null) {
                    dao.update(entity.copy(retryCount = customRetryCount, retryEnabled = true))
                }
            }
            if (task.status == DownloadStatus.ERROR) {
                retryTask(task.id)
            } else {
                resumeTask(task.id)
            }
        }
    }

    suspend fun pauseScheduledDownloads(scheduleId: String = "default") {
        val scheduled = tasks.value.filter {
            it.isScheduled && (it.scheduleId == null || it.scheduleId == scheduleId) && it.isInProgress
        }
        scheduled.forEach { task -> pauseTask(task.id) }
        val globalLimit = settings.value.globalDownloadLimitKbps
        runCatching {
            engineManager.rpcClient?.changeGlobalOption(
                mapOf("max-overall-download-limit" to if (globalLimit > 0) "${globalLimit}K" else "0"),
            )
        }
    }

    suspend fun deleteOldLinks(days: Int, onlyFinished: Boolean): Int {
        if (days <= 0) return 0
        val cutoffMs = System.currentTimeMillis() - (days.toLong() * 86_400_000L)
        return dao.deleteOlderThan(cutoffMs, onlyFinished)
    }

    companion object {
        private const val TAG = "DownloadRepo"
        private const val MAX_SPEED_SAMPLES = 40
    }
}
