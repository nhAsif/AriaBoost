package com.ariaboost.app.di

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import com.ariaboost.app.feature.browser.BrowserViewModel
import com.ariaboost.app.feature.details.DetailsViewModel
import com.ariaboost.app.feature.downloads.DownloadsViewModel
import com.ariaboost.app.feature.grabber.GrabberViewModel
import com.ariaboost.app.feature.onboarding.OnboardingViewModel
import com.ariaboost.app.feature.settings.SettingsViewModel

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

    fun grabberFactory(): ViewModelProvider.Factory =
        GrabberViewModel.Factory(container.repository, container.cloudAuthStore)

    fun browserFactory(): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
            return BrowserViewModel(
                context = context.applicationContext,
                settingsStore = container.settingsStore,
                isIncognito = false,
            ) as T
        }
    }
}
