package app.ariaboost

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.window.core.layout.WindowSizeClass
import app.ariaboost.core.data.DownloadErrorAction
import app.ariaboost.core.data.DownloadKind
import app.ariaboost.core.data.ThemeMode
import app.ariaboost.core.design.AriaBoostTheme
import app.ariaboost.ui.AddDownloadSheet
import app.ariaboost.ui.AddSheetSeed
import app.ariaboost.ui.DetailsScreen
import app.ariaboost.ui.DownloadsScreen
import app.ariaboost.ui.LicensesDialog
import app.ariaboost.ui.MainViewModel
import app.ariaboost.ui.OnboardingScreen
import app.ariaboost.ui.SettingsScreen
import app.ariaboost.ui.UiEvent

class MainActivity : ComponentActivity() {
    private lateinit var viewModel: MainViewModel
    private lateinit var app: AriaBoostApp

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app = application as AriaBoostApp
        viewModel = ViewModelProvider(
            this,
            MainViewModel.Factory(this, app.repository),
        )[MainViewModel::class.java]

        handleIncomingIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            AriaBoostTheme(darkTheme = darkTheme, dynamicColor = settings.dynamicColor) {
                AriaBoostRoot(viewModel = viewModel)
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
                    viewModel.handleIncomingLink(firstUrl)
                }
            }
            Intent.ACTION_VIEW -> {
                val data = intent.data ?: return
                if (data.scheme.equals("content", ignoreCase = true) ||
                    data.scheme.equals("file", ignoreCase = true)
                ) {
                    viewModel.openAddFromUri(data)
                } else {
                    viewModel.handleIncomingLink(data.toString())
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
private fun AriaBoostRoot(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val hasLoaded by viewModel.hasLoaded.collectAsState()
    val allTasks by viewModel.allTasks.collectAsState()
    val filteredTasks by viewModel.filteredTasks.collectAsState()
    val engineState by viewModel.engineState.collectAsState()
    val globalStat by viewModel.globalStat.collectAsState()
    val speedHistory by viewModel.speedHistory.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current

    val torrentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) viewModel.openAddFromUri(uri)
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            viewModel.updateSettings { it.copy(defaultSafTreeUri = uri.toString()) }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.clearNotificationPromptFlag()
    }

    val localNetworkPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        viewModel.clearLocalNetworkPrompt(proceed = granted)
    }

    LaunchedEffect(uiState.requestNotificationPermission) {
        if (uiState.requestNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Message -> {
                    snackbarHostState.showSnackbar(event.text)
                }
                is UiEvent.RemovedWithUndo -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoRemove(event.task)
                    }
                }
            }
        }
    }

    val adaptiveInfo = currentWindowAdaptiveInfoV2()
    val useTwoPane = adaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND,
    )

    val activeTask = uiState.activeDetailId?.let { id -> allTasks.firstOrNull { it.id == id } }
    val folderLabel = viewModel.defaultFolderDisplay(settings.defaultSafTreeUri)

    if (!settings.onboardingCompleted) {
        OnboardingScreen(
            folderLabel = folderLabel,
            onPickFolder = { folderPickerLauncher.launch(null) },
            onContinue = viewModel::completeOnboarding,
        )
        return
    }

    BackHandler(
        enabled = uiState.showSettings || uiState.activeDetailId != null || uiState.selectedIds.isNotEmpty(),
    ) {
        when {
            uiState.showSettings -> viewModel.closeSettings()
            uiState.selectedIds.isNotEmpty() -> viewModel.clearSelection()
            uiState.activeDetailId != null -> viewModel.closeDetails()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { outerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding),
        ) {
            if (uiState.showSettings) {
                SettingsScreen(
                    settings = settings,
                    engineState = engineState,
                    folderLabel = folderLabel,
                    freeSpaceLabel = viewModel.freeSpaceDisplay(),
                    onBack = viewModel::closeSettings,
                    onPickDefaultFolder = { folderPickerLauncher.launch(null) },
                    onResetDefaultFolder = { viewModel.updateSettings { it.copy(defaultSafTreeUri = null) } },
                    onUpdateSettings = viewModel::updateSettings,
                    onOpenLicenses = viewModel::openLicenses,
                )
            } else if (!useTwoPane && activeTask != null) {
                DetailsScreen(
                    task = activeTask,
                    files = uiState.detailFiles,
                    peers = uiState.detailPeers,
                    logs = uiState.detailLogs,
                    speedSamples = speedHistory[activeTask.id].orEmpty(),
                    showBackButton = true,
                    onBack = viewModel::closeDetails,
                    onPause = { viewModel.pauseTask(activeTask.id) },
                    onResume = { viewModel.resumeTask(activeTask.id) },
                    onRetry = { viewModel.retryTask(activeTask.id) },
                    onMoveUp = { viewModel.reorderQueue(activeTask.id, -1) },
                    onMoveDown = { viewModel.reorderQueue(activeTask.id, 1) },
                    onUpdateSpeedLimit = { kbps -> viewModel.updateTaskSpeedLimit(activeTask.id, kbps) },
                    onApplyTorrentFiles = { indices -> viewModel.applyTorrentFileSelection(activeTask.id, indices) },
                    onRemove = { deleteFiles -> viewModel.removeTask(activeTask, deleteFiles) },
                    onRefresh = { viewModel.refreshDetails(activeTask.id) },
                )
            } else {
                Row(modifier = Modifier.fillMaxSize()) {
                    DownloadsScreen(
                        tasks = filteredTasks,
                        totalTaskCount = allTasks.size,
                        hasLoaded = hasLoaded,
                        uiState = uiState,
                        engineState = engineState,
                        globalStat = globalStat,
                        onFilterChange = viewModel::setFilterTab,
                        onCategoryChange = viewModel::setCategory,
                        onSortChange = viewModel::setSortOrder,
                        onSearchActiveChange = viewModel::setSearchActive,
                        onSearchQueryChange = viewModel::setSearchQuery,
                        onClearFilters = viewModel::clearFilters,
                        onTaskClick = { task ->
                            if (uiState.selectedIds.isNotEmpty()) {
                                viewModel.toggleSelection(task.id)
                            } else {
                                viewModel.openDetails(task.id)
                            }
                        },
                        onTaskLongClick = { task -> viewModel.toggleSelection(task.id) },
                        onPause = { viewModel.pauseTask(it.id) },
                        onResume = { viewModel.resumeTask(it.id) },
                        onErrorAction = { task, action ->
                            when (action) {
                                DownloadErrorAction.Retry -> viewModel.retryTask(task.id)
                                DownloadErrorAction.EditUrl -> viewModel.openAddSheet(
                                    AddSheetSeed(
                                        url = task.url,
                                        fileName = task.fileName,
                                        kind = task.kind,
                                        isRetryEditForId = task.id,
                                    ),
                                )
                                DownloadErrorAction.FreeSpace -> viewModel.openSettings()
                            }
                        },
                        onSwipeRemove = { task -> viewModel.removeTask(task, deleteFiles = false, allowUndo = true) },
                        onOpenAddUrl = { viewModel.openAddSheet(AddSheetSeed(kind = DownloadKind.URI)) },
                        onOpenAddMagnet = { viewModel.openAddSheet(AddSheetSeed(kind = DownloadKind.MAGNET)) },
                        onPickTorrentFile = {
                            torrentPickerLauncher.launch(
                                arrayOf(
                                    "application/x-bittorrent",
                                    "application/metalink4+xml",
                                    "application/metalink+xml",
                                    "*/*",
                                ),
                            )
                        },
                        onOpenSettings = viewModel::openSettings,
                        onRetryEngine = viewModel::retryEngineStart,
                        onPauseSelected = viewModel::pauseSelected,
                        onResumeSelected = viewModel::resumeSelected,
                        onSelectAll = viewModel::selectAllVisible,
                        onDeleteSelected = { viewModel.removeSelected(deleteFiles = false) },
                        onClearSelection = viewModel::clearSelection,
                        modifier = if (useTwoPane) Modifier.weight(0.46f) else Modifier.fillMaxSize(),
                    )

                    if (useTwoPane) {
                        VerticalDivider(modifier = Modifier.fillMaxHeight().width(1.dp))
                        Box(modifier = Modifier.weight(0.54f).fillMaxHeight()) {
                            if (activeTask != null) {
                                DetailsScreen(
                                    task = activeTask,
                                    files = uiState.detailFiles,
                                    peers = uiState.detailPeers,
                                    logs = uiState.detailLogs,
                                    speedSamples = speedHistory[activeTask.id].orEmpty(),
                                    showBackButton = false,
                                    onBack = viewModel::closeDetails,
                                    onPause = { viewModel.pauseTask(activeTask.id) },
                                    onResume = { viewModel.resumeTask(activeTask.id) },
                                    onRetry = { viewModel.retryTask(activeTask.id) },
                                    onMoveUp = { viewModel.reorderQueue(activeTask.id, -1) },
                                    onMoveDown = { viewModel.reorderQueue(activeTask.id, 1) },
                                    onUpdateSpeedLimit = { kbps -> viewModel.updateTaskSpeedLimit(activeTask.id, kbps) },
                                    onApplyTorrentFiles = { indices -> viewModel.applyTorrentFileSelection(activeTask.id, indices) },
                                    onRemove = { deleteFiles -> viewModel.removeTask(activeTask, deleteFiles) },
                                    onRefresh = { viewModel.refreshDetails(activeTask.id) },
                                )
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(
                                        "Select a download to inspect progress, files, peers, and log output.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    uiState.addSheetSeed?.let { seed ->
        AddDownloadSheet(
            seed = seed,
            defaultConnections = settings.defaultConnections,
            defaultFolderLabel = folderLabel,
            defaultSafUri = settings.defaultSafTreeUri,
            onPickFolder = { folderPickerLauncher.launch(null) },
            onDismiss = viewModel::closeAddSheet,
            onSubmit = { req -> viewModel.submitDownload(req) },
        )
    }

    if (uiState.requestLocalNetworkForRequest != null) {
        AlertDialog(
            onDismissRequest = { viewModel.clearLocalNetworkPrompt(proceed = false) },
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
                TextButton(onClick = { viewModel.clearLocalNetworkPrompt(proceed = false) }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (uiState.showLicenses) {
        LicensesDialog(onDismiss = viewModel::closeLicenses)
    }
}
