package com.ariaboost.app

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import com.ariaboost.app.common.ui.AriaBoostTheme
import com.ariaboost.app.component.settings.ThemeMode
import com.ariaboost.app.di.ViewModelModule
import com.ariaboost.app.intent.IncomingIntentParser
import com.ariaboost.app.feature.browser.BrowserViewModel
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
    private lateinit var browserViewModel: BrowserViewModel
    private var launchBrowserOnStart: Boolean = false
    private var launchSettingsOnStart: Boolean = false
    private var initialBrowserUrl: String? = null
    private val exitAppReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            if (intent?.action == ACTION_EXIT_APP) {
                finishAffinity()
            }
        }
    }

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
        browserViewModel = ViewModelProvider(this, vmModule.browserFactory())[BrowserViewModel::class.java]

        handleIncomingIntent(intent)
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            exitAppReceiver,
            android.content.IntentFilter(ACTION_EXIT_APP),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )

        setContent {
            val settings by settingsViewModel.settings.collectAsState()
            LaunchedEffect(settings.keepScreenOn) {
                if (settings.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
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
                    browserViewModel = browserViewModel,
                    initialShowBrowser = launchBrowserOnStart,
                    initialShowSettings = launchSettingsOnStart,
                    initialBrowserUrl = initialBrowserUrl,
                    onToggleNormalLauncher = { enabled ->
                        setAliasEnabled(".NormalBrowserLauncherAlias", enabled)
                    },
                    onToggleIncognitoLauncher = { enabled ->
                        setAliasEnabled(".IncognitoBrowserLauncherAlias", enabled)
                    },
                    onToggleBrowserUrlHandler = { enabled ->
                        setAliasEnabled(".BrowserUrlHandlerAlias", enabled)
                    },
                    scheduleConfigFlow = app.container.scheduleConfigDao.observeConfig(),
                    onSaveScheduleConfig = { cfg -> app.container.saveScheduleConfig(cfg) },
                    onEnqueueBatch = { config, template ->
                        app.container.enqueueBatch(config, template)
                    },
                    sdkAppsFlow = app.container.sdkAccessStore.records,
                    onSdkToggleAppEnabled = { pkg, enabled ->
                        app.container.sdkAccessStore.setAppEnabled(pkg, enabled)
                    },
                    onSdkTogglePermission = { pkg, perm, granted ->
                        app.container.sdkAccessStore.setPermission(pkg, perm, granted)
                    },
                    onSdkRemoveApp = { pkg ->
                        app.container.sdkAccessStore.removeRecord(pkg)
                    },
                    onSdkReauthorizeApp = { pkg ->
                        val sha = app.container.sdkAccessStore.computeSigningSha256(pkg)
                        if (sha.isNotBlank()) app.container.sdkAccessStore.reauthorizeSignature(pkg, sha)
                    },
                    onOpenTileSettings = {
                        startActivity(Intent(this@MainActivity, com.ariaboost.app.tiles.TileSettingsActivity::class.java))
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
        androidx.core.content.ContextCompat.registerReceiver(
            this,
            exitAppReceiver,
            android.content.IntentFilter(ACTION_EXIT_APP),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    override fun onStart() {
        super.onStart()
        app.isActivityVisible = true
        app.repository.setUiVisible(true)
        if (app.repository.tasks.value.any { it.isInProgress }) {
            com.ariaboost.app.component.system.EngineHostCoordinator.startHost(this, isAppVisible = true)
        }
        downloadsViewModel.checkClipboardIfEnabled()
    }

    override fun onStop() {
        app.isActivityVisible = false
        app.repository.setUiVisible(false)
        super.onStop()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(exitAppReceiver) }
        super.onDestroy()
    }

    private fun setAliasEnabled(aliasSuffix: String, enabled: Boolean) {
        val component = ComponentName(packageName, "$packageName$aliasSuffix")
        val state = if (enabled) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        packageManager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            ACTION_OPEN_SETTINGS -> {
                launchSettingsOnStart = true
                return
            }
            ACTION_OPEN_BROWSER -> {
                launchBrowserOnStart = true
                if (!intent.dataString.isNullOrBlank()) {
                    initialBrowserUrl = intent.dataString
                }
                return
            }
            ACTION_NEW_TAB -> {
                launchBrowserOnStart = true
                initialBrowserUrl = "about:blank"
                return
            }
        }
        val componentClass = intent.component?.className.orEmpty()
        if (componentClass.endsWith(".NormalBrowserLauncherAlias")) {
            launchBrowserOnStart = true
            return
        }
        if (componentClass.endsWith(".BrowserUrlHandlerAlias")) {
            launchBrowserOnStart = true
            initialBrowserUrl = intent.dataString
            return
        }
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

    companion object {
        const val ACTION_OPEN_SETTINGS = "com.ariaboost.app.action.OPEN_SETTINGS"
        const val ACTION_OPEN_BROWSER = "com.ariaboost.app.action.OPEN_BROWSER"
        const val ACTION_NEW_TAB = "com.ariaboost.app.action.NEW_TAB"
        const val ACTION_NEW_INCOGNITO_TAB = "com.ariaboost.app.action.NEW_INCOGNITO_TAB"
        const val ACTION_EXIT_APP = "com.ariaboost.app.action.EXIT_APP_UI"
    }
}
