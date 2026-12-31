package app.ariaboost.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.ariaboost.common.utils.DownloadUtils
import app.ariaboost.component.engine.EngineState
import app.ariaboost.component.settings.AppSettings
import app.ariaboost.component.system.StorageHelper
import app.ariaboost.integration.downloadengine.DownloadRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SettingsUiState(
    val showLicenses: Boolean = false,
)

class SettingsViewModel(
    private val appContext: Context,
    private val repository: DownloadRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = repository.settings
    val engineState: StateFlow<EngineState> = repository.engineState

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            repository.settingsStore.update(transform)
            repository.applyGlobalOptions(transform(settings.value))
        }
    }

    fun openLicenses() {
        _uiState.value = _uiState.value.copy(showLicenses = true)
    }

    fun closeLicenses() {
        _uiState.value = _uiState.value.copy(showLicenses = false)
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
            return SettingsViewModel(context.applicationContext, repository) as T
        }
    }
}
