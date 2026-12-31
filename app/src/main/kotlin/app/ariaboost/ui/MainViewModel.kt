package app.ariaboost.ui

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.ariaboost.core.data.AddDownloadRequest
import app.ariaboost.core.data.AppSettings
import app.ariaboost.core.data.DownloadCategory
import app.ariaboost.core.data.DownloadKind
import app.ariaboost.core.data.DownloadRepository
import app.ariaboost.core.data.DownloadStatus
import app.ariaboost.core.data.DownloadTask
import app.ariaboost.core.data.DownloadUtils
import app.ariaboost.core.data.FilterTab
import app.ariaboost.core.data.SortOrder
import app.ariaboost.core.engine.Aria2File
import app.ariaboost.core.engine.Aria2GlobalStat
import app.ariaboost.core.engine.Aria2Peer
import app.ariaboost.core.engine.EngineState
import app.ariaboost.core.system.EngineHostCoordinator
import app.ariaboost.core.system.StorageHelper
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

data class AddSheetSeed(
    val url: String = "",
    val fileName: String = "",
    val kind: DownloadKind = DownloadKind.URI,
    val payloadBase64: String? = null,
    val isRetryEditForId: String? = null,
)

data class MainUiState(
    val filterTab: FilterTab = FilterTab.ALL,
    val selectedCategory: DownloadCategory = DownloadCategory.ALL,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val searchQuery: String = "",
    val searchActive: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val activeDetailId: String? = null,
    val showSettings: Boolean = false,
    val showLicenses: Boolean = false,
    val addSheetSeed: AddSheetSeed? = null,
    val detailFiles: List<Aria2File> = emptyList(),
    val detailPeers: List<Aria2Peer> = emptyList(),
    val detailLogs: List<String> = emptyList(),
    val detailLoading: Boolean = false,
    val requestNotificationPermission: Boolean = false,
    val requestLocalNetworkForRequest: AddDownloadRequest? = null,
)

sealed interface UiEvent {
    data class Message(val text: String) : UiEvent
    data class RemovedWithUndo(val task: DownloadTask, val message: String) : UiEvent
}

class MainViewModel(
    private val appContext: Context,
    val repository: DownloadRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val hasLoaded: StateFlow<Boolean> = repository.hasLoaded
    val settings: StateFlow<AppSettings> = repository.settings
    val engineState: StateFlow<EngineState> = repository.engineState
    val globalStat: StateFlow<Aria2GlobalStat> = repository.globalStat
    val speedHistory: StateFlow<Map<String, List<Long>>> = repository.speedHistory
    val allTasks: StateFlow<List<DownloadTask>> = repository.tasks

    val filteredTasks: StateFlow<List<DownloadTask>> = combine(
        repository.tasks,
        _uiState,
    ) { tasks, state ->
        val query = state.searchQuery.trim().lowercase()
        val filtered = tasks.filter { task ->
            val tabMatch = when (state.filterTab) {
                FilterTab.ALL -> true
                FilterTab.ACTIVE -> task.isInProgress || task.status == DownloadStatus.PAUSED
                FilterTab.DONE -> task.status == DownloadStatus.COMPLETE
                FilterTab.FAILED -> task.status == DownloadStatus.ERROR
            }
            val catMatch = state.selectedCategory == DownloadCategory.ALL || task.category == state.selectedCategory
            val queryMatch = query.isEmpty() ||
                task.fileName.lowercase().contains(query) ||
                task.url.lowercase().contains(query)
            tabMatch && catMatch && queryMatch
        }
        when (state.sortOrder) {
            SortOrder.NEWEST -> filtered.sortedByDescending { it.createdAt }
            SortOrder.NAME -> filtered.sortedBy { it.fileName.lowercase() }
            SortOrder.SIZE -> filtered.sortedByDescending { it.totalBytes }
            SortOrder.PROGRESS -> filtered.sortedByDescending { it.progress }
            SortOrder.QUEUE -> filtered.sortedBy { it.queueOrder }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setFilterTab(tab: FilterTab) {
        _uiState.value = _uiState.value.copy(filterTab = tab)
    }

    fun setCategory(category: DownloadCategory) {
        _uiState.value = _uiState.value.copy(selectedCategory = category)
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
            searchQuery = "",
            searchActive = false,
        )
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
                .onFailure { _events.emit(UiEvent.Message(it.message ?: "Could not open file.")) }
        }
    }

    fun handleIncomingLink(rawLink: String) {
        val trimmed = rawLink.trim()
        if (!DownloadUtils.isAllowedScheme(trimmed)) {
            viewModelScope.launch {
                _events.emit(UiEvent.Message("Unsupported link scheme."))
            }
            return
        }
        val kind = DownloadUtils.detectKind(trimmed)
        openAddSheet(
            AddSheetSeed(
                url = trimmed,
                fileName = DownloadUtils.extractFilenameFromUrl(trimmed),
                kind = kind,
            ),
        )
    }

    fun submitDownload(request: AddDownloadRequest, bypassLocalNetworkCheck: Boolean = false) {
        val editId = _uiState.value.addSheetSeed?.isRetryEditForId
        if (editId != null) {
            closeAddSheet()
            viewModelScope.launch {
                repository.retryTask(editId, request.url)
                EngineHostCoordinator.startHost(appContext, isAppVisible = true)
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
                _events.emit(UiEvent.Message(if (request.startPaused) "Added paused" else "Download added"))
            }.onFailure { err ->
                _events.emit(UiEvent.Message(err.message ?: "Failed to add download."))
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

    fun openDetails(taskId: String) {
        _uiState.value = _uiState.value.copy(
            activeDetailId = taskId,
            detailFiles = emptyList(),
            detailPeers = emptyList(),
            detailLogs = emptyList(),
            detailLoading = true,
        )
        refreshDetails(taskId)
    }

    fun closeDetails() {
        _uiState.value = _uiState.value.copy(activeDetailId = null)
    }

    fun refreshDetails(taskId: String) {
        viewModelScope.launch {
            val files = repository.getFiles(taskId)
            val peers = repository.getPeers(taskId)
            val logs = repository.engineManager.readRecentEngineLogLines(80)
            if (_uiState.value.activeDetailId == taskId) {
                _uiState.value = _uiState.value.copy(
                    detailFiles = files,
                    detailPeers = peers,
                    detailLogs = logs,
                    detailLoading = false,
                )
            }
        }
    }

    fun pauseTask(id: String) {
        viewModelScope.launch { repository.pauseTask(id) }
    }

    fun resumeTask(id: String) {
        viewModelScope.launch {
            repository.resumeTask(id)
            EngineHostCoordinator.startHost(appContext, isAppVisible = true)
        }
    }

    fun retryTask(id: String) {
        viewModelScope.launch {
            repository.retryTask(id)
            EngineHostCoordinator.startHost(appContext, isAppVisible = true)
        }
    }

    fun reorderQueue(id: String, delta: Int) {
        viewModelScope.launch {
            repository.reorderQueue(id, delta)
            repository.syncOnce()
        }
    }

    fun updateTaskSpeedLimit(id: String, kbps: Int) {
        viewModelScope.launch {
            repository.updateTaskSpeedLimit(id, kbps)
            _events.emit(UiEvent.Message(if (kbps <= 0) "Speed limit removed" else "Limit set to $kbps KB/s"))
        }
    }

    fun applyTorrentFileSelection(id: String, selectedIndices: Set<Int>) {
        viewModelScope.launch {
            repository.updateTorrentFileSelection(id, selectedIndices)
            refreshDetails(id)
            _events.emit(UiEvent.Message("File selection updated"))
        }
    }

    fun removeTask(task: DownloadTask, deleteFiles: Boolean, allowUndo: Boolean = !deleteFiles) {
        viewModelScope.launch {
            repository.removeTask(task.id, deleteFiles)
            if (_uiState.value.activeDetailId == task.id) {
                closeDetails()
            }
            if (allowUndo) {
                _events.emit(UiEvent.RemovedWithUndo(task, "Removed ${task.fileName}"))
            } else {
                _events.emit(UiEvent.Message(if (deleteFiles) "Deleted ${task.fileName}" else "Removed ${task.fileName}"))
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
            _events.emit(UiEvent.Message("Removed ${ids.size} items"))
        }
    }

    fun openSettings() {
        _uiState.value = _uiState.value.copy(showSettings = true)
    }

    fun closeSettings() {
        _uiState.value = _uiState.value.copy(showSettings = false)
    }

    fun openLicenses() {
        _uiState.value = _uiState.value.copy(showLicenses = true)
    }

    fun closeLicenses() {
        _uiState.value = _uiState.value.copy(showLicenses = false)
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            repository.settingsStore.update(transform)
            repository.applyGlobalOptions(transform(settings.value))
        }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            repository.settingsStore.update { it.copy(onboardingCompleted = true) }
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
                _events.emit(UiEvent.Message(err.message ?: "Engine failed to start."))
            }
        }
    }

    fun defaultFolderDisplay(safTreeUri: String?): String =
        StorageHelper.describeSafUri(appContext, safTreeUri)

    fun freeSpaceDisplay(): String =
        DownloadUtils.formatBytes(StorageHelper.getAvailableBytes(repository.defaultPublicDownloadDir()))

    class Factory(
        private val context: Context,
        private val repository: DownloadRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(context.applicationContext, repository) as T
        }
    }
}
