package app.ariaboost.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.ariaboost.component.settings.SettingsDataStore
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val settingsStore: SettingsDataStore,
) : ViewModel() {

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsStore.update { it.copy(onboardingCompleted = true) }
        }
    }

    class Factory(
        private val settingsStore: SettingsDataStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OnboardingViewModel(settingsStore) as T
        }
    }
}
