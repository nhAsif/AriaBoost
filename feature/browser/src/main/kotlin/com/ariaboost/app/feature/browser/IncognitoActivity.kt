package com.ariaboost.app.feature.browser

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.ariaboost.app.component.settings.SettingsDataStore
import com.ariaboost.app.component.settings.ThemeMode
import com.ariaboost.app.core.design.AriaBoostTheme

/**
 * Isolated Incognito browser activity running in its own task affinity.
 * Tabs are strictly in-memory and never written to browser.db.
 */
class IncognitoActivity : ComponentActivity() {
    private lateinit var viewModel: BrowserViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsStore = SettingsDataStore(applicationContext)
        viewModel = BrowserViewModel(
            context = applicationContext,
            settingsStore = settingsStore,
            isIncognito = true,
        )
        val initialUrl = intent?.dataString ?: intent?.getStringExtra(Intent.EXTRA_TEXT)

        setContent {
            val settings by viewModel.settings.collectAsState()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            AriaBoostTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
                BrowserScreen(
                    viewModel = viewModel,
                    initialUrl = initialUrl,
                    onReturnToDownloads = { finish() },
                    onExitBrowser = { finishAndRemoveTask() },
                    onOpenIncognitoWindow = { url ->
                        startActivity(
                            Intent(this, IncognitoActivity::class.java).apply {
                                if (!url.isNullOrBlank()) data = android.net.Uri.parse(url)
                            },
                        )
                    },
                )
            }
        }
    }

    override fun onDestroy() {
        viewModel.webViewPool.destroyAll()
        super.onDestroy()
    }
}
