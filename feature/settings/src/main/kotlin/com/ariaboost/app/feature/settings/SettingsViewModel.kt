package com.ariaboost.app.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.DomainPartLimitEntity
import com.ariaboost.app.component.downloads.SavedHttpCredentialEntity
import com.ariaboost.app.component.downloads.WebsiteDownloadLimitEntity
import com.ariaboost.app.component.engine.EngineState
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.system.StorageHelper
import com.ariaboost.app.integration.downloadengine.DownloadRepository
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
    val domainPartLimits: StateFlow<List<DomainPartLimitEntity>> = repository.domainPartLimits
    val websiteDownloadLimits: StateFlow<List<WebsiteDownloadLimitEntity>> = repository.websiteDownloadLimits
    val savedHttpCredentials: StateFlow<List<SavedHttpCredentialEntity>> = repository.savedHttpCredentials

    fun upsertDomainPartLimit(domain: String, maxParts: Int) {
        viewModelScope.launch { repository.upsertDomainPartLimit(domain, maxParts) }
    }

    fun importDomainPartLimits(items: List<DomainPartLimitEntity>) {
        viewModelScope.launch { repository.upsertAllDomainPartLimits(items) }
    }

    fun deleteDomainPartLimit(domain: String) {
        viewModelScope.launch { repository.deleteDomainPartLimit(domain) }
    }

    fun clearDomainPartLimits() {
        viewModelScope.launch { repository.deleteAllDomainPartLimits() }
    }

    fun upsertWebsiteLimit(domain: String, maxConcurrent: Int) {
        viewModelScope.launch { repository.upsertWebsiteDownloadLimit(domain, maxConcurrent) }
    }

    fun importWebsiteLimits(items: List<WebsiteDownloadLimitEntity>) {
        viewModelScope.launch { repository.upsertAllWebsiteDownloadLimits(items) }
    }

    fun deleteWebsiteLimit(domain: String) {
        viewModelScope.launch { repository.deleteWebsiteDownloadLimit(domain) }
    }

    fun clearWebsiteLimits() {
        viewModelScope.launch { repository.deleteAllWebsiteDownloadLimits() }
    }

    fun upsertSavedCredential(entity: SavedHttpCredentialEntity) {
        viewModelScope.launch { repository.upsertSavedCredential(entity) }
    }

    fun deleteSavedCredential(id: String) {
        viewModelScope.launch { repository.deleteSavedCredential(id) }
    }

    fun clearSavedCredentials() {
        viewModelScope.launch { repository.deleteAllSavedCredentials() }
    }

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
