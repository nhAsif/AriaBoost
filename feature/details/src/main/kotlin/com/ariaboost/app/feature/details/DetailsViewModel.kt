package com.ariaboost.app.feature.details

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ariaboost.app.component.downloads.DownloadTask
import com.ariaboost.app.component.engine.Aria2File
import com.ariaboost.app.component.engine.Aria2Peer
import com.ariaboost.app.component.engine.TorrentStatusSnapshot
import com.ariaboost.app.component.engine.TrackerManager
import com.ariaboost.app.component.system.EngineHostCoordinator
import com.ariaboost.app.integration.downloadengine.DownloadRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class DetailsUiState(
    val activeDetailId: String? = null,
    val files: List<Aria2File> = emptyList(),
    val peers: List<Aria2Peer> = emptyList(),
    val logs: List<String> = emptyList(),
    val trackers: List<String> = emptyList(),
    val torrentSnapshot: TorrentStatusSnapshot? = null,
    val loading: Boolean = false,
)

sealed interface DetailsEvent {
    data class Message(val text: String) : DetailsEvent
    data class RemovedWithUndo(val task: DownloadTask, val message: String) : DetailsEvent
}

class DetailsViewModel(
    private val appContext: Context,
    private val repository: DownloadRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DetailsUiState())
    val uiState: StateFlow<DetailsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DetailsEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<DetailsEvent> = _events.asSharedFlow()

    val speedHistory: StateFlow<Map<String, List<Long>>> = repository.speedHistory

    fun openDetails(taskId: String) {
        _uiState.value = DetailsUiState(
            activeDetailId = taskId,
            loading = true,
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
            val snapshot = repository.getTorrentStatus(taskId)
            val trackers = snapshot?.trackers.orEmpty()
            if (_uiState.value.activeDetailId == taskId) {
                _uiState.value = _uiState.value.copy(
                    files = files,
                    peers = peers,
                    logs = logs,
                    trackers = trackers,
                    torrentSnapshot = snapshot,
                    loading = false,
                )
            }
        }
    }

    fun updateTorrentTrackers(id: String, rawTrackersText: String) {
        viewModelScope.launch {
            val parsed = TrackerManager.parseTrackerList(rawTrackersText)
            val result = repository.updateTorrentTrackers(id, parsed)
            if (result.isSuccess) {
                refreshDetails(id)
                _events.emit(DetailsEvent.Message("Updated ${parsed.size} trackers"))
            } else {
                _events.emit(DetailsEvent.Message(result.exceptionOrNull()?.message ?: "Failed to update trackers"))
            }
        }
    }

    fun forceReannounce(id: String) {
        viewModelScope.launch {
            val result = repository.forceReannounceTorrent(id)
            if (result.isSuccess) {
                refreshDetails(id)
                _events.emit(DetailsEvent.Message("Tracker reannounce requested"))
            } else {
                _events.emit(DetailsEvent.Message(result.exceptionOrNull()?.message ?: "Reannounce failed"))
            }
        }
    }

    fun forceRecheck(id: String) {
        viewModelScope.launch {
            val result = repository.forceRecheckTorrent(id)
            if (result.isSuccess) {
                refreshDetails(id)
                _events.emit(DetailsEvent.Message("Recheck started"))
            } else {
                _events.emit(DetailsEvent.Message(result.exceptionOrNull()?.message ?: "Recheck not supported by aria2c"))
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
            _events.emit(DetailsEvent.Message(if (kbps <= 0) "Speed limit removed" else "Limit set to $kbps KB/s"))
        }
    }

    fun applyTorrentFileSelection(id: String, selectedIndices: Set<Int>) {
        viewModelScope.launch {
            repository.updateTorrentFileSelection(id, selectedIndices)
            refreshDetails(id)
            _events.emit(DetailsEvent.Message("File selection updated"))
        }
    }

    fun removeTask(task: DownloadTask, deleteFiles: Boolean, allowUndo: Boolean = !deleteFiles) {
        viewModelScope.launch {
            repository.removeTask(task.id, deleteFiles)
            if (_uiState.value.activeDetailId == task.id) {
                closeDetails()
            }
            if (allowUndo) {
                _events.emit(DetailsEvent.RemovedWithUndo(task, "Removed ${task.fileName}"))
            } else {
                _events.emit(DetailsEvent.Message(if (deleteFiles) "Deleted ${task.fileName}" else "Removed ${task.fileName}"))
            }
        }
    }

    class Factory(
        private val context: Context,
        private val repository: DownloadRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DetailsViewModel(context.applicationContext, repository) as T
        }
    }
}
