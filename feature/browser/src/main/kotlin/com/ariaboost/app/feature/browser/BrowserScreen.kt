package com.ariaboost.app.feature.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ariaboost.app.common.ui.R as UiR
import com.ariaboost.app.component.browser.BrowserShortcut
import com.ariaboost.app.component.settings.BrowserDarkMode
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    initialUrl: String? = null,
    onReturnToDownloads: () -> Unit = {},
    onExitBrowser: () -> Unit = {},
    onDownloadRequested: (url: String, fileName: String?, mimeType: String?, userAgent: String?, contentDisposition: String?, skipEditor: Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onOpenIncognitoWindow: (String?) -> Unit = {},
    onToggleNormalLauncher: (Boolean) -> Unit = {},
    onToggleIncognitoLauncher: (Boolean) -> Unit = {},
    onToggleBrowserUrlHandler: (Boolean) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val isSystemDark = isSystemInDarkTheme()
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val configuration = LocalConfiguration.current
    val isTablet = configuration.screenWidthDp >= 600
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    // File chooser state for <input type="file" multiple>
    var pendingFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val fileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        pendingFileCallback?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
        pendingFileCallback = null
    }

    LaunchedEffect(initialUrl) {
        viewModel.initialize(initialUrl)
    }

    LaunchedEffect(state.isTabDrawerOpen) {
        if (state.isTabDrawerOpen) {
            if (drawerState.targetValue != DrawerValue.Open) {
                drawerState.open()
            }
        } else {
            focusManager.clearFocus()
            keyboardController?.hide()
            if (drawerState.targetValue != DrawerValue.Closed) {
                drawerState.close()
            }
        }
    }
    LaunchedEffect(drawerState) {
        snapshotFlow { drawerState.currentValue }
            .distinctUntilChanged()
            .collect { value ->
                val isOpen = value == DrawerValue.Open
                if (isOpen != state.isTabDrawerOpen) {
                    viewModel.setTabDrawerOpen(isOpen)
                }
            }
    }
    LaunchedEffect(state.isAddressBarFocused) {
        if (!state.isAddressBarFocused && !state.isTabDrawerOpen) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    LaunchedEffect(settings) {
        viewModel.applySettingsToActiveWebView(isSystemDark)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is BrowserEvent.Message -> snackbarHostState.showSnackbar(event.text)
                is BrowserEvent.TabClosedUndo -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Closed tab",
                        actionLabel = "Undo",
                        duration = if (event.token.durationMs > 5000) SnackbarDuration.Long else SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoCloseTab(event.token)
                    }
                }
                is BrowserEvent.CopyText -> {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText(event.label, event.text))
                }
                is BrowserEvent.ShareText -> {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, event.title)
                        putExtra(Intent.EXTRA_TEXT, event.text)
                    }
                    runCatching { context.startActivity(Intent.createChooser(send, event.title)) }
                }
                is BrowserEvent.DownloadRequested -> {
                    onDownloadRequested(
                        event.url,
                        event.suggestedFilename,
                        event.mimeType,
                        event.userAgent,
                        event.contentDisposition,
                        event.skipEditor,
                    )
                }
                is BrowserEvent.LaunchExternalApp -> {
                    val opened = launchFirstAvailablePackage(context, event.url, event.packages)
                    if (!opened) {
                        snackbarHostState.showSnackbar("No matching app installed for this link")
                    }
                }
                is BrowserEvent.PrintCurrentPage -> {
                    val activeId = state.activeTabId ?: return@collect
                    val wv = viewModel.webViewPool.getIfLive(activeId) ?: return@collect
                    printWebView(context, wv, event.title)
                }
                is BrowserEvent.SavePdfCurrentPage -> {
                    val activeId = state.activeTabId ?: return@collect
                    val wv = viewModel.webViewPool.getIfLive(activeId) ?: return@collect
                    printWebView(context, wv, event.fileName)
                }
                is BrowserEvent.OpenInIncognitoWindow -> onOpenIncognitoWindow(event.url)
                BrowserEvent.ReturnToDownloads -> onReturnToDownloads()
                BrowserEvent.ExitBrowser -> onExitBrowser()
            }
        }
    }

    // Sub-screens
    if (state.showBrowserSettings) {
        BrowserSettingsScreen(
            settings = settings,
            onUpdateSettings = viewModel::updateSettings,
            onToggleNormalLauncher = onToggleNormalLauncher,
            onToggleIncognitoLauncher = onToggleIncognitoLauncher,
            onToggleBrowserUrlHandler = onToggleBrowserUrlHandler,
            onOpenShortcutStrip = { viewModel.setShowShortcutStripSettings(true) },
            onOpenUrlToAppMapping = { viewModel.setShowUrlToAppScreen(true) },
            onBack = { viewModel.setShowBrowserSettings(false) },
        )
        return
    }
    if (state.showShortcutStripSettings) {
        ShortcutMenuStripSettingsScreen(
            settings = settings,
            onUpdateSettings = viewModel::updateSettings,
            onBack = { viewModel.setShowShortcutStripSettings(false) },
        )
        return
    }
    if (state.showUrlToAppScreen) {
        UrlToAppMappingScreen(
            rules = state.urlToAppRules,
            onUpsert = viewModel::upsertUrlToAppRule,
            onDelete = viewModel::deleteUrlToAppRule,
            onResetDefaults = viewModel::resetUrlToAppRules,
            onImportRaw = viewModel::importUrlToAppRules,
            onExportText = { json ->
                viewModel.emitCopy("Domain-to-app rules", json)
                viewModel.emitShare("Export Domain-to-App Rules", json)
            },
            onBack = { viewModel.setShowUrlToAppScreen(false) },
        )
        return
    }

    BackHandler {
        viewModel.handleBackPress()
    }

    val drawerDirection = if (settings.browserSwapDrawers) LayoutDirection.Rtl else LayoutDirection.Ltr
    val outerDirection = LocalLayoutDirection.current

    CompositionLocalProvider(LocalLayoutDirection provides drawerDirection) {
        ModalNavigationDrawer(
            drawerState = drawerState,
            // Only let the drawer intercept gestures while open so it cannot steal
            // horizontal/diagonal scrolls from the WebView; a narrow edge strip opens it.
            gesturesEnabled = !settings.browserDisableSwipeOpenDrawer && drawerState.isOpen,
            drawerContent = {
                CompositionLocalProvider(LocalLayoutDirection provides outerDirection) {
                    TabDrawerContent(
                        state = state,
                        settings = settings,
                        onSelectTab = viewModel::selectTab,
                        onCloseTab = viewModel::closeTab,
                        onCloneTab = viewModel::cloneTab,
                        onToggleMute = viewModel::toggleMuteTab,
                        onNewTab = { viewModel.openUrlInNewTab(settings.browserHomeUrl.ifBlank { "about:blank" }, select = true) },
                        onNewIncognitoTab = { onOpenIncognitoWindow(null) },
                        onMoveTab = viewModel::moveTab,
                        onSearchChange = viewModel::setTabSearchQuery,
                        onToggleSelection = viewModel::toggleTabSelection,
                        onRangeSelectTo = viewModel::selectTabRangeTo,
                        onSelectAll = viewModel::selectAllVisibleTabs,
                        onClearSelection = viewModel::clearTabSelection,
                        onCloseSelected = viewModel::closeSelectedTabs,
                        onReloadSelected = viewModel::reloadSelectedTabs,
                        onReloadAll = viewModel::reloadAllTabs,
                        onLoadAllLazy = viewModel::loadAllLazyTabs,
                        onCopyAllLinks = viewModel::copyAllTabLinks,
                        onCloseAll = viewModel::closeAllTabs,
                    )
                }
            },
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides outerDirection) {
                val addressBarContent: @Composable () -> Unit = {
                    BrowserAddressBar(
                        state = state,
                        settings = settings,
                        isTablet = isTablet,
                        onUrlInputChange = viewModel::setUrlInput,
                        onSubmitUrl = viewModel::loadUrlInActiveTab,
                        onFocusChange = viewModel::setAddressBarFocused,
                        onCycleTab = viewModel::cycleTab,
                        onBackClick = { viewModel.goBack() },
                        onBackLongPress = { viewModel.handleBackLongPress() },
                        onForwardClick = { viewModel.goForward() },
                        onForwardLongPress = { viewModel.showUrlStackForActiveTab() },
                        onReloadClick = { state.activeTabId?.let(viewModel::reloadTab) },
                        onHomeClick = { viewModel.loadUrlInActiveTab(settings.browserHomeUrl.ifBlank { "about:blank" }) },
                        onTabsClick = { viewModel.setTabDrawerOpen(true) },
                        onMenuClick = { viewModel.setMenuOpen(true) },
                    )
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        if (!settings.browserBottomAddressBar && !state.isFullscreenChromeHidden) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (state.isIncognito) {
                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                    )
                                    .then(if (!settings.browserFullscreen) Modifier.statusBarsPadding() else Modifier),
                            ) {
                                addressBarContent()
                                AnimatedVisibility(visible = state.isFindInPageActive) {
                                    FindInPageBar(
                                        query = state.findQuery,
                                        matchIndex = state.findMatchIndex,
                                        matchCount = state.findMatchCount,
                                        onQueryChange = viewModel::updateFindQuery,
                                        onPrev = { viewModel.findNext(false) },
                                        onNext = { viewModel.findNext(true) },
                                        onClose = { viewModel.setFindInPageActive(false) },
                                    )
                                }
                            }
                        }
                    },
                    bottomBar = {
                        if (!state.isFullscreenChromeHidden) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .navigationBarsPadding()
                                    .padding(bottom = settings.browserBottomMarginDp.dp),
                            ) {
                                if (settings.browserBottomAddressBar) {
                                    AnimatedVisibility(visible = state.isFindInPageActive) {
                                        FindInPageBar(
                                            query = state.findQuery,
                                            matchIndex = state.findMatchIndex,
                                            matchCount = state.findMatchCount,
                                            onQueryChange = viewModel::updateFindQuery,
                                            onPrev = { viewModel.findNext(false) },
                                            onNext = { viewModel.findNext(true) },
                                            onClose = { viewModel.setFindInPageActive(false) },
                                        )
                                    }
                                }
                                if (!settings.browserShortcutStripVertical) {
                                    ShortcutMenuStrip(
                                        settings = settings,
                                        tabCount = state.tabs.size,
                                        capturedDownloadsCount = state.capturedDownloadCount,
                                        onShortcutClick = { viewModel.handleShortcut(it, isSystemDark) },
                                        onShortcutLongPress = { shortcut ->
                                            if (shortcut == BrowserShortcut.BACK || shortcut == BrowserShortcut.FORWARD) {
                                                viewModel.showUrlStackForActiveTab()
                                            }
                                        },
                                    )
                                }
                                if (settings.browserBottomAddressBar) {
                                    addressBarContent()
                                }
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding(),
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .clipToBounds(),
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Hand mode spacer pushes webpage down to reachable height
                            if (state.isHandModeActive) {
                                val topGapDp = (configuration.screenHeightDp * (1f - settings.browserHandModeHeightPercent.coerceIn(30, 90) / 100f)).dp
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(topGapDp.coerceAtLeast(80.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    TextButton(onClick = viewModel::toggleHandMode) {
                                        Text("Hand mode · Tap to exit")
                                    }
                                }
                            }

                            // Main WebView area + optional vertical shortcut strip
                            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                val activeTab = state.activeTab
                                val isBlankPage = activeTab == null || activeTab.url.isBlank() || activeTab.url == "about:blank"
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxSize()
                                        .clipToBounds()
                                        .background(MaterialTheme.colorScheme.surface),
                                ) {
                                    if (activeTab != null && !isBlankPage) {
                                        key(activeTab.id) {
                                            AndroidView(
                                                modifier = Modifier.fillMaxSize().clipToBounds(),
                                                factory = {
                                                    val wv = viewModel.getOrCreateWebView(activeTab.id, isSystemDark)
                                                    (wv.parent as? ViewGroup)?.removeView(wv)
                                                    wv.layoutParams = ViewGroup.LayoutParams(
                                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                                    )
                                                    wv.webChromeClient = object : WebChromeClient() {
                                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                            viewModel.onWebViewProgress(activeTab.id, newProgress)
                                                        }

                                                        override fun onReceivedTitle(view: WebView?, title: String?) {
                                                            if (!title.isNullOrBlank()) {
                                                                viewModel.onWebViewTitle(activeTab.id, title)
                                                            }
                                                        }

                                                        override fun onShowFileChooser(
                                                            webView: WebView?,
                                                            filePathCallback: ValueCallback<Array<Uri>>?,
                                                            fileChooserParams: FileChooserParams?,
                                                        ): Boolean {
                                                            pendingFileCallback?.onReceiveValue(null)
                                                            pendingFileCallback = filePathCallback
                                                            val mimeTypes = fileChooserParams?.acceptTypes
                                                                ?.filter { !it.isNullOrBlank() }
                                                                ?.toTypedArray()
                                                                ?.takeIf { it.isNotEmpty() }
                                                                ?: arrayOf("*/*")
                                                            return runCatching {
                                                                fileChooserLauncher.launch(mimeTypes)
                                                                true
                                                            }.getOrElse {
                                                                pendingFileCallback?.onReceiveValue(null)
                                                                pendingFileCallback = null
                                                                false
                                                            }
                                                        }
                                                    }
                                                    if (wv.url.isNullOrBlank() && activeTab.url.isNotBlank() && activeTab.url != "about:blank") {
                                                        wv.loadUrl(activeTab.url)
                                                    }
                                                    wv
                                                },
                                            )
                                        }
                                    } else {
                                        BrowserStartPage(
                                            isIncognito = state.isIncognito,
                                            onOpenUrl = viewModel::loadUrlInActiveTab,
                                            onFocusAddressBar = { viewModel.setAddressBarFocused(true, "") },
                                        )
                                    }

                                    // Edge reveal gesture strip when fullscreen chrome is hidden
                                    if (state.isFullscreenChromeHidden) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(24.dp)
                                                .align(if (settings.browserBottomAddressBar) Alignment.BottomCenter else Alignment.TopCenter)
                                                .pointerInput(Unit) {
                                                    detectVerticalDragGestures { _, _ ->
                                                        viewModel.setFullscreenChromeHidden(false)
                                                    }
                                                },
                                        )
                                    }

                                    // Narrow edge swipe strip to open tab drawer without stealing mid-page WebView scrolls
                                    if (!settings.browserDisableSwipeOpenDrawer && !drawerState.isOpen && !state.isTabDrawerOpen) {
                                        val edgeAlign = if (settings.browserSwapDrawers) Alignment.CenterEnd else Alignment.CenterStart
                                        Box(
                                            modifier = Modifier
                                                .fillMaxHeight()
                                                .width(16.dp)
                                                .align(edgeAlign)
                                                .pointerInput(settings.browserSwapDrawers) {
                                                    var dragAccum = 0f
                                                    detectHorizontalDragGestures(
                                                        onDragStart = { dragAccum = 0f },
                                                        onDragEnd = { dragAccum = 0f },
                                                        onDragCancel = { dragAccum = 0f },
                                                        onHorizontalDrag = { _, dragAmount ->
                                                            dragAccum += dragAmount
                                                            val threshold = 48f
                                                            val shouldOpen = if (settings.browserSwapDrawers) {
                                                                dragAccum < -threshold
                                                            } else {
                                                                dragAccum > threshold
                                                            }
                                                            if (shouldOpen) {
                                                                dragAccum = 0f
                                                                viewModel.setTabDrawerOpen(true)
                                                            }
                                                        },
                                                    )
                                                },
                                        )
                                    }
                                }

                                if (settings.browserShortcutStripVertical && !state.isFullscreenChromeHidden) {
                                    ShortcutMenuStrip(
                                        settings = settings,
                                        tabCount = state.tabs.size,
                                        capturedDownloadsCount = state.capturedDownloadCount,
                                        onShortcutClick = { viewModel.handleShortcut(it, isSystemDark) },
                                        onShortcutLongPress = { shortcut ->
                                            if (shortcut == BrowserShortcut.BACK || shortcut == BrowserShortcut.FORWARD) {
                                                viewModel.showUrlStackForActiveTab()
                                            }
                                        },
                                    )
                                }
                            }
                        }

                        // Optional Floating Download FAB & Switch-to-Home FAB
                        if (settings.browserShowDownloadFab || settings.browserShowSwitchHomeFab) {
                            val fabAlignment = if (settings.browserSwitchHomeFabLeft) Alignment.BottomStart else Alignment.BottomEnd
                            Column(
                                modifier = Modifier
                                    .align(fabAlignment)
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (settings.browserShowSwitchHomeFab) {
                                    SmallFloatingActionButton(onClick = onReturnToDownloads) {
                                        Icon(painterResource(UiR.drawable.ic_download), contentDescription = "Return to AriaBoost")
                                    }
                                }
                                if (settings.browserShowDownloadFab) {
                                    FloatingActionButton(
                                        onClick = {
                                            val url = state.activeTab?.url.orEmpty()
                                            if (url.isNotBlank() && url != "about:blank") {
                                                viewModel.emitDownload(url, null)
                                            }
                                        },
                                    ) {
                                        Icon(painterResource(UiR.drawable.ic_add), contentDescription = "Download current URL")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Bottom Sheets & Dialogs
    if (state.isMenuOpen) {
        BrowserMenuSheet(
            state = state,
            settings = settings,
            onDismiss = { viewModel.setMenuOpen(false) },
            onNewTab = { viewModel.openUrlInNewTab(settings.browserHomeUrl.ifBlank { "about:blank" }, select = true) },
            onNewIncognitoTab = { onOpenIncognitoWindow(null) },
            onFindInPage = { viewModel.setFindInPageActive(true) },
            onShare = {
                state.activeTab?.let { viewModel.emitShare(it.title.ifBlank { "Share link" }, it.url) }
            },
            onCopyUrl = {
                state.activeTab?.let {
                    viewModel.emitCopy("URL", it.url)
                    viewModel.emitMessage("Copied URL")
                }
            },
            onPrintPage = {
                val active = state.activeTab ?: return@BrowserMenuSheet
                val wv = viewModel.webViewPool.getIfLive(active.id) ?: return@BrowserMenuSheet
                printWebView(context, wv, active.title.ifBlank { "AriaBoost page" })
            },
            onSavePdf = { viewModel.setShowSavePdfDialog(true) },
            onViewSource = viewModel::viewActivePageSource,
            onViewAllSources = viewModel::viewAllPageSources,
            onOpenQrScanner = { viewModel.setShowQrScanner(true) },
            onToggleDesktopMode = { viewModel.toggleDesktopModeForActiveTab(isSystemDark) },
            onCycleDarkMode = {
                val entries = BrowserDarkMode.entries
                val next = entries[(entries.indexOf(settings.browserDarkMode) + 1) % entries.size]
                viewModel.updateSettings { it.copy(browserDarkMode = next) }
            },
            onToggleBlockImages = { viewModel.updateSettings { it.copy(browserBlockImages = !it.browserBlockImages) } },
            onToggleJavaScript = { viewModel.updateSettings { it.copy(browserJavaScriptEnabled = !it.browserJavaScriptEnabled) } },
            onToggleHandMode = viewModel::toggleHandMode,
            onToggleFullscreen = {
                val next = !settings.browserFullscreen
                viewModel.updateSettings { it.copy(browserFullscreen = next) }
                viewModel.setFullscreenChromeHidden(next)
            },
            onOpenTextSize = { viewModel.setShowTextSizeDialog(true) },
            onOpenRenderingMode = { viewModel.setShowRenderingDialog(true) },
            onOpenEncoding = { viewModel.setShowEncodingDialog(true) },
            onOpenWebWorkers = { viewModel.setShowWebWorkersSheet(true) },
            onOpenUrlStack = viewModel::showUrlStackForActiveTab,
            onOpenPreviewCurrent = { state.activeTab?.url?.let { viewModel.openPreview(it) } },
            onOpenUrlToAppMapping = { viewModel.setShowUrlToAppScreen(true) },
            onOpenShortcutStripSettings = { viewModel.setShowShortcutStripSettings(true) },
            onOpenBrowserSettings = { viewModel.setShowBrowserSettings(true) },
            onOpenInExternalApp = {
                val url = state.activeTab?.url ?: return@BrowserMenuSheet
                if (!viewModel.handleExternalOrAppMapping(url)) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                }
            },
            onReturnToDownloads = onReturnToDownloads,
        )
    }

    if (state.showUrlStackDialog) {
        UrlStackDialog(
            items = state.urlStackItems,
            onSelect = viewModel::navigateToHistoryIndex,
            onDismiss = viewModel::dismissUrlStack,
        )
    }

    if (state.showPageSourceDialog) {
        PageSourceDialog(
            title = state.pageSourceTitle,
            source = state.pageSourceContent,
            onCopy = {
                viewModel.emitCopy("Page source", state.pageSourceContent)
                viewModel.emitMessage("Copied page source")
            },
            onDismiss = viewModel::dismissPageSource,
        )
    }

    if (state.showTextSizeDialog) {
        TextSizeDialog(
            currentPercent = settings.browserTextSizePercent,
            onApply = { pct ->
                viewModel.updateSettings { it.copy(browserTextSizePercent = pct) }
                viewModel.setShowTextSizeDialog(false)
            },
            onDismiss = { viewModel.setShowTextSizeDialog(false) },
        )
    }

    if (state.showRenderingDialog) {
        RenderingModeDialog(
            current = settings.browserRenderingMode,
            onSelect = { mode ->
                viewModel.updateSettings { it.copy(browserRenderingMode = mode) }
                viewModel.setShowRenderingDialog(false)
            },
            onDismiss = { viewModel.setShowRenderingDialog(false) },
        )
    }

    if (state.showEncodingDialog) {
        TextEncodingDialog(
            current = settings.browserTextEncoding,
            onSelect = { enc ->
                viewModel.updateSettings { it.copy(browserTextEncoding = enc) }
                viewModel.setShowEncodingDialog(false)
            },
            onDismiss = { viewModel.setShowEncodingDialog(false) },
        )
    }

    if (state.showSavePdfDialog) {
        SavePdfDialog(
            suggestedTitle = state.activeTab?.title.orEmpty(),
            onConfirm = { fileName ->
                viewModel.setShowSavePdfDialog(false)
                val active = state.activeTab ?: return@SavePdfDialog
                val wv = viewModel.webViewPool.getIfLive(active.id) ?: return@SavePdfDialog
                printWebView(context, wv, fileName)
            },
            onDismiss = { viewModel.setShowSavePdfDialog(false) },
        )
    }

    if (state.showWebWorkersSheet) {
        WebWorkersBottomSheet(
            workers = state.webWorkers,
            onCloseTab = viewModel::closeTab,
            onDismiss = { viewModel.setShowWebWorkersSheet(false) },
        )
    }

    if (state.showQrScanner) {
        QrScannerDialog(
            onDecoded = { value ->
                viewModel.setShowQrScanner(false)
                viewModel.loadUrlInActiveTab(value)
            },
            onDismiss = { viewModel.setShowQrScanner(false) },
        )
    }

    state.previewUrl?.let { url ->
        PreviewBottomSheet(
            originalUrl = url,
            settings = settings,
            isSystemDark = isSystemDark,
            bypassInterceptors = state.previewBypassInterceptors,
            onOpenInTab = { viewModel.openUrlInNewTab(it, select = true) },
            onMagnetHandoff = { magnet -> viewModel.emitDownload(magnet, null) },
            onDismiss = viewModel::closePreview,
        )
    }

    state.pendingNewTabUrl?.let { url ->
        AlertDialog(
            onDismissRequest = { viewModel.confirmPendingNewTab(false) },
            title = { Text("Open in new tab?") },
            text = { Text(url.take(settings.browserTargetUrlMaxChars)) },
            confirmButton = {
                Button(onClick = { viewModel.confirmPendingNewTab(true) }) { Text("Open") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.confirmPendingNewTab(false) }) { Text("Cancel") }
            },
        )
    }

    state.pendingExternalAppPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = viewModel::dismissExternalAppPrompt,
            title = { Text("Open in external app?") },
            text = { Text(prompt.url.take(settings.browserTargetUrlMaxChars)) },
            confirmButton = {
                Button(onClick = { viewModel.confirmExternalAppLaunch(prompt) }) { Text("Open app") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissExternalAppPrompt) { Text("Stay here") }
            },
        )
    }
}

@Composable
private fun BrowserStartPage(
    isIncognito: Boolean,
    onOpenUrl: (String) -> Unit,
    onFocusAddressBar: () -> Unit,
) {
    val quickLinks = listOf(
        "DuckDuckGo" to "https://duckduckgo.com",
        "Google" to "https://www.google.com",
        "GitHub" to "https://github.com",
        "Wikipedia" to "https://www.wikipedia.org",
    )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            painter = painterResource(UiR.drawable.ic_browser),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (isIncognito) "Incognito Browser" else "AriaBoost Browser",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .clickable(onClick = onFocusAddressBar)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(UiR.drawable.ic_search),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "Search or enter URL",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            quickLinks.forEach { (label, url) ->
                TextButton(onClick = { onOpenUrl(url) }) {
                    Text(label)
                }
            }
        }
    }
}

private fun printWebView(context: Context, webView: WebView, jobName: String) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val adapter = webView.createPrintDocumentAdapter(jobName)
    printManager.print(jobName, adapter, PrintAttributes.Builder().build())
}

private fun launchFirstAvailablePackage(context: Context, url: String, packages: List<String>): Boolean {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val pm = context.packageManager
    for (pkg in packages) {
        val intent = Intent(Intent.ACTION_VIEW, uri).setPackage(pkg)
        if (intent.resolveActivity(pm) != null) {
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }
    }
    return false
}
