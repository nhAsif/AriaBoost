package com.ariaboost.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import com.ariaboost.app.common.ui.AriaBoostTheme
import com.ariaboost.app.component.settings.ThemeMode
import com.ariaboost.app.di.ViewModelModule
import com.ariaboost.app.intent.IncomingIntentParser
import com.ariaboost.app.feature.details.DetailsViewModel
import com.ariaboost.app.feature.downloads.DownloadsViewModel
import com.ariaboost.app.feature.grabber.GrabberViewModel
import com.ariaboost.app.feature.onboarding.OnboardingViewModel
import com.ariaboost.app.feature.settings.SettingsViewModel
import com.ariaboost.app.navigation.AriaBoostRoot

class MainActivity : ComponentActivity() {
    private lateinit var app: AriaBoostApp
    private lateinit var onboardingViewModel: OnboardingViewModel
    private lateinit var downloadsViewModel: DownloadsViewModel
    private lateinit var detailsViewModel: DetailsViewModel
    private lateinit var settingsViewModel: SettingsViewModel
    private lateinit var grabberViewModel: GrabberViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app = application as AriaBoostApp

        val vmModule = ViewModelModule(this, app.container)
        onboardingViewModel = ViewModelProvider(this, vmModule.onboardingFactory())[OnboardingViewModel::class.java]
        downloadsViewModel = ViewModelProvider(this, vmModule.downloadsFactory())[DownloadsViewModel::class.java]
        detailsViewModel = ViewModelProvider(this, vmModule.detailsFactory())[DetailsViewModel::class.java]
        settingsViewModel = ViewModelProvider(this, vmModule.settingsFactory())[SettingsViewModel::class.java]
        grabberViewModel = ViewModelProvider(this, vmModule.grabberFactory())[GrabberViewModel::class.java]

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
                    grabberViewModel = grabberViewModel,
                    scheduleConfigFlow = app.container.scheduleConfigDao.observeConfig(),
                    onSaveScheduleConfig = { cfg -> app.container.saveScheduleConfig(cfg) },
                    onEnqueueBatch = { config, template ->
                        app.container.enqueueBatch(config, template)
                    },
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
        downloadsViewModel.checkClipboardIfEnabled()
    }

    override fun onStop() {
        app.isActivityVisible = false
        app.repository.setUiVisible(false)
        super.onStop()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val data = intent.data
        if (intent.action == Intent.ACTION_VIEW &&
            data != null &&
            (data.scheme.equals("content", ignoreCase = true) || data.scheme.equals("file", ignoreCase = true))
        ) {
            downloadsViewModel.openAddFromUri(data)
            return
        }
        val parsed = IncomingIntentParser.parseIntent(intent)
        if (parsed.isEmpty()) return
        parsed.forEach { item ->
            downloadsViewModel.handleIncomingLink(
                rawLink = item.url,
                fileNameOverride = item.fileName,
                saveDirOverride = item.saveDir,
                headersOverride = item.headers,
                refererOverride = item.referer,
            )
        }
    }
}
