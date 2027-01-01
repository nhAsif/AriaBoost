package com.ariaboost.app.feature.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.speech.RecognizerIntent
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.ariaboost.app.component.browser.BookmarkCodec
import com.ariaboost.app.component.browser.BookmarkEntity
import com.ariaboost.app.component.browser.BookmarkHierarchy
import com.ariaboost.app.component.browser.BrowserDatabase
import com.ariaboost.app.component.browser.BrowserShortcut
import com.ariaboost.app.component.browser.HistoryClearRange
import com.ariaboost.app.component.browser.HistoryEntity
import com.ariaboost.app.component.browser.NewsArticle
import com.ariaboost.app.component.browser.NewsFeedParser
import com.ariaboost.app.component.browser.NewsFeedRepository
import com.ariaboost.app.component.browser.NewsHiddenEntity
import com.ariaboost.app.component.browser.NewsProvider
import com.ariaboost.app.component.browser.ReverseImageEngine
import com.ariaboost.app.component.browser.SavedPageEntity
import com.ariaboost.app.component.browser.SearchEngineCatalog
import com.ariaboost.app.component.browser.SearchEngineId
import com.ariaboost.app.component.browser.SearchSuggestionClient
import com.ariaboost.app.component.browser.SearchSuggestionItem
import com.ariaboost.app.component.browser.SearchSuggestionParser
import com.ariaboost.app.component.browser.SearchSuggestionProvider
import com.ariaboost.app.component.browser.ShortcutTileEntity
import com.ariaboost.app.component.browser.WebArchiveManager
import com.ariaboost.app.component.settings.BrowserDarkMode
import com.ariaboost.app.feature.reader.ArchiveScreen
import com.ariaboost.app.feature.reader.ArticleTextExtractor
import com.ariaboost.app.feature.reader.ExtractedArticle
import com.ariaboost.app.feature.reader.ReadingScreen
import com.ariaboost.app.feature.textviewer.TextViewerScreen
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class Phase7Overlay { NONE, BOOKMARKS, HISTORY, ARCHIVE, READER }

private enum class Phase10Overlay {
    NONE,
    ADBLOCK_SOURCES,
    HOSTS_SOURCES,
    MANUAL_FILTERS,
    BAD_FILTERS,
    WHITELIST,
    HIDE_ELEMENT_FILTERS,
    PAGE_RESOURCES,
    USERSCRIPTS,
    USERSCRIPT_PERMISSIONS,
    USERSCRIPT_LOGS,
}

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
    val scope = rememberCoroutineScope()

    // Phase 7: Data stores, Start Page, News, Bookmarks, History, Archive & Reader Mode
    val browserDb = remember(context) { BrowserDatabase.getInstance(context) }
    val archiveManager = remember(context) { WebArchiveManager(context) }
    val suggestionClient = remember { SearchSuggestionClient() }
    val newsRepository = remember { NewsFeedRepository() }

    val bookmarks by browserDb.bookmarkDao().observeAll().collectAsState(initial = emptyList())
    val historyEntries by browserDb.historyDao().observeRecent(settings.browserHistoryResultLimit).collectAsState(initial = emptyList())
    val shortcutTiles by browserDb.shortcutTileDao().observeAll().collectAsState(initial = emptyList())
    val hiddenNews by browserDb.newsHiddenDao().observeAll().collectAsState(initial = emptyList())
    val savedPages by browserDb.savedPageDao().observeAll().collectAsState(initial = emptyList())

    var activeOverlay by remember { mutableStateOf(Phase7Overlay.NONE) }
    var phase10Overlay by remember { mutableStateOf(Phase10Overlay.NONE) }
    var selectedPermissionScript by remember { mutableStateOf<com.ariaboost.app.component.userscript.InstalledUserScript?>(null) }
    val pendingAbpSub by viewModel.pendingAbpSubscribe.collectAsState()
    val pendingUserScriptUrl by viewModel.pendingUserScriptUrl.collectAsState()
    val pausedDomains by com.ariaboost.app.component.adblock.SiteAddonPauseManager.pausedDomains.collectAsState()
    val userScriptMenuCmds by viewModel.userScriptRepository.menuCommands.collectAsState()
    var readerArticle by remember { mutableStateOf(ExtractedArticle("", emptyList(), emptyList())) }
    var readerHtmlSnapshot by remember { mutableStateOf("") }
    var suggestions by remember { mutableStateOf<List<SearchSuggestionItem>>(emptyList()) }
    var suggestionJob by remember { mutableStateOf<Job?>(null) }
    var rawNewsArticles by remember { mutableStateOf<List<NewsArticle>>(emptyList()) }
    var newsLoading by remember { mutableStateOf(false) }
    var newsError by remember { mutableStateOf<String?>(null) }

    val activeSearchEngine = remember(state.isIncognito, settings.browserSearchEngineNormal, settings.browserSearchEngineIncognito) {
        SearchEngineId.fromId(if (state.isIncognito) settings.browserSearchEngineIncognito else settings.browserSearchEngineNormal)
    }
    val activeSuggestionProvider = remember(state.isIncognito, settings.browserSuggestionProviderNormal, settings.browserSuggestionProviderIncognito) {
        SearchSuggestionProvider.fromId(if (state.isIncognito) settings.browserSuggestionProviderIncognito else settings.browserSuggestionProviderNormal)
    }
    val activeReverseImageEngine = remember(state.isIncognito, settings.browserReverseImageNormal, settings.browserReverseImageIncognito) {
        ReverseImageEngine.fromId(if (state.isIncognito) settings.browserReverseImageIncognito else settings.browserReverseImageNormal)
    }
    val visibleNews = remember(rawNewsArticles, hiddenNews) {
        NewsFeedParser.filterHidden(rawNewsArticles, hiddenNews)
    }
    val isCurrentBookmarked = remember(bookmarks, state.activeTab?.url) {
        val u = state.activeTab?.url.orEmpty()
        u.isNotBlank() && bookmarks.any { !it.isFolder && it.url == u }
    }

    val loadNews: (Boolean) -> Unit = { forceRefresh ->
        if (settings.browserNewsFeedEnabled && !settings.browserSimpleHomepage) {
            scope.launch {
                newsLoading = true
                newsError = null
                val res = newsRepository.fetchFeed(
                    provider = NewsProvider.fromId(settings.browserNewsProvider),
                    language = settings.browserNewsLanguage,
                    country = settings.browserNewsCountry,
                    cacheMinutes = settings.browserNewsCacheMinutes,
                    forceRefresh = forceRefresh,
                )
                newsLoading = false
                res.onSuccess { rawNewsArticles = it }
                    .onFailure { newsError = "Unable to load news feed. Tap Retry." }
            }
        }
    }

    LaunchedEffect(
        settings.browserNewsFeedEnabled,
        settings.browserSimpleHomepage,
        settings.browserNewsProvider,
        settings.browserNewsLanguage,
        settings.browserNewsCountry,
    ) {
        if (settings.browserNewsFeedEnabled && !settings.browserSimpleHomepage) {
            loadNews(false)
        } else {
            rawNewsArticles = emptyList()
        }
    }

    // Record non-incognito visits in history
    LaunchedEffect(state.activeTab?.url, state.activeTab?.title, state.isIncognito) {
        val tab = state.activeTab ?: return@LaunchedEffect
        val url = tab.url.trim()
        if (state.isIncognito || url.isBlank() || url == "about:blank" || url.startsWith("ariaboost://")) return@LaunchedEffect
        withContext(Dispatchers.IO) {
            val existing = browserDb.historyDao().getByUrl(url)
            browserDb.historyDao().upsert(
                HistoryEntity(
                    url = url,
                    title = tab.title.ifBlank { existing?.title.orEmpty() },
                    visitedAt = System.currentTimeMillis(),
                    visitCount = (existing?.visitCount ?: 0) + 1,
                ),
            )
        }
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) {
            val searchUrl = SearchEngineCatalog.buildSearchUrl(activeSearchEngine, spoken, settings.browserCustomSearchTemplate)
            viewModel.loadUrlInActiveTab(searchUrl)
        }
    }

    val exportHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html"),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val html = BookmarkCodec.exportToHtml(bookmarks)
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(html.toByteArray(Charsets.UTF_8)) }
                }
                viewModel.emitMessage("Exported bookmarks (HTML)")
            }
        }
    }

    val exportTsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/tab-separated-values"),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val tsv = BookmarkCodec.exportToTsv(bookmarks)
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(tsv.toByteArray(Charsets.UTF_8)) }
                }
                viewModel.emitMessage("Exported bookmarks (TSV)")
            }
        }
    }

    val importBookmarksLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val content = runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }.getOrNull().orEmpty()
                val parsed = if (content.trimStart().startsWith("<!DOCTYPE", ignoreCase = true) || content.contains("<A ", ignoreCase = true)) {
                    BookmarkCodec.importFromHtml(content)
                } else {
                    BookmarkCodec.importFromTsv(content)
                }
                val count = BookmarkCodec.persistImportedRecords(
                    records = parsed.items,
                    existingItems = browserDb.bookmarkDao().getAll(),
                    insertFn = { browserDb.bookmarkDao().insert(it) },
                )
                viewModel.emitMessage("Imported $count bookmarks (${parsed.skippedInvalid} skipped)")
            }
        }
    }

    val openInternalRoute: (String) -> Boolean = { raw ->
        when (raw.lowercase()) {
            "ariaboost://bookmarks" -> { activeOverlay = Phase7Overlay.BOOKMARKS; true }
            "ariaboost://history" -> { activeOverlay = Phase7Overlay.HISTORY; true }
            "ariaboost://archive" -> { activeOverlay = Phase7Overlay.ARCHIVE; true }
            "ariaboost://downloads" -> { onReturnToDownloads(); true }
            "ariaboost://settings" -> { viewModel.setShowBrowserSettings(true); true }
            else -> false
        }
    }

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
                        onDownloadsClick = onReturnToDownloads,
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
                                        StartPageScreen(
                                            searchEngine = activeSearchEngine,
                                            isIncognito = state.isIncognito,
                                            simpleMode = settings.browserSimpleHomepage,
                                            showNewsFeed = settings.browserNewsFeedEnabled,
                                            tiles = shortcutTiles,
                                            suggestions = suggestions,
                                            newsArticles = visibleNews,
                                            newsLoading = newsLoading,
                                            newsError = newsError,
                                            onSearchQueryChange = { q ->
                                                suggestionJob?.cancel()
                                                if (q.isBlank()) {
                                                    suggestions = emptyList()
                                                } else {
                                                    suggestionJob = scope.launch {
                                                        delay(160)
                                                        val remote = suggestionClient.fetchSuggestions(activeSuggestionProvider, q)
                                                        suggestions = SearchSuggestionParser.mergeWithBookmarks(
                                                            query = q,
                                                            remoteSuggestions = remote,
                                                            bookmarks = bookmarks,
                                                            excludeBookmarks = settings.browserExcludeBookmarkSuggestions,
                                                            allowBookmarklets = settings.browserAllowBookmarkletSuggestions,
                                                        )
                                                    }
                                                }
                                            },
                                            onSubmitSearch = { q ->
                                                suggestions = emptyList()
                                                val url = SearchEngineCatalog.buildSearchUrl(activeSearchEngine, q, settings.browserCustomSearchTemplate)
                                                viewModel.loadUrlInActiveTab(url)
                                            },
                                            onSuggestionClick = { item ->
                                                suggestions = emptyList()
                                                val target = item.url
                                                if (target != null) {
                                                    viewModel.loadUrlInActiveTab(target)
                                                } else {
                                                    val url = SearchEngineCatalog.buildSearchUrl(activeSearchEngine, item.title, settings.browserCustomSearchTemplate)
                                                    viewModel.loadUrlInActiveTab(url)
                                                }
                                            },
                                            onVoiceSearchClick = {
                                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Voice search")
                                                }
                                                runCatching { voiceSearchLauncher.launch(intent) }
                                                    .onFailure { viewModel.emitMessage("Voice search unavailable") }
                                            },
                                            onReverseImageSearchClick = {
                                                viewModel.loadUrlInActiveTab(activeReverseImageEngine.uploadPageUrl)
                                            },
                                            onTileClick = { tile ->
                                                if (!openInternalRoute(tile.targetUrl)) {
                                                    viewModel.loadUrlInActiveTab(tile.targetUrl)
                                                }
                                            },
                                            onSaveTile = { tile ->
                                                scope.launch(Dispatchers.IO) {
                                                    if (shortcutTiles.size >= ShortcutTileEntity.MAX_TILES && shortcutTiles.none { it.id == tile.id }) {
                                                        viewModel.emitMessage("Maximum ${ShortcutTileEntity.MAX_TILES} shortcuts reached")
                                                    } else {
                                                        val order = if (tile.sortOrder == Int.MAX_VALUE) shortcutTiles.size else tile.sortOrder
                                                        browserDb.shortcutTileDao().upsert(tile.copy(sortOrder = order))
                                                    }
                                                }
                                            },
                                            onDeleteTile = { tile ->
                                                scope.launch(Dispatchers.IO) {
                                                    browserDb.shortcutTileDao().deleteById(tile.id)
                                                }
                                            },
                                            onReorderTile = { tile, newIndex ->
                                                scope.launch(Dispatchers.IO) {
                                                    val mutable = shortcutTiles.toMutableList()
                                                    val oldIndex = mutable.indexOfFirst { it.id == tile.id }
                                                    if (oldIndex in mutable.indices && newIndex in mutable.indices) {
                                                        val moved = mutable.removeAt(oldIndex)
                                                        mutable.add(newIndex, moved)
                                                        mutable.forEachIndexed { idx, item ->
                                                            browserDb.shortcutTileDao().updateSortOrder(item.id, idx)
                                                        }
                                                    }
                                                }
                                            },
                                            onRefreshNews = { loadNews(true) },
                                            onOpenNews = { article, incognito ->
                                                if (incognito) onOpenIncognitoWindow(article.url)
                                                else viewModel.loadUrlInActiveTab(article.url)
                                            },
                                            onShareNews = { article ->
                                                viewModel.emitShare(article.title, article.url)
                                            },
                                            onHideNews = { kind, value ->
                                                scope.launch(Dispatchers.IO) {
                                                    browserDb.newsHiddenDao().insert(
                                                        NewsHiddenEntity(kind = kind, value = NewsFeedParser.normalizeFilterValue(value)),
                                                    )
                                                }
                                            },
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
            onBack = { viewModel.goBack() },
            onForward = { viewModel.goForward() },
            onReload = { state.activeTabId?.let(viewModel::reloadTab) },
            onExitBrowser = onExitBrowser,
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
            isCurrentPageBookmarked = isCurrentBookmarked,
            onToggleBookmarkCurrent = {
                val active = state.activeTab ?: return@BrowserMenuSheet
                if (active.url.isBlank() || active.url == "about:blank") return@BrowserMenuSheet
                scope.launch(Dispatchers.IO) {
                    val existing = browserDb.bookmarkDao().findByUrl(active.url)
                    if (existing != null) {
                        browserDb.bookmarkDao().deleteById(existing.id)
                        viewModel.emitMessage("Bookmark removed")
                    } else {
                        browserDb.bookmarkDao().insert(
                            BookmarkEntity(
                                title = active.title.ifBlank { active.url },
                                url = active.url,
                                isFolder = false,
                                parentId = BookmarkEntity.ROOT_FOLDER_ID,
                            ),
                        )
                        viewModel.emitMessage("Bookmarked page")
                    }
                }
            },
            onBookmarkAllTabs = {
                val tabsToSave = state.tabs.filter { it.url.isNotBlank() && it.url != "about:blank" }
                if (tabsToSave.isEmpty()) return@BrowserMenuSheet
                scope.launch(Dispatchers.IO) {
                    val folderId = browserDb.bookmarkDao().insert(
                        BookmarkEntity(title = "Saved tabs", isFolder = true, parentId = BookmarkEntity.ROOT_FOLDER_ID),
                    )
                    tabsToSave.forEachIndexed { idx, tab ->
                        browserDb.bookmarkDao().insert(
                            BookmarkEntity(
                                title = tab.title.ifBlank { tab.url },
                                url = tab.url,
                                isFolder = false,
                                parentId = folderId,
                                sortOrder = idx,
                            ),
                        )
                    }
                    viewModel.emitMessage("Bookmarked ${tabsToSave.size} tabs")
                }
            },
            onOpenBookmarks = { activeOverlay = Phase7Overlay.BOOKMARKS },
            onOpenHistory = { activeOverlay = Phase7Overlay.HISTORY },
            onOpenArchive = { activeOverlay = Phase7Overlay.ARCHIVE },
            onSavePageOffline = {
                val active = state.activeTab ?: return@BrowserMenuSheet
                val wv = viewModel.webViewPool.getIfLive(active.id) ?: return@BrowserMenuSheet
                archiveManager.saveWebViewArchive(
                    webView = wv,
                    title = active.title,
                    sourceUrl = active.url,
                    useTitleAsFilename = settings.browserArchiveUseTitleFilename,
                ) { result ->
                    result.onSuccess { entity ->
                        scope.launch(Dispatchers.IO) {
                            browserDb.savedPageDao().insert(entity)
                        }
                        viewModel.emitMessage("Saved page offline")
                    }.onFailure {
                        viewModel.emitMessage("Failed to save page offline")
                    }
                }
            },
            onOpenReaderMode = {
                val active = state.activeTab ?: return@BrowserMenuSheet
                val wv = viewModel.webViewPool.getIfLive(active.id) ?: return@BrowserMenuSheet
                wv.evaluateJavascript("(function(){return document.documentElement.outerHTML;})();") { raw ->
                    val decoded = decodeEvaluateJsString(raw)
                    readerHtmlSnapshot = decoded
                    readerArticle = ArticleTextExtractor.extract(decoded, active.url)
                    activeOverlay = Phase7Overlay.READER
                }
            },
            onAddCurrentToShortcuts = {
                val active = state.activeTab ?: return@BrowserMenuSheet
                if (active.url.isBlank() || active.url == "about:blank") return@BrowserMenuSheet
                scope.launch(Dispatchers.IO) {
                    if (shortcutTiles.size >= ShortcutTileEntity.MAX_TILES) {
                        viewModel.emitMessage("Maximum ${ShortcutTileEntity.MAX_TILES} shortcuts reached")
                    } else {
                        browserDb.shortcutTileDao().upsert(
                            ShortcutTileEntity(
                                id = UUID.randomUUID().toString(),
                                title = active.title.ifBlank { active.url }.take(48),
                                targetUrl = active.url,
                                sortOrder = shortcutTiles.size,
                            ),
                        )
                        viewModel.emitMessage("Added to start page shortcuts")
                    }
                }
            },
            isSiteAddonsPaused = state.activeTab?.url?.let { url ->
                com.ariaboost.app.component.adblock.SiteAddonPauseManager.isPaused(url) || pausedDomains.any { d ->
                    com.ariaboost.app.component.adblock.AdblockDomainUtils.domainMatches(
                        com.ariaboost.app.component.adblock.AdblockDomainUtils.normalizeDomain(url),
                        d,
                    )
                }
            } == true,
            onTogglePauseSiteAddons = {
                state.activeTab?.url?.let { viewModel.toggleSiteAddonsPaused(it) }
            },
            onOpenAdblockSources = { phase10Overlay = Phase10Overlay.ADBLOCK_SOURCES },
            onOpenHostsSources = { phase10Overlay = Phase10Overlay.HOSTS_SOURCES },
            onOpenManualFilters = { phase10Overlay = Phase10Overlay.MANUAL_FILTERS },
            onOpenWhitelist = { phase10Overlay = Phase10Overlay.WHITELIST },
            onOpenHideElementFilters = { phase10Overlay = Phase10Overlay.HIDE_ELEMENT_FILTERS },
            onLaunchElementPicker = {
                val active = state.activeTab ?: return@BrowserMenuSheet
                viewModel.launchElementPicker(viewModel.webViewPool.getIfLive(active.id))
            },
            onOpenPageResources = { phase10Overlay = Phase10Overlay.PAGE_RESOURCES },
            onFixCloudflareIssue = {
                val active = state.activeTab ?: return@BrowserMenuSheet
                com.ariaboost.app.component.adblock.SiteAddonPauseManager.setPaused(active.url, true)
                viewModel.reloadTab(active.id)
                viewModel.emitMessage("Paused add-ons and reloaded for Cloudflare compatibility")
            },
            onOpenUserscripts = { phase10Overlay = Phase10Overlay.USERSCRIPTS },
            userScriptMenuCommands = userScriptMenuCmds,
            onRunUserScriptCommand = { cmdId ->
                val active = state.activeTab ?: return@BrowserMenuSheet
                val wv = viewModel.webViewPool.getIfLive(active.id) ?: return@BrowserMenuSheet
                val quoted = org.json.JSONObject.quote(cmdId)
                wv.evaluateJavascript("if(window.__abMenuHandlers && window.__abMenuHandlers[$quoted]){window.__abMenuHandlers[$quoted]();}", null)
            },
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
        TextViewerScreen(
            title = state.pageSourceTitle,
            content = state.pageSourceContent,
            onBack = viewModel::dismissPageSource,
            onSaveToFile = { text ->
                val res = archiveManager.saveHtmlSnapshot(
                    html = text,
                    title = state.pageSourceTitle.ifBlank { "page_source" },
                    sourceUrl = state.activeTab?.url.orEmpty(),
                    useTitleAsFilename = true,
                )
                res.onSuccess { viewModel.emitMessage("Saved to ${it.localPath}") }
                    .onFailure { viewModel.emitMessage("Failed to save file") }
            },
        )
    }

    when (activeOverlay) {
        Phase7Overlay.BOOKMARKS -> {
            BookmarksScreen(
                bookmarks = bookmarks,
                foldersFirst = settings.browserBookmarkShowFoldersFirst,
                onBack = { activeOverlay = Phase7Overlay.NONE },
                onOpenUrl = { url ->
                    activeOverlay = Phase7Overlay.NONE
                    viewModel.loadUrlInActiveTab(url)
                },
                onAddBookmark = { title, url, parentId, isFolder ->
                    scope.launch(Dispatchers.IO) {
                        browserDb.bookmarkDao().insert(
                            BookmarkEntity(title = title, url = url, isFolder = isFolder, parentId = parentId),
                        )
                    }
                },
                onUpdateBookmark = { id, title, url ->
                    scope.launch(Dispatchers.IO) {
                        browserDb.bookmarkDao().updateBookmarkDetails(id, title, url)
                    }
                },
                onMoveItems = { ids, targetFolderId ->
                    val blocked = BookmarkHierarchy.wouldCreateCycle(bookmarks, ids.toSet(), targetFolderId)
                    if (blocked) {
                        false
                    } else {
                        scope.launch(Dispatchers.IO) {
                            browserDb.bookmarkDao().moveToFolder(ids, targetFolderId)
                        }
                        true
                    }
                },
                onDeleteIds = { ids ->
                    scope.launch(Dispatchers.IO) { browserDb.bookmarkDao().deleteByIds(ids) }
                },
                onDeleteAll = {
                    scope.launch(Dispatchers.IO) { browserDb.bookmarkDao().deleteAll() }
                },
                onExportHtml = { exportHtmlLauncher.launch("bookmarks.html") },
                onExportTsv = { exportTsvLauncher.launch("bookmarks.tsv") },
                onImportBookmarks = { importBookmarksLauncher.launch(arrayOf("text/html", "text/tab-separated-values", "text/plain", "*/*")) },
            )
        }
        Phase7Overlay.HISTORY -> {
            BrowserHistoryScreen(
                entries = historyEntries,
                resultLimit = settings.browserHistoryResultLimit,
                onBack = { activeOverlay = Phase7Overlay.NONE },
                onOpenUrl = { url, incognito ->
                    activeOverlay = Phase7Overlay.NONE
                    if (incognito) onOpenIncognitoWindow(url) else viewModel.loadUrlInActiveTab(url)
                },
                onCopyUrl = { url ->
                    viewModel.emitCopy("URL", url)
                    viewModel.emitMessage("Copied URL")
                },
                onShareUrl = { url, title ->
                    viewModel.emitShare(title.ifBlank { "Share link" }, url)
                },
                onDeleteUrls = { urls ->
                    scope.launch(Dispatchers.IO) { browserDb.historyDao().deleteByUrls(urls) }
                },
                onClearRange = { range ->
                    scope.launch(Dispatchers.IO) {
                        if (range == HistoryClearRange.ALL_TIME) {
                            browserDb.historyDao().deleteAll()
                        } else {
                            browserDb.historyDao().deleteSince(WebArchiveManager.cutoffTimestampMs(range))
                        }
                    }
                },
            )
        }
        Phase7Overlay.ARCHIVE -> {
            ArchiveScreen(
                pages = savedPages,
                onBack = { activeOverlay = Phase7Overlay.NONE },
                onOpenInReader = { page ->
                    scope.launch(Dispatchers.IO) {
                        val content = runCatching { File(page.localPath).readText(Charsets.UTF_8) }.getOrDefault("")
                        readerHtmlSnapshot = content
                        readerArticle = ArticleTextExtractor.extract(content, page.sourceUrl)
                        activeOverlay = Phase7Overlay.READER
                    }
                },
                onOpenOffline = { page ->
                    activeOverlay = Phase7Overlay.NONE
                    viewModel.loadUrlInActiveTab("file://${page.localPath}")
                },
                onOpenLive = { page ->
                    activeOverlay = Phase7Overlay.NONE
                    viewModel.loadUrlInActiveTab(page.sourceUrl)
                },
                onShare = { page -> viewModel.emitShare(page.title, page.sourceUrl) },
                onRename = { id, newTitle ->
                    scope.launch(Dispatchers.IO) { browserDb.savedPageDao().updateTitle(id, newTitle) }
                },
                onDeleteIds = { ids ->
                    scope.launch(Dispatchers.IO) {
                        ids.forEach { id ->
                            browserDb.savedPageDao().getById(id)?.let { archiveManager.deleteArchiveFile(it.localPath) }
                        }
                        browserDb.savedPageDao().deleteByIds(ids)
                    }
                },
            )
        }
        Phase7Overlay.READER -> {
            ReadingScreen(
                article = readerArticle,
                onBack = { activeOverlay = Phase7Overlay.NONE },
                onSaveToArchive = {
                    val html = readerHtmlSnapshot.ifBlank { readerArticle.fullText }
                    scope.launch(Dispatchers.IO) {
                        archiveManager.saveHtmlSnapshot(
                            html = html,
                            title = readerArticle.title,
                            sourceUrl = readerArticle.sourceUrl,
                            useTitleAsFilename = settings.browserArchiveUseTitleFilename,
                        ).onSuccess { entity ->
                            browserDb.savedPageDao().insert(entity)
                            viewModel.emitMessage("Saved article to Archive")
                        }
                    }
                },
            )
        }
        Phase7Overlay.NONE -> Unit
    }

    when (phase10Overlay) {
        Phase10Overlay.ADBLOCK_SOURCES -> AdblockSourcesScreen(
            repository = viewModel.adblockRepository,
            hostsMode = false,
            onBack = { phase10Overlay = Phase10Overlay.NONE },
            onRebuild = { force -> viewModel.rebuildAdblockFilters(force) },
            onOpenManualFilters = { phase10Overlay = Phase10Overlay.MANUAL_FILTERS },
            onOpenBadFilters = { phase10Overlay = Phase10Overlay.BAD_FILTERS },
            onOpenWhitelist = { phase10Overlay = Phase10Overlay.WHITELIST },
        )
        Phase10Overlay.HOSTS_SOURCES -> AdblockSourcesScreen(
            repository = viewModel.adblockRepository,
            hostsMode = true,
            onBack = { phase10Overlay = Phase10Overlay.NONE },
            onRebuild = { force -> viewModel.rebuildAdblockFilters(force) },
            onOpenManualFilters = { phase10Overlay = Phase10Overlay.MANUAL_FILTERS },
            onOpenBadFilters = { phase10Overlay = Phase10Overlay.BAD_FILTERS },
            onOpenWhitelist = { phase10Overlay = Phase10Overlay.WHITELIST },
            onBlockCurrentSiteHosts = {
                state.activeTab?.url?.let {
                    viewModel.adblockRepository.blockWebsiteViaHosts(it)
                    viewModel.emitMessage("Added hosts block rule for current site")
                }
            },
        )
        Phase10Overlay.MANUAL_FILTERS -> ManualFiltersScreen(
            repository = viewModel.adblockRepository,
            onBack = { phase10Overlay = Phase10Overlay.ADBLOCK_SOURCES },
            onSaveAndRebuild = { viewModel.rebuildAdblockFilters(false) },
        )
        Phase10Overlay.BAD_FILTERS -> BadFiltersScreen(
            repository = viewModel.adblockRepository,
            onBack = { phase10Overlay = Phase10Overlay.ADBLOCK_SOURCES },
        )
        Phase10Overlay.WHITELIST -> WhitelistScreen(
            repository = viewModel.adblockRepository,
            onBack = { phase10Overlay = Phase10Overlay.ADBLOCK_SOURCES },
            onExportTxt = { txt, isHosts ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText(if (isHosts) "Hosts Whitelist" else "Website Whitelist", txt))
                viewModel.emitMessage("Copied whitelist TXT to clipboard")
            },
        )
        Phase10Overlay.HIDE_ELEMENT_FILTERS -> HideElementFiltersScreen(
            repository = viewModel.adblockRepository,
            currentSiteUrl = state.activeTab?.url.orEmpty(),
            onBack = { phase10Overlay = Phase10Overlay.NONE },
            onExportTxt = { txt ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Cosmetic Rules", txt))
                viewModel.emitMessage("Copied cosmetic rules to clipboard")
            },
        )
        Phase10Overlay.PAGE_RESOURCES -> PageResourcesScreen(
            recorder = viewModel.pageResourceRecorder,
            adblockRepository = viewModel.adblockRepository,
            onBack = { phase10Overlay = Phase10Overlay.NONE },
            onOpenInNewTab = { url ->
                phase10Overlay = Phase10Overlay.NONE
                viewModel.openUrlInNewTab(url, select = true)
            },
            onOpenInIncognito = { url ->
                phase10Overlay = Phase10Overlay.NONE
                onOpenIncognitoWindow(url)
            },
        )
        Phase10Overlay.USERSCRIPTS -> UserScriptListScreen(
            repository = viewModel.userScriptRepository,
            onBack = { phase10Overlay = Phase10Overlay.NONE },
            onOpenPermissions = { script ->
                selectedPermissionScript = script
                phase10Overlay = Phase10Overlay.USERSCRIPT_PERMISSIONS
            },
            onOpenLogs = { phase10Overlay = Phase10Overlay.USERSCRIPT_LOGS },
            onExportAll = { bundle ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("Userscripts Backup", bundle))
                viewModel.emitMessage("Copied userscripts export to clipboard")
            },
        )
        Phase10Overlay.USERSCRIPT_PERMISSIONS -> {
            val script = selectedPermissionScript
            if (script != null) {
                UserScriptPermissionScreen(
                    script = script,
                    repository = viewModel.userScriptRepository,
                    onBack = { phase10Overlay = Phase10Overlay.USERSCRIPTS },
                )
            } else {
                phase10Overlay = Phase10Overlay.USERSCRIPTS
            }
        }
        Phase10Overlay.USERSCRIPT_LOGS -> UserScriptLogScreen(
            repository = viewModel.userScriptRepository,
            onBack = { phase10Overlay = Phase10Overlay.USERSCRIPTS },
        )
        Phase10Overlay.NONE -> Unit
    }

    pendingAbpSub?.let { (title, location) ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingAbpSubscribe,
            title = { Text("Subscribe to Filter List?") },
            text = { Text("$title\n$location") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.adblockRepository.addSource(title, location, com.ariaboost.app.component.adblock.FilterListType.ADBLOCK)
                    viewModel.dismissPendingAbpSubscribe()
                    viewModel.rebuildAdblockFilters(forceDownload = true)
                }) { Text("Subscribe") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPendingAbpSubscribe) { Text("Cancel") }
            },
        )
    }

    pendingUserScriptUrl?.let { scriptUrl ->
        AlertDialog(
            onDismissRequest = viewModel::dismissPendingUserScriptUrl,
            title = { Text("Install Userscript?") },
            text = { Text("Detected userscript link:\n$scriptUrl") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissPendingUserScriptUrl()
                    scope.launch(Dispatchers.IO) {
                        runCatching {
                            val src = java.net.URL(scriptUrl).readText()
                            if (src.isNotBlank()) {
                                viewModel.userScriptRepository.installFromSource(src, scriptUrl)
                                viewModel.emitMessage("Installed userscript")
                            }
                        }.onFailure {
                            viewModel.emitMessage("Failed to install userscript: ${it.message}")
                        }
                    }
                }) { Text("Install") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissPendingUserScriptUrl) { Text("Cancel") }
            },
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

private fun decodeEvaluateJsString(raw: String?): String {
    if (raw.isNullOrBlank() || raw == "null") return ""
    val unquoted = if (raw.length >= 2 && raw.first() == '"' && raw.last() == '"') {
        raw.substring(1, raw.length - 1)
    } else {
        raw
    }
    return unquoted
        .replace("\\u003C", "<")
        .replace("\\u003E", ">")
        .replace("\\u003c", "<")
        .replace("\\u003e", ">")
        .replace("\\n", "\n")
        .replace("\\r", "\r")
        .replace("\\t", "\t")
        .replace("\\\"", "\"")
        .replace("\\\\", "\\")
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
