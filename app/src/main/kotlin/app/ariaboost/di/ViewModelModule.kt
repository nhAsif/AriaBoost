package app.ariaboost.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import app.ariaboost.feature.details.DetailsViewModel
import app.ariaboost.feature.downloads.DownloadsViewModel
import app.ariaboost.feature.onboarding.OnboardingViewModel
import app.ariaboost.feature.settings.SettingsViewModel

class ViewModelModule(
    private val context: Context,
    private val container: AppContainer,
) {
    fun onboardingFactory(): ViewModelProvider.Factory =
        OnboardingViewModel.Factory(container.settingsStore)

    fun settingsFactory(): ViewModelProvider.Factory =
        SettingsViewModel.Factory(context, container.repository)

    fun detailsFactory(): ViewModelProvider.Factory =
        DetailsViewModel.Factory(context, container.repository)

    fun downloadsFactory(): ViewModelProvider.Factory =
        DownloadsViewModel.Factory(context, container.repository)
}
