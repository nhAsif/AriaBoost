package com.ariaboost.app.feature.downloads

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.AddDownloadRequest
import com.ariaboost.app.component.downloads.CaptureCandidate
import com.ariaboost.app.component.downloads.CaptureDecision
import com.ariaboost.app.component.downloads.CaptureRuleConfig
import com.ariaboost.app.component.downloads.CaptureRules
import com.ariaboost.app.component.downloads.DownloadCategory
import com.ariaboost.app.component.downloads.DownloadClassifiers
import com.ariaboost.app.component.downloads.DownloadKind
import com.ariaboost.app.component.downloads.DownloadStatus
import com.ariaboost.app.component.downloads.DownloadTask
import com.ariaboost.app.component.downloads.FilterTab
import com.ariaboost.app.component.downloads.QueueFilterSort
import com.ariaboost.app.component.downloads.SortOrder
import com.ariaboost.app.component.downloads.TimeFilter
import com.ariaboost.app.component.engine.Aria2GlobalStat
import com.ariaboost.app.component.engine.EngineState
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.system.ClipboardMonitorHelper
import com.ariaboost.app.component.system.EngineHostCoordinator
import com.ariaboost.app.integration.downloadengine.DownloadExportImport
import com.ariaboost.app.integration.downloadengine.DownloadRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DownloadsViewModel(
    private val appContext: Context,
    private val repository: DownloadRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DownloadsUiState())
    val uiState: StateFlow<DownloadsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DownloadsEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<DownloadsEvent> = _events.asSharedFlow()

    val hasLoaded: StateFlow<Boolean> = repository.hasLoaded
    val settings: StateFlow<AppSettings> = repository.settings
    val engineState: StateFlow<EngineState> = repository.engineState
    val globalStat: StateFlow<Aria2GlobalStat> = repository.globalStat
    val allTasks: StateFlow<List<DownloadTask>> = repository.tasks

    val filteredTasks: StateFlow<List<DownloadTask>> = combine(
        repository.tasks,
        _uiState,
    ) { tasks, state ->
        QueueFilterSort.filterAndSort(
            tasks = tasks,
            tab = state.filterTab,
            category = state.selectedCategory,
            timeFilter = state.selectedTimeFilter,
            sortOrder = state.sortOrder,
            searchQuery = state.searchQuery,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setActiveDetailId(id: String?) {
        _uiState.value = _uiState.value.copy(activeDetailId = id)
    }

    fun setFilterTab(tab: FilterTab) {
        _uiState.value = _uiState.value.copy(filterTab = tab)
    }

    fun setCategory(category: DownloadCategory) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
    }

    fun setTimeFilter(timeFilter: TimeFilter) {
        _uiState.value = _uiState.value.copy(selectedTimeFilter = timeFilter)
    }

    fun setSortOrder(order: SortOrder) {
        _uiState.value = _uiState.value.copy(sortOrder = order)
    }

    fun setSearchQuery(query: String) {
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun setSearchActive(active: Boolean) {
        _uiState.value = _uiState.value.copy(
            searchActive = active,
            searchQuery = if (active) _uiState.value.searchQuery else "",
        )
    }

    fun clearFilters() {
        _uiState.value = _uiState.value.copy(
            filterTab = FilterTab.ALL,
            selectedCategory = DownloadCategory.ALL,
            selectedTimeFilter = TimeFilter.ALL,
            searchQuery = "",
            searchActive = false,
        )
    }

    fun defaultDownloadDir(): File = repository.defaultPublicDownloadDir()

    fun refreshQueue() {
        viewModelScope.launch {
            runCatching { repository.syncOnce() }
        }
    }

    fun setShowStorageInfo(show: Boolean) {
        _uiState.value = _uiState.value.copy(showStorageInfoDialog = show)
    }

    fun setPropertiesTask(task: DownloadTask?) {
        _uiState.value = _uiState.value.copy(propertiesTask = task)
    }

    fun setRenameTask(task: DownloadTask?) {
        _uiState.value = _uiState.value.copy(renameTask = task)
    }

    fun setUpdateRefererTask(task: DownloadTask?) {
        _uiState.value = _uiState.value.copy(updateRefererTask = task)
    }

    fun setRemoveConfirmTask(task: DownloadTask?) {
        _uiState.value = _uiState.value.copy(removeConfirmTask = task)
    }

    fun pauseAll() {
        viewModelScope.launch {
            repository.pauseAllActive()
            _events.emit(DownloadsEvent.Message("Paused active downloads"))
        }
    }

    fun startAll() {
        viewModelScope.launch {
            repository.resumeAllPaused()
            EngineHostCoordinator.startHost(appContext, isAppVisible = true)
            _events.emit(DownloadsEvent.Message("Started paused downloads"))
        }
    }

    fun removeAll(deleteFiles: Boolean) {
        viewModelScope.launch {
            repository.removeAllTasks(deleteFiles)
            _events.emit(DownloadsEvent.Message("Removed all downloads"))
        }
    }

    fun removeAllFinished(deleteFiles: Boolean) {
        viewModelScope.launch {
            repository.removeAllFinished(deleteFiles)
            _events.emit(DownloadsEvent.Message("Removed finished downloads"))
        }
    }

    fun removeLeftoverPartFiles() {
        viewModelScope.launch {
            val activeNames = allTasks.value
                .filter { !it.isTerminal }
                .map { it.fileName }
                .toSet()
            val deleted = withContext(Dispatchers.IO) {
                val leftovers = DownloadExportImport.findLeftoverPartFiles(defaultDownloadDir(), activeNames)
                leftovers.count { it.delete() }
            }
            _events.emit(
                DownloadsEvent.Message(
                    if (deleted == 0) "No leftover part files found" else "Removed $deleted leftover file(s)",
                ),
            )
        }
    }

    fun exportAllLinks() {
        val text = DownloadExportImport.exportLinkList(allTasks.value)
        if (text.isBlank()) {
            viewModelScope.launch { _events.emit(DownloadsEvent.Message("No downloads to export")) }
            return
        }
        viewModelScope.launch { _events.emit(DownloadsEvent.ShareText("AriaBoost links", text)) }
    }

    fun exportAllJson() {
        val text = DownloadExportImport.exportJson(allTasks.value)
        viewModelScope.launch { _events.emit(DownloadsEvent.ShareText("AriaBoost backup JSON", text)) }
    }

    fun exportSingleTask(task: DownloadTask) {
        val text = DownloadExportImport.exportSingleJson(task)
        viewModelScope.launch { _events.emit(DownloadsEvent.ShareText(task.fileName, text)) }
    }

    fun importDownloadsFromText(rawText: String) {
        val requests = DownloadExportImport.importAuto(rawText)
        if (requests.isEmpty()) {
            viewModelScope.launch { _events.emit(DownloadsEvent.Message("No valid downloads found to import")) }
            return
        }
        viewModelScope.launch {
            var added = 0
            requests.forEach { req ->
                if (repository.addDownload(req).isSuccess) added++
            }
            if (added > 0) EngineHostCoordinator.startHost(appContext, isAppVisible = true)
            _events.emit(DownloadsEvent.Message("Imported $added download(s)"))
        }
    }

    fun moveTask(task: DownloadTask, direction: Int) {
        val orderedIds = filteredTasks.value.map { it.id }
        viewModelScope.launch {
            repository.moveTaskCustomOrder(task.id, direction, orderedIds)
            _uiState.value = _uiState.value.copy(sortOrder = SortOrder.CUSTOM)
        }
    }

    fun forceStartTask(id: String) {
        viewModelScope.launch {
            repository.forceStartTask(id)
                .onSuccess { EngineHostCoordinator.startHost(appContext, isAppVisible = true) }
                .onFailure { _events.emit(DownloadsEvent.Message(it.message ?: "Failed to force start")) }
        }
    }

    fun renameTask(task: DownloadTask, newName: String) {
        viewModelScope.launch {
            repository.renameTaskFile(task.id, newName)
                .onSuccess { _events.emit(DownloadsEvent.Message("Renamed to $newName")) }
                .onFailure { _events.emit(DownloadsEvent.Message(it.message ?: "Rename failed")) }
        }
    }

    fun updateReferer(task: DownloadTask, referer: String) {
        viewModelScope.launch {
            repository.updateTaskReferer(task.id, referer)
            _events.emit(DownloadsEvent.Message("Referer updated"))
        }
    }

    fun openEditOptions(task: DownloadTask, redownload: Boolean = false) {
        openAddSheet(
            AddSheetSeed(
                url = task.url,
                fileName = task.fileName,
                kind = task.kind,
                isEditOptionsForId = if (redownload) null else task.id,
                isRedownloadWithOptions = redownload,
                referer = task.referer,
                connections = task.connections,
                wifiOnly = task.wifiOnly,
                retryEnabled = task.retryEnabled,
                useProxy = task.useProxy,
                hiddenFile = task.hiddenFile,
                advanceMethod = task.advanceMethod,
                sequential = task.sequential,
                firstLastPieces = task.firstLastPieces,
                disableFileMove = task.disableFileMove,
                useSystemDownloader = task.useSystemDownloader,
                usePageTitle = task.usePageTitle,
                decryptionKeyBase64 = task.decryptionKeyBase64.orEmpty(),
                decryptionIvBase64 = task.decryptionIvBase64.orEmpty(),
                saveDir = task.saveDir,
                maxSpeedKbps = if (task.maxSpeedBytesPerSec > 0L) (task.maxSpeedBytesPerSec / 1024L).toString() else "",
                uploadLimitKbps = if (task.uploadLimitBytesPerSec > 0L) (task.uploadLimitBytesPerSec / 1024L).toString() else "",
                userAgentPresetName = task.userAgentPreset,
            ),
        )
    }

    fun checkClipboardIfEnabled() {
        val s = settings.value
        if (!s.clipboardMonitorEnabled) return
        val candidateUrl = ClipboardMonitorHelper.readClipboardUrl(appContext) ?: return
        val excluded = CaptureRules.parseExcludedExtensions(s.clipboardExcludedExtensions)
        if (CaptureRules.isExtensionExcluded(candidateUrl, excluded)) return
        if (allTasks.value.any { it.url == candidateUrl }) return
        ClipboardMonitorHelper.vibrateForCapture(appContext, s.clipboardVibrationMode, success = true)
        handleIncomingLink(candidateUrl, fromClipboard = true)
    }

    fun openAddSheet(seed: AddSheetSeed = AddSheetSeed()) {
        _uiState.value = _uiState.value.copy(addSheetSeed = seed)
    }

    fun closeAddSheet() {
        _uiState.value = _uiState.value.copy(addSheetSeed = null)
    }

    fun openAddFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val mime = appContext.contentResolver.getType(uri).orEmpty()
                    val name = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
                    val isMetalink = mime.contains("metalink") ||
                        name.endsWith(".metalink", true) ||
                        name.endsWith(".meta4", true)
                    val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Could not read selected file.")
                    require(bytes.size <= 16 * 1024 * 1024) { "File is too large to import." }
                    val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    AddSheetSeed(
                        url = "",
                        fileName = DownloadUtils.sanitizeFilename(name, if (isMetalink) "download.metalink" else "download.torrent"),
                        kind = if (isMetalink) DownloadKind.METALINK else DownloadKind.TORRENT,
                        payloadBase64 = b64,
                    )
                }
            }
            result.onSuccess { openAddSheet(it) }
                .onFailure { _events.emit(DownloadsEvent.Message(it.message ?: "Could not open file.")) }
        }
    }

    fun handleIncomingLink(
        rawLink: String,
        fileNameOverride: String = "",
        saveDirOverride: String = "",
        headersOverride: List<String> = emptyList(),
        refererOverride: String = "",
        fromClipboard: Boolean = false,
    ) {
        val trimmed = rawLink.trim()
        if (!DownloadUtils.isAllowedScheme(trimmed)) {
            if (!settings.value.suppressCaptureToasts) {
                viewModelScope.launch {
                    _events.emit(DownloadsEvent.Message("Unsupported link scheme."))
                }
            }
            return
        }
        val s = settings.value
        if (s.autoOpenHtmlPage && CaptureRules.isLikelyHtmlUrl(trimmed)) {
            viewModelScope.launch {
                _events.emit(DownloadsEvent.OpenUrlInBrowser(trimmed))
            }
            return
        }
        val kind = DownloadClassifiers.detectKind(trimmed)
        val config = CaptureRuleConfig(
            skipEditor = s.skipDownloadEditor,
            autoStartOnSkip = s.autoStartOnSkipEditor,
            showDialogWhenUnknownSize = s.showDialogWhenUnknownSize,
            showDialogWhenNotWifi = s.showDialogWhenNotWifi,
            showDialogWhenLargeFile = s.showDialogWhenLargeFile,
            largeFileThresholdBytes = s.largeFileThresholdMb * 1024L * 1024L,
            showDialogWhenPasswordProtected = s.showDialogWhenPasswordProtected,
            showDialogWhenTorrent = s.showDialogWhenTorrent,
            excludedExtensionsRaw = s.clipboardExcludedExtensions,
        )
        val decision = CaptureRules.decide(
            CaptureCandidate(url = trimmed, kind = kind),
            config,
        )
        val resolvedName = fileNameOverride.ifBlank { DownloadUtils.extractFilenameFromUrl(trimmed) }
        if (decision != CaptureDecision.SHOW_EDITOR && !fromClipboard) {
            submitDownload(
                AddDownloadRequest(
                    url = trimmed,
                    fileName = resolvedName,
                    saveDir = saveDirOverride,
                    headers = headersOverride,
                    referer = refererOverride,
                    kind = kind,
                    startPaused = decision == CaptureDecision.SKIP_AND_QUEUE_PAUSED,
                ),
            )
            return
        }
        openAddSheet(
            AddSheetSeed(
                url = trimmed,
                fileName = resolvedName,
                kind = kind,
                saveDir = saveDirOverride,
                referer = refererOverride,
            ),
        )
    }

    fun submitDownload(request: AddDownloadRequest, bypassLocalNetworkCheck: Boolean = false) {
        val retryId = _uiState.value.addSheetSeed?.isRetryEditForId
        if (retryId != null) {
            closeAddSheet()
            viewModelScope.launch {
                repository.retryTask(retryId, request.url)
                EngineHostCoordinator.startHost(appContext, isAppVisible = true)
            }
            return
        }

        val editOptionsId = _uiState.value.addSheetSeed?.isEditOptionsForId
        if (editOptionsId != null) {
            closeAddSheet()
            viewModelScope.launch {
                repository.updateTaskOptions(editOptionsId, request)
                _events.emit(DownloadsEvent.Message("Settings updated"))
            }
            return
        }

        if (!bypassLocalNetworkCheck &&
            android.os.Build.VERSION.SDK_INT >= 37 &&
            request.kind == DownloadKind.URI &&
            DownloadUtils.isLocalNetworkUrl(request.url)
        ) {
            _uiState.value = _uiState.value.copy(requestLocalNetworkForRequest = request)
            return
        }

        closeAddSheet()
        viewModelScope.launch {
            val s = settings.value
            if (!s.notificationPromptShown && android.os.Build.VERSION.SDK_INT >= 33) {
                repository.settingsStore.update { it.copy(notificationPromptShown = true) }
                _uiState.value = _uiState.value.copy(requestNotificationPermission = true)
            }
            val result = repository.addDownload(request)
            result.onSuccess {
                if (!request.startPaused) {
                    EngineHostCoordinator.startHost(appContext, isAppVisible = true)
                }
                _events.emit(DownloadsEvent.Message(if (request.startPaused) "Added paused" else "Download added"))
            }.onFailure { err ->
                _events.emit(DownloadsEvent.Message(err.message ?: "Failed to add download."))
            }
        }
    }

    fun clearNotificationPromptFlag() {
        _uiState.value = _uiState.value.copy(requestNotificationPermission = false)
    }

    fun clearLocalNetworkPrompt(proceed: Boolean) {
        val pending = _uiState.value.requestLocalNetworkForRequest
        _uiState.value = _uiState.value.copy(requestLocalNetworkForRequest = null)
        if (proceed && pending != null) {
            submitDownload(pending, bypassLocalNetworkCheck = true)
        }
    }

    fun pauseTask(id: String) {
        viewModelScope.launch { repository.pauseTask(id) }
    }

    fun resumeTask(id: String) {
        viewModelScope.launch {
            repository.resumeTask(id)
                .onSuccess { EngineHostCoordinator.startHost(appContext, isAppVisible = true) }
                .onFailure { err -> _events.emit(DownloadsEvent.Message(err.message ?: "Failed to resume download.")) }
        }
    }

    fun retryTask(id: String) {
        viewModelScope.launch {
            repository.retryTask(id)
                .onSuccess { EngineHostCoordinator.startHost(appContext, isAppVisible = true) }
                .onFailure { err -> _events.emit(DownloadsEvent.Message(err.message ?: "Failed to retry download.")) }
        }
    }

    fun removeTask(task: DownloadTask, deleteFiles: Boolean, allowUndo: Boolean = !deleteFiles) {
        viewModelScope.launch {
            repository.removeTask(task.id, deleteFiles)
            if (allowUndo) {
                _events.emit(DownloadsEvent.RemovedWithUndo(task, "Removed ${task.fileName}"))
            } else {
                _events.emit(DownloadsEvent.Message(if (deleteFiles) "Deleted ${task.fileName}" else "Removed ${task.fileName}"))
            }
        }
    }

    fun undoRemove(task: DownloadTask) {
        viewModelScope.launch {
            repository.restoreTask(task)
        }
    }

    fun toggleSelection(id: String) {
        val current = _uiState.value.selectedIds
        val next = if (id in current) current - id else current + id
        _uiState.value = _uiState.value.copy(selectedIds = next)
    }

    fun selectAllVisible() {
        _uiState.value = _uiState.value.copy(selectedIds = filteredTasks.value.map { it.id }.toSet())
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(selectedIds = emptySet())
    }

    fun pauseSelected() {
        val ids = _uiState.value.selectedIds.toList()
        clearSelection()
        viewModelScope.launch { ids.forEach { repository.pauseTask(it) } }
    }

    fun resumeSelected() {
        val ids = _uiState.value.selectedIds.toList()
        clearSelection()
        viewModelScope.launch {
            ids.forEach { repository.resumeTask(it) }
            EngineHostCoordinator.startHost(appContext, isAppVisible = true)
        }
    }

    fun removeSelected(deleteFiles: Boolean) {
        val ids = _uiState.value.selectedIds.toSet()
        clearSelection()
        viewModelScope.launch {
            ids.forEach { repository.removeTask(it, deleteFiles) }
            _events.emit(DownloadsEvent.Message("Removed ${ids.size} items"))
        }
    }

    fun retryEngineStart() {
        viewModelScope.launch {
            runCatching {
                val s = settings.value
                repository.engineManager.ensureRunning(
                    maxConcurrentDownloads = s.maxConcurrentDownloads,
                    defaultConnections = s.defaultConnections,
                    maxOverallDownloadLimitBytes = s.globalDownloadLimitKbps * 1024L,
                    maxOverallUploadLimitBytes = s.globalUploadLimitKbps * 1024L,
                    seedRatio = s.seedRatio,
                    seedTimeMinutes = s.seedTimeMinutes,
                    allowLocalPeerDiscovery = s.allowLocalPeerDiscovery,
                )
            }.onFailure { err ->
                _events.emit(DownloadsEvent.Message(err.message ?: "Engine failed to start."))
            }
        }
    }

    class Factory(
        private val context: Context,
        private val repository: DownloadRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DownloadsViewModel(context.applicationContext, repository) as T
        }
    }
}
