package app.ariaboost

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import app.ariaboost.common.ui.AriaBoostTheme
import app.ariaboost.component.settings.ThemeMode
import app.ariaboost.di.ViewModelModule
import app.ariaboost.feature.details.DetailsViewModel
import app.ariaboost.feature.downloads.DownloadsViewModel
import app.ariaboost.feature.onboarding.OnboardingViewModel
import app.ariaboost.feature.settings.SettingsViewModel
import app.ariaboost.navigation.AriaBoostRoot

class MainActivity : ComponentActivity() {
    private lateinit var app: AriaBoostApp
    private lateinit var onboardingViewModel: OnboardingViewModel
    private lateinit var downloadsViewModel: DownloadsViewModel
    private lateinit var detailsViewModel: DetailsViewModel
    private lateinit var settingsViewModel: SettingsViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app = application as AriaBoostApp

        val vmModule = ViewModelModule(this, app.container)
        onboardingViewModel = ViewModelProvider(this, vmModule.onboardingFactory())[OnboardingViewModel::class.java]
        downloadsViewModel = ViewModelProvider(this, vmModule.downloadsFactory())[DownloadsViewModel::class.java]
        detailsViewModel = ViewModelProvider(this, vmModule.detailsFactory())[DetailsViewModel::class.java]
        settingsViewModel = ViewModelProvider(this, vmModule.settingsFactory())[SettingsViewModel::class.java]

        handleIncomingIntent(intent)

        setContent {
            val settings by settingsViewModel.settings.collectAsState()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            AriaBoostTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
                AriaBoostRoot(
                    onboardingViewModel = onboardingViewModel,
                    downloadsViewModel = downloadsViewModel,
                    detailsViewModel = detailsViewModel,
                    settingsViewModel = settingsViewModel,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        app.isActivityVisible = true
        app.repository.setUiVisible(true)
    }

    override fun onStop() {
        app.isActivityVisible = false
        app.repository.setUiVisible(false)
        super.onStop()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_SEND -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    val firstUrl = text.split(Regex("\\s+")).firstOrNull {
                        it.startsWith("http://", true) ||
                            it.startsWith("https://", true) ||
                            it.startsWith("ftp://", true) ||
                            it.startsWith("sftp://", true) ||
                            it.startsWith("magnet:", true)
                    } ?: text
                    downloadsViewModel.handleIncomingLink(firstUrl)
                }
            }
            Intent.ACTION_VIEW -> {
                val data = intent.data ?: return
                if (data.scheme.equals("content", ignoreCase = true) ||
                    data.scheme.equals("file", ignoreCase = true)
                ) {
                    downloadsViewModel.openAddFromUri(data)
                } else {
                    downloadsViewModel.handleIncomingLink(data.toString())
                }
            }
        }
    }
}
