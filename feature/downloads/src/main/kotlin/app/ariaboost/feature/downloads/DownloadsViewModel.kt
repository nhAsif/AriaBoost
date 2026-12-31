package app.ariaboost.feature.downloads

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.ariaboost.common.utils.DownloadUtils
import app.ariaboost.component.downloads.AddDownloadRequest
import app.ariaboost.component.downloads.DownloadCategory
import app.ariaboost.component.downloads.DownloadClassifiers
import app.ariaboost.component.downloads.DownloadKind
import app.ariaboost.component.downloads.DownloadStatus
import app.ariaboost.component.downloads.DownloadTask
import app.ariaboost.component.downloads.FilterTab
import app.ariaboost.component.downloads.SortOrder
import app.ariaboost.component.engine.Aria2GlobalStat
import app.ariaboost.component.engine.EngineState
import app.ariaboost.component.settings.AppSettings
import app.ariaboost.component.system.EngineHostCoordinator
import app.ariaboost.integration.downloadengine.DownloadRepository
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

    fun setActiveDetailId(id: String?) {
        _uiState.value = _uiState.value.copy(activeDetailId = id)
    }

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
                .onFailure { _events.emit(DownloadsEvent.Message(it.message ?: "Could not open file.")) }
        }
    }

    fun handleIncomingLink(rawLink: String) {
        val trimmed = rawLink.trim()
        if (!DownloadUtils.isAllowedScheme(trimmed)) {
            viewModelScope.launch {
                _events.emit(DownloadsEvent.Message("Unsupported link scheme."))
            }
            return
        }
        val kind = DownloadClassifiers.detectKind(trimmed)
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
