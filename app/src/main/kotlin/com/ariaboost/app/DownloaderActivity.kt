package com.ariaboost.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.ariaboost.app.common.ui.AriaBoostTheme
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.AddDownloadRequest
import com.ariaboost.app.component.downloads.CaptureCandidate
import com.ariaboost.app.component.downloads.CaptureDecision
import com.ariaboost.app.component.downloads.CaptureRuleConfig
import com.ariaboost.app.component.downloads.CaptureRules
import com.ariaboost.app.component.downloads.DownloadClassifiers
import com.ariaboost.app.component.downloads.DownloadKind
import com.ariaboost.app.component.settings.ThemeMode
import com.ariaboost.app.component.system.EngineHostCoordinator
import com.ariaboost.app.component.system.StorageHelper
import com.ariaboost.app.feature.downloads.AddDownloadSheet
import com.ariaboost.app.feature.downloads.AddSheetSeed
import com.ariaboost.app.intent.IncomingIntentParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Translucent overlay activity that handles external download intents directly on top of
 * the calling app (e.g. a browser), matching 1DM's Downloader activity behavior.
 */
class DownloaderActivity : ComponentActivity() {
    private lateinit var app: AriaBoostApp
    private val pendingSeeds = mutableStateListOf<AddSheetSeed>()
    private var pendingLocalNetworkRequest by mutableStateOf<AddDownloadRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app = application as AriaBoostApp

        setContent {
            val settings by app.repository.settings.collectAsState()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val folderPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree(),
            ) { uri: Uri? ->
                if (uri != null) {
                    runCatching {
                        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        contentResolver.takePersistableUriPermission(uri, flags)
                    }
                    app.appScope.launch {
                        app.repository.settingsStore.update { it.copy(defaultSafTreeUri = uri.toString()) }
                    }
                }
            }
            val localNetworkPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission(),
            ) { granted ->
                val pending = pendingLocalNetworkRequest
                pendingLocalNetworkRequest = null
                if (granted && pending != null) {
                    enqueueAndAdvance(pending, bypassLocalNetworkCheck = true)
                } else {
                    finishIfIdle()
                }
            }

            AriaBoostTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
                val activeSeed = pendingSeeds.firstOrNull()
                if (activeSeed != null) {
                    AddDownloadSheet(
                        seed = activeSeed,
                        defaultConnections = settings.defaultConnections,
                        defaultFolderLabel = StorageHelper.describeSafUri(this@DownloaderActivity, settings.defaultSafTreeUri),
                        defaultSafUri = settings.defaultSafTreeUri,
                        defaultAdvancedExpanded = settings.advancedOptionsDefaultOpen,
                        onPickFolder = { folderPickerLauncher.launch(null) },
                        onDismiss = {
                            if (pendingSeeds.isNotEmpty()) pendingSeeds.removeAt(0)
                            finishIfIdle()
                        },
                        onSubmit = { req ->
                            if (pendingSeeds.isNotEmpty()) pendingSeeds.removeAt(0)
                            enqueueAndAdvance(req)
                        },
                    )
                }

                if (pendingLocalNetworkRequest != null) {
                    AlertDialog(
                        onDismissRequest = {
                            pendingLocalNetworkRequest = null
                            finishIfIdle()
                        },
                        title = { Text("Allow local network access?") },
                        text = {
                            Text("This address points to your local network. Android requires local network permission before AriaBoost can connect to it.")
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    localNetworkPermissionLauncher.launch("android.permission.ACCESS_LOCAL_NETWORK")
                                },
                            ) { Text("Allow") }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    pendingLocalNetworkRequest = null
                                    finishIfIdle()
                                },
                            ) { Text("Cancel") }
                        },
                    )
                }
            }
        }

        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) {
            finishIfIdle()
            return
        }

        val data = intent.data
        if (intent.action == Intent.ACTION_VIEW &&
            data != null &&
            (data.scheme.equals("content", ignoreCase = true) || data.scheme.equals("file", ignoreCase = true))
        ) {
            loadFromUri(data)
            return
        }

        val parsed = IncomingIntentParser.parseIntent(intent)
        if (parsed.isEmpty()) {
            finishIfIdle()
            return
        }

        val s = app.repository.settings.value
        val config = CaptureRuleConfig(
            skipEditor = s.skipDownloadEditor,
            autoStartOnSkip = s.autoStartOnSkipEditor,
            showDialogWhenUnknownSize = s.showDialogWhenUnknownSize,
            showDialogWhenNotWifi = s.showDialogWhenNotWifi,
            showDialogWhenLargeFile = s.showDialogWhenLargeFile,
            largeFileThresholdBytes = s.largeFileThresholdMb * 1024L * 1024L,
            showDialogWhenPasswordProtected = s.showDialogWhenPasswordProtected,
            showDialogWhenTorrent = s.showDialogWhenTorrent,
            excludedExtensionsRaw = s.clipboardExcludedExtensions,
        )

        var autoEnqueued = false
        for (item in parsed) {
            val trimmed = item.url.trim()
            if (!DownloadUtils.isAllowedScheme(trimmed)) {
                if (!s.suppressCaptureToasts) {
                    showToast("Unsupported link scheme.")
                }
                continue
            }
            if (s.autoOpenHtmlPage && CaptureRules.isLikelyHtmlUrl(trimmed)) {
                startActivity(
                    Intent(this, MainActivity::class.java).apply {
                        action = MainActivity.ACTION_OPEN_BROWSER
                        this.data = Uri.parse(trimmed)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                )
                continue
            }
            val kind = DownloadClassifiers.detectKind(trimmed)
            val decision = CaptureRules.decide(CaptureCandidate(url = trimmed, kind = kind), config)
            val resolvedName = item.fileName.ifBlank { DownloadUtils.extractFilenameFromUrl(trimmed) }
            if (decision != CaptureDecision.SHOW_EDITOR) {
                autoEnqueued = true
                enqueueInBackground(
                    AddDownloadRequest(
                        url = trimmed,
                        fileName = resolvedName,
                        saveDir = item.saveDir,
                        headers = item.headers,
                        referer = item.referer,
                        kind = kind,
                        startPaused = decision == CaptureDecision.SKIP_AND_QUEUE_PAUSED,
                    ),
                )
            } else {
                pendingSeeds.add(
                    AddSheetSeed(
                        url = trimmed,
                        fileName = resolvedName,
                        kind = kind,
                        saveDir = item.saveDir,
                        referer = item.referer,
                    ),
                )
            }
        }

        if (pendingSeeds.isEmpty() && pendingLocalNetworkRequest == null) {
            if (!autoEnqueued && parsed.isNotEmpty()) {
                finishNoAnim()
            } else {
                finishNoAnim()
            }
        }
    }

    private fun loadFromUri(uri: Uri) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val mime = contentResolver.getType(uri).orEmpty()
                    val name = uri.lastPathSegment?.substringAfterLast('/').orEmpty()
                    val isMetalink = mime.contains("metalink") ||
                        name.endsWith(".metalink", true) ||
                        name.endsWith(".meta4", true)
                    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("Could not read selected file.")
                    require(bytes.size <= 16 * 1024 * 1024) { "File is too large to import." }
                    val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                    AddSheetSeed(
                        url = "",
                        fileName = DownloadUtils.sanitizeFilename(
                            name,
                            if (isMetalink) "download.metalink" else "download.torrent",
                        ),
                        kind = if (isMetalink) DownloadKind.METALINK else DownloadKind.TORRENT,
                        payloadBase64 = b64,
                    )
                }
            }
            result.onSuccess { seed ->
                pendingSeeds.add(seed)
            }.onFailure { err ->
                showToast(err.message ?: "Could not open file.")
                finishIfIdle()
            }
        }
    }

    private fun enqueueAndAdvance(request: AddDownloadRequest, bypassLocalNetworkCheck: Boolean = false) {
        if (!bypassLocalNetworkCheck &&
            Build.VERSION.SDK_INT >= 37 &&
            request.kind == DownloadKind.URI &&
            DownloadUtils.isLocalNetworkUrl(request.url)
        ) {
            pendingLocalNetworkRequest = request
            return
        }
        enqueueInBackground(request)
        finishIfIdle()
    }

    private fun enqueueInBackground(request: AddDownloadRequest) {
        val appContext = applicationContext
        if (!request.startPaused) {
            // Start foreground service while this translucent overlay activity is still in foreground.
            EngineHostCoordinator.startHost(appContext, isAppVisible = true)
        }
        app.appScope.launch {
            val result = app.repository.addDownload(request)
            withContext(Dispatchers.Main) {
                result.onSuccess {
                    if (!request.startPaused) {
                        EngineHostCoordinator.startHost(appContext, isAppVisible = true)
                    }
                    Toast.makeText(
                        appContext,
                        if (request.startPaused) "Added paused" else "Download added",
                        Toast.LENGTH_SHORT,
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(
                        appContext,
                        err.message ?: "Failed to add download.",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
    }

    private fun finishIfIdle() {
        if (pendingSeeds.isEmpty() && pendingLocalNetworkRequest == null) {
            finishNoAnim()
        }
    }

    @Suppress("DEPRECATION")
    private fun finishNoAnim() {
        finish()
        overridePendingTransition(0, 0)
    }
}
