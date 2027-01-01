package com.ariaboost.app.navigation

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import com.ariaboost.app.common.ui.AriaBoostCornerRadius
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.feature.downloads.AddTorrentDialog
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import com.ariaboost.app.component.downloads.AddDownloadRequest
import com.ariaboost.app.component.downloads.DownloadErrorAction
import com.ariaboost.app.component.downloads.DownloadKind
import com.ariaboost.app.component.downloads.ScheduleConfigEntity
import com.ariaboost.app.component.extractors.BatchPatternConfig
import com.ariaboost.app.feature.browser.BrowserScreen
import com.ariaboost.app.feature.browser.BrowserViewModel
import com.ariaboost.app.feature.browser.IncognitoActivity
import com.ariaboost.app.feature.details.DetailsEvent
import com.ariaboost.app.feature.details.DetailsScreen
import com.ariaboost.app.feature.details.DetailsViewModel
import com.ariaboost.app.feature.downloads.AddDownloadSheet
import com.ariaboost.app.feature.downloads.AddSheetSeed
import com.ariaboost.app.feature.downloads.DownloadsEvent
import com.ariaboost.app.feature.downloads.DownloadsScreen
import com.ariaboost.app.feature.downloads.DownloadsViewModel
import com.ariaboost.app.feature.grabber.BatchDownloadSheet
import com.ariaboost.app.feature.grabber.CloudFolderPickerDialog
import com.ariaboost.app.feature.grabber.DropboxTokenDialog
import com.ariaboost.app.feature.grabber.GrabberDepthDialog
import com.ariaboost.app.feature.grabber.GrabberEvent
import com.ariaboost.app.feature.grabber.GrabberFilterDialog
import com.ariaboost.app.feature.grabber.GrabberScreen
import com.ariaboost.app.feature.grabber.GrabberViewModel
import com.ariaboost.app.feature.grabber.MegaLoginDialog
import com.ariaboost.app.feature.grabber.MultiPostDownloadDialog
import com.ariaboost.app.feature.onboarding.OnboardingScreen
import com.ariaboost.app.feature.onboarding.OnboardingViewModel
import com.ariaboost.app.feature.scheduler.SchedulerScreen
import com.ariaboost.app.feature.settings.LicensesDialog
import com.ariaboost.app.feature.settings.SettingsScreen
import com.ariaboost.app.feature.settings.SettingsViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun AriaBoostRoot(
    onboardingViewModel: OnboardingViewModel,
    downloadsViewModel: DownloadsViewModel,
    detailsViewModel: DetailsViewModel,
    settingsViewModel: SettingsViewModel,
    grabberViewModel: GrabberViewModel,
    browserViewModel: BrowserViewModel,
    initialShowBrowser: Boolean = false,
    initialShowSettings: Boolean = false,
    initialBrowserUrl: String? = null,
    onToggleNormalLauncher: (Boolean) -> Unit = {},
    onToggleIncognitoLauncher: (Boolean) -> Unit = {},
    onToggleBrowserUrlHandler: (Boolean) -> Unit = {},
    scheduleConfigFlow: Flow<ScheduleConfigEntity?> = emptyFlow(),
    onSaveScheduleConfig: suspend (ScheduleConfigEntity) -> Unit = {},
    onEnqueueBatch: suspend (BatchPatternConfig, AddDownloadRequest) -> Int = { _, _ -> 0 },
    sdkAppsFlow: Flow<List<com.ariaboost.app.component.sdk.SdkAppRecord>> = emptyFlow(),
    onSdkToggleAppEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onSdkTogglePermission: (String, com.ariaboost.app.component.sdk.SdkPermission, Boolean) -> Unit = { _, _, _ -> },
    onSdkRemoveApp: (String) -> Unit = {},
    onSdkReauthorizeApp: (String) -> Unit = {},
    onOpenTileSettings: () -> Unit = {},
) {
    val downloadsState by downloadsViewModel.uiState.collectAsState()
    val detailsState by detailsViewModel.uiState.collectAsState()
    val settingsState by settingsViewModel.uiState.collectAsState()
    val grabberState by grabberViewModel.uiState.collectAsState()
    val settings by settingsViewModel.settings.collectAsState()
    val hasLoaded by downloadsViewModel.hasLoaded.collectAsState()
    val allTasks by downloadsViewModel.allTasks.collectAsState()
    val filteredTasks by downloadsViewModel.filteredTasks.collectAsState()
    val engineState by downloadsViewModel.engineState.collectAsState()
    val globalStat by downloadsViewModel.globalStat.collectAsState()
    val speedHistory by detailsViewModel.speedHistory.collectAsState()

    var showSettings by rememberSaveable { mutableStateOf(initialShowSettings) }
    var showScheduler by rememberSaveable { mutableStateOf(false) }
    var showGrabber by rememberSaveable { mutableStateOf(false) }
    var showBrowser by rememberSaveable { mutableStateOf(initialShowBrowser) }
    var showBatchSheet by rememberSaveable { mutableStateOf(false) }
    val scheduleConfig by scheduleConfigFlow.collectAsState(initial = ScheduleConfigEntity())
    val sdkApps by sdkAppsFlow.collectAsState(initial = emptyList())
    val coroutineScope = rememberCoroutineScope()

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val torrentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) downloadsViewModel.openAddFromUri(uri)
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            settingsViewModel.updateSettings { it.copy(defaultSafTreeUri = uri.toString()) }
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        downloadsViewModel.clearNotificationPromptFlag()
    }

    val localNetworkPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        downloadsViewModel.clearLocalNetworkPrompt(proceed = granted)
    }

    LaunchedEffect(downloadsState.requestNotificationPermission) {
        if (downloadsState.requestNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(detailsState.activeDetailId) {
        downloadsViewModel.setActiveDetailId(detailsState.activeDetailId)
    }

    LaunchedEffect(Unit) {
        downloadsViewModel.events.collect { event ->
            when (event) {
                is DownloadsEvent.Message -> {
                    snackbarHostState.showSnackbar(event.text)
                }
                is DownloadsEvent.RemovedWithUndo -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        downloadsViewModel.undoRemove(event.task)
                    }
                }
                is DownloadsEvent.ShareText -> {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, event.title)
                        putExtra(Intent.EXTRA_TEXT, event.text)
                    }
                    runCatching { context.startActivity(Intent.createChooser(send, event.title)) }
                }
                is DownloadsEvent.OpenUrlInBrowser -> {
                    browserViewModel.openUrlInNewTab(event.url, select = true)
                    showBrowser = true
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        detailsViewModel.events.collect { event ->
            when (event) {
                is DetailsEvent.Message -> {
                    snackbarHostState.showSnackbar(event.text)
                }
                is DetailsEvent.RemovedWithUndo -> {
                    val result = snackbarHostState.showSnackbar(
                        message = event.message,
                        actionLabel = "Undo",
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        downloadsViewModel.undoRemove(event.task)
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        grabberViewModel.events.collect { event ->
            when (event) {
                is GrabberEvent.Message -> snackbarHostState.showSnackbar(event.text)
                is GrabberEvent.ExportText -> {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, event.title)
                        putExtra(Intent.EXTRA_TEXT, event.content)
                    }
                    runCatching { context.startActivity(Intent.createChooser(send, event.title)) }
                }
            }
        }
    }

    val adaptiveInfo = currentWindowAdaptiveInfoV2()
    val useTwoPane = adaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(
        WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND,
    )

    val activeTask = detailsState.activeDetailId?.let { id -> allTasks.firstOrNull { it.id == id } }
    val folderLabel = settingsViewModel.defaultFolderDisplay(settings.defaultSafTreeUri)

    if (!settings.onboardingCompleted) {
        OnboardingScreen(
            folderLabel = folderLabel,
            onPickFolder = { folderPickerLauncher.launch(null) },
            onContinue = onboardingViewModel::completeOnboarding,
        )
        return
    }

    BackHandler(
        enabled = showBrowser || showGrabber || showScheduler || showSettings || detailsState.activeDetailId != null || downloadsState.selectedIds.isNotEmpty(),
    ) {
        when {
            showBrowser -> showBrowser = false
            showGrabber -> showGrabber = false
            showScheduler -> showScheduler = false
            showSettings -> showSettings = false
            downloadsState.selectedIds.isNotEmpty() -> downloadsViewModel.clearSelection()
            detailsState.activeDetailId != null -> detailsViewModel.closeDetails()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = {
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
    ) { _ ->
        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            if (showBrowser) {
                BrowserScreen(
                    viewModel = browserViewModel,
                    initialUrl = initialBrowserUrl,
                    onReturnToDownloads = { showBrowser = false },
                    onExitBrowser = { showBrowser = false },
                    onDownloadRequested = { url, fileName, _, _, _, _ ->
                        downloadsViewModel.handleIncomingLink(
                            rawLink = url,
                            fileNameOverride = fileName.orEmpty(),
                        )
                        showBrowser = false
                    },
                    onOpenIncognitoWindow = { url ->
                        runCatching {
                            context.startActivity(
                                Intent(context, IncognitoActivity::class.java).apply {
                                    if (!url.isNullOrBlank()) data = Uri.parse(url)
                                },
                            )
                        }
                    },
                    onToggleNormalLauncher = onToggleNormalLauncher,
                    onToggleIncognitoLauncher = onToggleIncognitoLauncher,
                    onToggleBrowserUrlHandler = onToggleBrowserUrlHandler,
                )
            } else if (showGrabber) {
                GrabberScreen(
                    state = grabberState,
                    onBack = { showGrabber = false },
                    onUrlChange = grabberViewModel::setUrlInput,
                    onStartCrawl = { grabberViewModel.startCrawl() },
                    onStopCrawl = grabberViewModel::stopCrawl,
                    onSearchChange = grabberViewModel::updateSearchQuery,
                    onSortChange = grabberViewModel::updateSort,
                    onToggleSkipUrls = grabberViewModel::toggleSkipExistingUrls,
                    onToggleSkipFiles = grabberViewModel::toggleSkipExistingFiles,
                    onToggleItem = grabberViewModel::toggleItemSelection,
                    onSelectAll = grabberViewModel::setAllVisibleSelected,
                    onQueueSelected = grabberViewModel::queueSelectedItems,
                    onExportText = grabberViewModel::exportLinksAsText,
                    onExportJson = grabberViewModel::exportLinksAsJson,
                    onOpenDepthDialog = { grabberViewModel.setShowDepthDialog(true) },
                    onOpenFilterDialog = { grabberViewModel.setShowFilterDialog(true) },
                    onOpenDropboxToken = { grabberViewModel.setShowDropboxTokenDialog(true) },
                    onOpenMegaLogin = { grabberViewModel.setShowMegaLoginDialog(true) },
                )
            } else if (showScheduler) {
                SchedulerScreen(
                    config = scheduleConfig ?: ScheduleConfigEntity(),
                    settings = settings,
                    scheduledCount = allTasks.count { it.isScheduled },
                    onBack = { showScheduler = false },
                    onSaveConfig = { updated ->
                        coroutineScope.launch { onSaveScheduleConfig(updated) }
                    },
                    onUpdateSettings = settingsViewModel::updateSettings,
                )
            } else if (showSettings) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SettingsScreen(
                        settings = settings,
                        engineState = engineState,
                        folderLabel = folderLabel,
                        freeSpaceLabel = settingsViewModel.freeSpaceDisplay(),
                        onBack = { showSettings = false },
                        onPickDefaultFolder = { folderPickerLauncher.launch(null) },
                        onResetDefaultFolder = { settingsViewModel.updateSettings { it.copy(defaultSafTreeUri = null) } },
                        onUpdateSettings = settingsViewModel::updateSettings,
                        onOpenLicenses = settingsViewModel::openLicenses,
                        onOpenScheduler = { showScheduler = true },
                        viewModel = settingsViewModel,
                        sdkApps = sdkApps,
                        onSdkToggleAppEnabled = onSdkToggleAppEnabled,
                        onSdkTogglePermission = onSdkTogglePermission,
                        onSdkRemoveApp = onSdkRemoveApp,
                        onSdkReauthorizeApp = onSdkReauthorizeApp,
                        onOpenTileSettings = onOpenTileSettings,
                    )
                    ExpressiveBottomNavBar(
                        current = "settings",
                        onSelectDownloads = {
                            showSettings = false
                            showGrabber = false
                            showBrowser = false
                        },
                        onSelectBrowser = {
                            showSettings = false
                            showGrabber = false
                            showBrowser = true
                        },
                        onSelectGrabber = {
                            showSettings = false
                            showBrowser = false
                            showGrabber = true
                        },
                        onSelectSettings = {
                            showSettings = true
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            } else if (!useTwoPane && activeTask != null) {
                DetailsScreen(
                    task = activeTask,
                    files = detailsState.files,
                    peers = detailsState.peers,
                    logs = detailsState.logs,
                    speedSamples = speedHistory[activeTask.id].orEmpty(),
                    showBackButton = true,
                    onBack = detailsViewModel::closeDetails,
                    onPause = { detailsViewModel.pauseTask(activeTask.id) },
                    onResume = { detailsViewModel.resumeTask(activeTask.id) },
                    onRetry = { detailsViewModel.retryTask(activeTask.id) },
                    onMoveUp = { detailsViewModel.reorderQueue(activeTask.id, -1) },
                    onMoveDown = { detailsViewModel.reorderQueue(activeTask.id, 1) },
                    onUpdateSpeedLimit = { kbps -> detailsViewModel.updateTaskSpeedLimit(activeTask.id, kbps) },
                    onApplyTorrentFiles = { indices -> detailsViewModel.applyTorrentFileSelection(activeTask.id, indices) },
                    trackers = detailsState.trackers,
                    torrentSnapshot = detailsState.torrentSnapshot,
                    showPeerInfo = settings.torrentShowPeerInfo,
                    defaultFolderView = settings.torrentDefaultFolderView,
                    sequentialDefault = settings.torrentSequentialDefault,
                    firstLastPiecesDefault = settings.torrentFirstLastPiecesDefault,
                    onUpdateTrackers = { raw -> detailsViewModel.updateTorrentTrackers(activeTask.id, raw) },
                    onForceReannounce = { detailsViewModel.forceReannounce(activeTask.id) },
                    onForceRecheck = { detailsViewModel.forceRecheck(activeTask.id) },
                    onRemove = { deleteFiles -> detailsViewModel.removeTask(activeTask, deleteFiles) },
                    onRefresh = { detailsViewModel.refreshDetails(activeTask.id) },
                )
            } else {
                Row(modifier = Modifier.fillMaxSize()) {
                    DownloadsScreen(
                        tasks = filteredTasks,
                        allTasks = allTasks,
                        totalTaskCount = allTasks.size,
                        hasLoaded = hasLoaded,
                        uiState = downloadsState,
                        engineState = engineState,
                        globalStat = globalStat,
                        settings = settings,
                        defaultDownloadDir = downloadsViewModel.defaultDownloadDir(),
                        onFilterChange = downloadsViewModel::setFilterTab,
                        onCategoryChange = downloadsViewModel::setCategory,
                        onTimeFilterChange = downloadsViewModel::setTimeFilter,
                        onSortChange = downloadsViewModel::setSortOrder,
                        onSearchActiveChange = downloadsViewModel::setSearchActive,
                        onSearchQueryChange = downloadsViewModel::setSearchQuery,
                        onClearFilters = downloadsViewModel::clearFilters,
                        onRefresh = downloadsViewModel::refreshQueue,
                        onTaskClick = { task ->
                            if (downloadsState.selectedIds.isNotEmpty()) {
                                downloadsViewModel.toggleSelection(task.id)
                            } else {
                                detailsViewModel.openDetails(task.id)
                            }
                        },
                        onTaskLongClick = { task -> downloadsViewModel.toggleSelection(task.id) },
                        onPause = { downloadsViewModel.pauseTask(it.id) },
                        onResume = { downloadsViewModel.resumeTask(it.id) },
                        onForceStart = { downloadsViewModel.forceStartTask(it.id) },
                        onErrorAction = { task, action ->
                            when (action) {
                                DownloadErrorAction.Retry -> downloadsViewModel.retryTask(task.id)
                                DownloadErrorAction.EditUrl -> downloadsViewModel.openAddSheet(
                                    AddSheetSeed(
                                        url = task.url,
                                        fileName = task.fileName,
                                        kind = task.kind,
                                        isRetryEditForId = task.id,
                                    ),
                                )
                                DownloadErrorAction.FreeSpace -> showSettings = true
                            }
                        },
                        onSwipeRemove = { task ->
                            downloadsViewModel.removeTask(task, deleteFiles = false, allowUndo = true)
                            if (detailsState.activeDetailId == task.id) {
                                detailsViewModel.closeDetails()
                            }
                        },
                        onOpenAddUrl = { downloadsViewModel.openAddSheet(AddSheetSeed(kind = DownloadKind.URI)) },
                        onOpenAddMagnet = { downloadsViewModel.openAddSheet(AddSheetSeed(kind = DownloadKind.MAGNET)) },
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
                        onOpenBatchDownload = { showBatchSheet = true },
                        onOpenGrabber = { showGrabber = true },
                        onOpenBrowser = { showBrowser = true },
                        onOpenSettings = { showSettings = true },
                        onRetryEngine = downloadsViewModel::retryEngineStart,
                        onPauseSelected = downloadsViewModel::pauseSelected,
                        onResumeSelected = downloadsViewModel::resumeSelected,
                        onSelectAll = downloadsViewModel::selectAllVisible,
                        onDeleteSelected = { downloadsViewModel.removeSelected(deleteFiles = false) },
                        onClearSelection = downloadsViewModel::clearSelection,
                        onStartAll = downloadsViewModel::startAll,
                        onPauseAll = downloadsViewModel::pauseAll,
                        onRemoveAll = downloadsViewModel::removeAll,
                        onRemoveAllFinished = downloadsViewModel::removeAllFinished,
                        onRemoveLeftoverPartFiles = downloadsViewModel::removeLeftoverPartFiles,
                        onExportLinks = downloadsViewModel::exportAllLinks,
                        onExportJson = downloadsViewModel::exportAllJson,
                        onExportSingle = downloadsViewModel::exportSingleTask,
                        onImportText = downloadsViewModel::importDownloadsFromText,
                        onShowStorageInfo = downloadsViewModel::setShowStorageInfo,
                        onShowProperties = downloadsViewModel::setPropertiesTask,
                        onShowRename = downloadsViewModel::setRenameTask,
                        onRenameConfirm = downloadsViewModel::renameTask,
                        onShowUpdateReferer = downloadsViewModel::setUpdateRefererTask,
                        onUpdateRefererConfirm = downloadsViewModel::updateReferer,
                        onShowRemoveConfirm = downloadsViewModel::setRemoveConfirmTask,
                        onRemoveConfirm = { task, deleteFiles ->
                            downloadsViewModel.removeTask(task, deleteFiles = deleteFiles)
                            if (detailsState.activeDetailId == task.id) {
                                detailsViewModel.closeDetails()
                            }
                        },
                        onEditSettings = { downloadsViewModel.openEditOptions(it, redownload = false) },
                        onRedownload = { downloadsViewModel.retryTask(it.id) },
                        onRedownloadWithOptions = { downloadsViewModel.openEditOptions(it, redownload = true) },
                        onMoveTask = downloadsViewModel::moveTask,
                        modifier = if (useTwoPane) Modifier.weight(0.46f) else Modifier.fillMaxSize(),
                    )

                    if (useTwoPane) {
                        VerticalDivider(modifier = Modifier.fillMaxHeight().width(1.dp))
                        Box(modifier = Modifier.weight(0.54f).fillMaxHeight()) {
                            if (activeTask != null) {
                                DetailsScreen(
                                    task = activeTask,
                                    files = detailsState.files,
                                    peers = detailsState.peers,
                                    logs = detailsState.logs,
                                    speedSamples = speedHistory[activeTask.id].orEmpty(),
                                    showBackButton = false,
                                    onBack = detailsViewModel::closeDetails,
                                    onPause = { detailsViewModel.pauseTask(activeTask.id) },
                                    onResume = { detailsViewModel.resumeTask(activeTask.id) },
                                    onRetry = { detailsViewModel.retryTask(activeTask.id) },
                                    onMoveUp = { detailsViewModel.reorderQueue(activeTask.id, -1) },
                                    onMoveDown = { detailsViewModel.reorderQueue(activeTask.id, 1) },
                                    onUpdateSpeedLimit = { kbps -> detailsViewModel.updateTaskSpeedLimit(activeTask.id, kbps) },
                                    onApplyTorrentFiles = { indices -> detailsViewModel.applyTorrentFileSelection(activeTask.id, indices) },
                                    trackers = detailsState.trackers,
                                    torrentSnapshot = detailsState.torrentSnapshot,
                                    showPeerInfo = settings.torrentShowPeerInfo,
                                    defaultFolderView = settings.torrentDefaultFolderView,
                                    sequentialDefault = settings.torrentSequentialDefault,
                                    firstLastPiecesDefault = settings.torrentFirstLastPiecesDefault,
                                    onUpdateTrackers = { raw -> detailsViewModel.updateTorrentTrackers(activeTask.id, raw) },
                                    onForceReannounce = { detailsViewModel.forceReannounce(activeTask.id) },
                                    onForceRecheck = { detailsViewModel.forceRecheck(activeTask.id) },
                                    onRemove = { deleteFiles -> detailsViewModel.removeTask(activeTask, deleteFiles) },
                                    onRefresh = { detailsViewModel.refreshDetails(activeTask.id) },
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

    downloadsState.addSheetSeed?.let { seed ->
        if (seed.kind == DownloadKind.MAGNET && seed.url.isBlank() && seed.isRetryEditForId == null && seed.isEditOptionsForId == null) {
            AddTorrentDialog(
                defaultConnections = settings.defaultConnections,
                defaultSafUri = settings.defaultSafTreeUri,
                onBrowseFile = {
                    torrentPickerLauncher.launch(
                        arrayOf(
                            "application/x-bittorrent",
                            "application/metalink4+xml",
                            "application/metalink+xml",
                            "*/*",
                        ),
                    )
                },
                onDismiss = downloadsViewModel::closeAddSheet,
                onSubmit = { req ->
                    downloadsViewModel.closeAddSheet()
                    downloadsViewModel.submitDownload(req)
                },
            )
        } else {
            AddDownloadSheet(
                seed = seed,
                defaultConnections = settings.defaultConnections,
                defaultFolderLabel = folderLabel,
                defaultSafUri = settings.defaultSafTreeUri,
                defaultAdvancedExpanded = settings.advancedOptionsDefaultOpen,
                onPickFolder = { folderPickerLauncher.launch(null) },
                onDismiss = downloadsViewModel::closeAddSheet,
                onSubmit = { req -> downloadsViewModel.submitDownload(req) },
            )
        }
    }

    if (downloadsState.requestLocalNetworkForRequest != null) {
        AlertDialog(
            onDismissRequest = { downloadsViewModel.clearLocalNetworkPrompt(proceed = false) },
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
                TextButton(onClick = { downloadsViewModel.clearLocalNetworkPrompt(proceed = false) }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (settingsState.showLicenses) {
        LicensesDialog(onDismiss = settingsViewModel::closeLicenses)
    }

    if (showBatchSheet) {
        BatchDownloadSheet(
            defaultConnections = settings.defaultConnections,
            defaultFolderLabel = folderLabel,
            defaultSafUri = settings.defaultSafTreeUri,
            onPickFolder = { folderPickerLauncher.launch(null) },
            onDismiss = { showBatchSheet = false },
            onSubmitBatch = { config, template ->
                showBatchSheet = false
                coroutineScope.launch {
                    val count = onEnqueueBatch(config, template)
                    snackbarHostState.showSnackbar("Queued $count batch download${if (count == 1) "" else "s"}.")
                }
            },
        )
    }

    if (grabberState.showDepthDialog) {
        GrabberDepthDialog(
            currentDepth = grabberState.maxDepth,
            currentThreads = grabberState.threadCount,
            onDismiss = { grabberViewModel.setShowDepthDialog(false) },
            onConfirm = grabberViewModel::setDepthAndThreads,
        )
    }

    if (grabberState.showFilterDialog) {
        GrabberFilterDialog(
            current = grabberState.filter,
            onDismiss = { grabberViewModel.setShowFilterDialog(false) },
            onApply = { updated ->
                grabberViewModel.updateFilter { updated }
                grabberViewModel.setShowFilterDialog(false)
            },
        )
    }

    if (grabberState.showDropboxTokenDialog) {
        DropboxTokenDialog(
            hasExistingToken = grabberState.hasDropboxToken,
            onDismiss = { grabberViewModel.setShowDropboxTokenDialog(false) },
            onSaveToken = grabberViewModel::saveDropboxToken,
        )
    }

    if (grabberState.showMegaLoginDialog) {
        MegaLoginDialog(
            hasExistingSession = grabberState.hasMegaSession,
            onDismiss = { grabberViewModel.setShowMegaLoginDialog(false) },
            onSaveSession = grabberViewModel::saveMegaSession,
        )
    }

    grabberState.cloudFolderDialog?.let { folder ->
        CloudFolderPickerDialog(
            folder = folder,
            onDismiss = grabberViewModel::dismissCloudFolderDialog,
            onConfirmEntries = grabberViewModel::queueCloudEntries,
        )
    }

    grabberState.socialItemsDialog?.let { socialItems ->
        MultiPostDownloadDialog(
            platformLabel = grabberState.socialTitle,
            items = socialItems,
            onDismiss = grabberViewModel::dismissSocialDialog,
            onConfirm = grabberViewModel::queueSocialItems,
        )
    }
}

@Composable
private fun ExpressiveBottomNavBar(
    current: String,
    onSelectDownloads: () -> Unit,
    onSelectBrowser: () -> Unit,
    onSelectGrabber: () -> Unit,
    onSelectSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BottomNavItem(
                    label = "Downloads",
                    iconRes = DesignR.drawable.ic_download,
                    selected = current == "downloads",
                    onClick = onSelectDownloads,
                    modifier = Modifier.weight(1f),
                )
                BottomNavItem(
                    label = "Browser",
                    iconRes = DesignR.drawable.ic_browser,
                    selected = current == "browser",
                    onClick = onSelectBrowser,
                    modifier = Modifier.weight(1f),
                )
                BottomNavItem(
                    label = "Grabber",
                    iconRes = DesignR.drawable.ic_bolt,
                    selected = current == "grabber",
                    onClick = onSelectGrabber,
                    modifier = Modifier.weight(1f),
                )
                BottomNavItem(
                    label = "Settings",
                    iconRes = DesignR.drawable.ic_settings,
                    selected = current == "settings",
                    onClick = onSelectSettings,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BottomNavItem(
    label: String,
    iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(AriaBoostCornerRadius.Md)
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .background(
                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    shape = AriaBoostCornerRadius.Full,
                )
                .padding(horizontal = 16.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            maxLines = 1,
        )
    }
}
