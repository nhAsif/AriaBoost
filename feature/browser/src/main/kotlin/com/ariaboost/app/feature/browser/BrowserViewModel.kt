package com.ariaboost.app.feature.browser

import android.content.Context
import android.webkit.WebView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ariaboost.app.component.adblock.AdblockRepository
import com.ariaboost.app.component.adblock.FilterRebuildCoordinator
import com.ariaboost.app.component.adblock.PageResourceRecorder
import com.ariaboost.app.component.adblock.SiteAddonPauseManager
import com.ariaboost.app.component.browser.BrowserDatabase
import com.ariaboost.app.component.browser.BrowserJsInjector
import com.ariaboost.app.component.browser.BrowserRequestInterceptor
import com.ariaboost.app.component.browser.BrowserShortcut
import com.ariaboost.app.component.browser.BrowserWebViewClient
import com.ariaboost.app.component.userscript.UserScriptBridge
import com.ariaboost.app.component.userscript.UserScriptRepository
import com.ariaboost.app.component.browser.HistoryStackItem
import com.ariaboost.app.component.browser.InMemoryTabPersistenceStore
import com.ariaboost.app.component.browser.RoomTabPersistenceStore
import com.ariaboost.app.component.browser.SearchEngineId
import com.ariaboost.app.component.browser.TabManager
import com.ariaboost.app.component.browser.TabUndoToken
import com.ariaboost.app.component.browser.UrlFormatter
import com.ariaboost.app.component.browser.UrlToAppMappingEntity
import com.ariaboost.app.component.browser.UrlToAppMatcher
import com.ariaboost.app.component.browser.UrlToAppRule
import com.ariaboost.app.component.browser.WebViewConfigurator
import com.ariaboost.app.component.browser.WebViewPool
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.BackButtonEmptyStackAction
import com.ariaboost.app.component.settings.BackButtonLongPressAction
import com.ariaboost.app.component.settings.SettingsDataStore
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class BrowserViewModel(
    private val context: Context,
    private val settingsStore: SettingsDataStore,
    val isIncognito: Boolean = false,
    private val interceptors: List<BrowserRequestInterceptor> = emptyList(),
    val jsInjector: BrowserJsInjector = BrowserJsInjector(),
) : ViewModel() {

    private val database by lazy { BrowserDatabase.getInstance(context) }
    val adblockRepository by lazy { AdblockRepository(context) }
    val pageResourceRecorder = PageResourceRecorder()
    val userScriptRepository by lazy { UserScriptRepository(context) }
    val userScriptBridge by lazy {
        UserScriptBridge(
            context = context,
            repository = userScriptRepository,
            isIncognito = { isIncognito },
            currentUrl = { _uiState.value.activeTab?.url.orEmpty() },
            currentTabId = { _uiState.value.activeTabId.orEmpty().ifBlank { "default" } },
            onOpenInTab = { url, bg -> openUrlInNewTab(url, select = !bg) },
            onDownload = { url, _ ->
                viewModelScope.launch {
                    _events.emit(BrowserEvent.DownloadRequested(url, null, null, null, null, false))
                }
            },
            onNotification = { title, text ->
                viewModelScope.launch {
                    _events.emit(BrowserEvent.Message("$title: $text"))
                }
            },
        )
    }

    private val _pendingAbpSubscribe = MutableStateFlow<Pair<String, String>?>(null)
    val pendingAbpSubscribe: StateFlow<Pair<String, String>?> = _pendingAbpSubscribe.asStateFlow()

    private val _pendingUserScriptUrl = MutableStateFlow<String?>(null)
    val pendingUserScriptUrl: StateFlow<String?> = _pendingUserScriptUrl.asStateFlow()

    private val adblockInterceptor by lazy {
        AdblockRequestInterceptor(
            context = context,
            adblockRepository = adblockRepository,
            recorder = pageResourceRecorder,
            userScriptRepository = userScriptRepository,
            userScriptBridge = userScriptBridge,
            onAbpSubscribeLink = { title, url -> _pendingAbpSubscribe.value = title to url },
            onUserScriptInstallUrl = { url -> _pendingUserScriptUrl.value = url },
        )
    }

    fun dismissPendingAbpSubscribe() {
        _pendingAbpSubscribe.value = null
    }

    fun dismissPendingUserScriptUrl() {
        _pendingUserScriptUrl.value = null
    }

    fun rebuildAdblockFilters(forceDownload: Boolean = false) {
        viewModelScope.launch {
            val ok = FilterRebuildCoordinator.rebuild(
                repository = adblockRepository,
                forceDownload = forceDownload,
                saveRawFilterLines = true,
            )
            _events.emit(
                BrowserEvent.Message(
                    if (ok) "Adblock filter index updated." else "Filter rebuild already running or failed.",
                ),
            )
        }
    }

    fun toggleSiteAddonsPaused(url: String) {
        val paused = SiteAddonPauseManager.toggle(url)
        viewModelScope.launch {
            _events.emit(
                BrowserEvent.Message(
                    if (paused) "Paused site add-ons for this domain." else "Resumed site add-ons for this domain.",
                ),
            )
        }
    }

    fun launchElementPicker(webView: WebView?) {
        val wv = webView ?: return
        val script = runCatching {
            context.assets.open("js/element_picker.js").bufferedReader().use { it.readText() }
        }.getOrNull() ?: return
        wv.evaluateJavascript(script, null)
    }

    private val tabManager = TabManager(
        store = if (isIncognito) InMemoryTabPersistenceStore() else RoomTabPersistenceStore(database.tabDao()),
        isIncognitoSession = isIncognito,
    )

    val webViewPool = WebViewPool(
        context = context,
        maxLiveInstances = 5,
        onStateEvicted = { tabId, bytes ->
            tabManager.updateHistorySnapshot(tabId, bytes)
        },
    )

    private val _uiState = MutableStateFlow(BrowserUiState(isIncognito = isIncognito))
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _events = MutableSharedFlow<BrowserEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<BrowserEvent> = _events.asSharedFlow()

    private var initialized = false

    init {
        viewModelScope.launch {
            settingsStore.settingsFlow.collect { s ->
                _settings.value = s
            }
        }
        viewModelScope.launch {
            tabManager.tabs.collect { tabs ->
                _uiState.update { it.copy(tabs = tabs) }
            }
        }
        viewModelScope.launch {
            tabManager.activeTabId.collect { id ->
                _uiState.update { it.copy(activeTabId = id) }
            }
        }
        viewModelScope.launch {
            tabManager.webWorkers.collect { workers ->
                _uiState.update { it.copy(webWorkers = workers) }
            }
        }
        viewModelScope.launch {
            loadUrlToAppRules()
        }
    }

    fun initialize(initialUrl: String? = null) {
        if (initialized) {
            if (!initialUrl.isNullOrBlank()) {
                openUrlInNewTab(initialUrl, select = true)
            }
            return
        }
        initialized = true
        viewModelScope.launch {
            val s = settingsStore.settingsFlow.first()
            _settings.value = s
            val home = s.browserHomeUrl.ifBlank { "about:blank" }
            if (!initialUrl.isNullOrBlank()) {
                tabManager.restoreTabs(s.browserRestoreTabsOnStart, home)
                openUrlInNewTab(initialUrl, select = true)
            } else {
                tabManager.restoreTabs(s.browserRestoreTabsOnStart, home)
            }
        }
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsStore.update(transform)
        }
    }

    fun getOrCreateWebView(tabId: String, isSystemDark: Boolean): WebView {
        val tab = tabManager.tabs.value.firstOrNull { it.id == tabId }
        val s = _settings.value
        val snapshot = tabManager.getHistorySnapshot(tabId)
        val view = webViewPool.getOrCreate(
            tabId = tabId,
            restoreStateBytes = snapshot,
        ) { wv ->
            WebViewConfigurator.applySettings(
                webView = wv,
                settings = s,
                isSystemDarkTheme = isSystemDark,
                isIncognito = isIncognito || (tab?.isIncognito == true),
                isDesktopMode = tab?.isDesktopMode == true,
            )
            wv.addJavascriptInterface(userScriptBridge, "AriaBoostUserScriptBridge")
            wv.webViewClient = BrowserWebViewClient(
                interceptors = listOf(adblockInterceptor) + interceptors,
                jsInjector = jsInjector,
                onPageStartedCallback = { url ->
                    tabManager.onPageStarted(tabId, url)
                },
                onPageFinishedCallback = { url, title, canGoBack, canGoForward ->
                    viewModelScope.launch {
                        tabManager.onPageFinished(tabId, url, title, canGoBack, canGoForward)
                        val w = _uiState.value.activeTab?.webWorkerCount ?: 0
                        if (w >= 4 && _settings.value.browserWebWorkerWarningEnabled) {
                            _events.emit(BrowserEvent.Message("This page started $w Web Workers."))
                        }
                    }
                },
                onExternalSchemeCallback = { url ->
                    handleExternalOrAppMapping(url)
                },
                onWorkerCountCallback = { count ->
                    tabManager.reportWebWorkerCount(tabId, count)
                },
                forceSelectionEnabled = { _settings.value.browserForceSelectionCopyPaste },
                isTabMuted = { tabManager.tabs.value.firstOrNull { it.id == tabId }?.isMuted == true },
                monitorWorkers = { _settings.value.browserWebWorkerWarningEnabled },
            )
            wv.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                viewModelScope.launch {
                    val fileName = android.webkit.URLUtil.guessFileName(url, contentDisposition, mimeType)
                    _uiState.update { it.copy(capturedDownloadCount = it.capturedDownloadCount + 1) }
                    _events.emit(
                        BrowserEvent.DownloadRequested(
                            url = url,
                            suggestedFilename = fileName,
                            mimeType = mimeType,
                            userAgent = userAgent,
                            contentDisposition = contentDisposition,
                            skipEditor = _settings.value.browserSkipEditorWebsiteDownload,
                        ),
                    )
                    if (_settings.value.browserCloseTabAfterDownloadCapture) {
                        closeTab(tabId)
                    }
                }
            }
        }
        return view
    }

    fun applySettingsToActiveWebView(isSystemDark: Boolean) {
        val active = tabManager.activeTab ?: return
        val wv = webViewPool.getIfLive(active.id) ?: return
        WebViewConfigurator.applySettings(
            webView = wv,
            settings = _settings.value,
            isSystemDarkTheme = isSystemDark,
            isIncognito = isIncognito || active.isIncognito,
            isDesktopMode = active.isDesktopMode,
        )
    }

    fun onWebViewProgress(tabId: String, progress: Int) {
        viewModelScope.launch {
            tabManager.updateTabMetadata(
                tabId = tabId,
                progress = progress.coerceIn(0, 100),
                isLoading = progress in 1..99,
            )
        }
    }

    fun onWebViewTitle(tabId: String, title: String) {
        if (title.isBlank()) return
        viewModelScope.launch {
            tabManager.updateTabMetadata(tabId = tabId, title = title)
        }
    }

    private fun activeSearchTemplate(): String {
        val s = _settings.value
        val engineId = if (isIncognito) s.browserSearchEngineIncognito else s.browserSearchEngineNormal
        val engine = SearchEngineId.fromId(engineId)
        return if (engine == SearchEngineId.CUSTOM) {
            s.browserCustomSearchTemplate.trim().ifBlank { SearchEngineId.GOOGLE.queryUrlTemplate }
        } else {
            engine.queryUrlTemplate
        }
    }

    fun loadUrlInActiveTab(rawInput: String) {
        val url = UrlFormatter.normalizeInput(rawInput, activeSearchTemplate())
        val active = tabManager.activeTab ?: return
        if (handleExternalOrAppMapping(url)) return
        val wv = webViewPool.getIfLive(active.id)
        if (wv != null) {
            wv.loadUrl(url)
        } else {
            viewModelScope.launch {
                tabManager.updateTabMetadata(active.id, url = url)
            }
        }
        _uiState.update { it.copy(isAddressBarFocused = false) }
    }

    fun openUrlInNewTab(url: String, select: Boolean = !_settings.value.browserOpenNewTabsBackground) {
        viewModelScope.launch {
            val normalized = UrlFormatter.normalizeInput(url, activeSearchTemplate())
            val created = tabManager.createTab(url = normalized, select = select, isIncognito = isIncognito)
            webViewPool.getIfLive(created.id)?.loadUrl(normalized)
        }
    }

    fun requestNewTabWithPolicy(url: String) {
        if (_settings.value.browserAskNewTabsOpen) {
            _uiState.update { it.copy(pendingNewTabUrl = url) }
        } else {
            openUrlInNewTab(url)
        }
    }

    fun confirmPendingNewTab(open: Boolean) {
        val url = _uiState.value.pendingNewTabUrl
        _uiState.update { it.copy(pendingNewTabUrl = null) }
        if (open && url != null) {
            openUrlInNewTab(url)
        }
    }

    fun selectTab(tabId: String) {
        val oldId = tabManager.activeTabId.value
        if (oldId != null && oldId != tabId) {
            tabManager.updateHistorySnapshot(oldId, webViewPool.snapshotTab(oldId))
        }
        tabManager.selectTab(tabId)
        webViewPool.pauseAllExcept(tabId, _settings.value.browserPauseJsOnBackgroundTab)
        _uiState.update { it.copy(isTabDrawerOpen = false) }
    }

    fun cycleTab(offset: Int) {
        val currentId = tabManager.activeTabId.value ?: return
        val nextId = tabManager.getAdjacentTabId(currentId, offset) ?: return
        selectTab(nextId)
    }

    fun cloneTab(tabId: String) {
        viewModelScope.launch {
            tabManager.updateHistorySnapshot(tabId, webViewPool.snapshotTab(tabId))
            tabManager.cloneTab(tabId, select = true)
            _uiState.update { it.copy(isTabDrawerOpen = false) }
        }
    }

    fun closeTab(tabId: String) {
        viewModelScope.launch {
            val bytes = webViewPool.remove(tabId, destroy = true)
            tabManager.updateHistorySnapshot(tabId, bytes)
            val token = tabManager.closeTab(
                tabId = tabId,
                snackbarDurationMs = _settings.value.browserTabClosedSnackbarDurationMs,
                ensureNotEmptyUrl = _settings.value.browserHomeUrl.ifBlank { "about:blank" },
            )
            if (token != null && _settings.value.browserShowTabClosedUndo) {
                _events.emit(BrowserEvent.TabClosedUndo(token))
            }
        }
    }

    fun undoCloseTab(token: TabUndoToken) {
        viewModelScope.launch {
            tabManager.undoClose(token)
        }
    }

    fun closeOtherTabs(keepTabId: String) {
        viewModelScope.launch {
            tabManager.tabs.value
                .filter { it.id != keepTabId }
                .forEach { webViewPool.remove(it.id, destroy = true) }
            tabManager.closeOtherTabs(keepTabId)
        }
    }

    fun closeAllTabs() {
        viewModelScope.launch {
            webViewPool.destroyAll()
            tabManager.closeAllTabs(ensureNotEmptyUrl = _settings.value.browserHomeUrl.ifBlank { "about:blank" })
        }
    }

    fun moveTab(fromIndex: Int, toIndex: Int) {
        viewModelScope.launch {
            tabManager.moveTab(fromIndex, toIndex)
        }
    }

    fun reloadTab(tabId: String) {
        webViewPool.getIfLive(tabId)?.reload()
    }

    fun reloadAllTabs() {
        tabManager.tabs.value.forEach { tab ->
            if (!tab.isLazy) webViewPool.getIfLive(tab.id)?.reload()
        }
        viewModelScope.launch { _events.emit(BrowserEvent.Message("Reloading open tabs")) }
    }

    fun loadAllLazyTabs() {
        val loaded = tabManager.loadAllLazyTabs()
        viewModelScope.launch {
            _events.emit(BrowserEvent.Message("Marked ${loaded.size} lazy tab(s) for loading"))
        }
    }

    fun toggleMuteTab(tabId: String) {
        viewModelScope.launch {
            val muted = tabManager.toggleMute(tabId)
            webViewPool.getIfLive(tabId)?.evaluateJavascript(BrowserJsInjector.muteMediaJs(muted), null)
        }
    }

    fun toggleDesktopModeForActiveTab(isSystemDark: Boolean) {
        val active = tabManager.activeTab ?: return
        viewModelScope.launch {
            val next = tabManager.toggleDesktopMode(active.id)
            applySettingsToActiveWebView(isSystemDark)
            webViewPool.getIfLive(active.id)?.reload()
            _events.emit(BrowserEvent.Message(if (next) "Desktop site ON" else "Desktop site OFF"))
        }
    }

    fun goBack(): Boolean {
        val active = tabManager.activeTab ?: return false
        val wv = webViewPool.getIfLive(active.id)
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
            return true
        }
        return false
    }

    fun goForward(): Boolean {
        val active = tabManager.activeTab ?: return false
        val wv = webViewPool.getIfLive(active.id)
        if (wv != null && wv.canGoForward()) {
            wv.goForward()
            return true
        }
        return false
    }

    fun handleBackPress() {
        if (_uiState.value.isFindInPageActive) {
            setFindInPageActive(false)
            return
        }
        if (_uiState.value.isTabDrawerOpen) {
            setTabDrawerOpen(false)
            return
        }
        if (_uiState.value.isMenuOpen) {
            setMenuOpen(false)
            return
        }
        if (goBack()) return
        val active = tabManager.activeTab
        when (_settings.value.browserBackButtonAction) {
            BackButtonEmptyStackAction.DO_NOTHING -> Unit
            BackButtonEmptyStackAction.CLOSE_TAB_OR_EXIT -> {
                if (active != null && tabManager.tabs.value.size > 1) {
                    closeTab(active.id)
                } else {
                    viewModelScope.launch {
                        tabManager.persistAllTabsNow()
                        _events.emit(BrowserEvent.ReturnToDownloads)
                    }
                }
            }
            BackButtonEmptyStackAction.CLOSE_ALL_TABS_EXIT -> {
                viewModelScope.launch {
                    webViewPool.destroyAll()
                    tabManager.closeAllTabs(ensureNotEmptyUrl = null)
                    _events.emit(BrowserEvent.ExitBrowser)
                }
            }
            BackButtonEmptyStackAction.REMEMBER_AND_EXIT -> {
                viewModelScope.launch {
                    persistAllSnapshots()
                    _events.emit(BrowserEvent.ExitBrowser)
                }
            }
            BackButtonEmptyStackAction.RETURN_TO_DOWNLOADS -> {
                viewModelScope.launch {
                    persistAllSnapshots()
                    _events.emit(BrowserEvent.ReturnToDownloads)
                }
            }
        }
    }

    fun handleBackLongPress() {
        when (_settings.value.browserBackButtonLongPressAction) {
            BackButtonLongPressAction.DEFAULT -> showUrlStackForActiveTab()
            BackButtonLongPressAction.CLOSE_TAB -> tabManager.activeTab?.let { closeTab(it.id) }
            BackButtonLongPressAction.CLOSE_OTHER_TABS -> tabManager.activeTab?.let { closeOtherTabs(it.id) }
            BackButtonLongPressAction.CLOSE_ALL_TABS -> closeAllTabs()
            BackButtonLongPressAction.CLOSE_ALL_TABS_EXIT -> {
                viewModelScope.launch {
                    webViewPool.destroyAll()
                    tabManager.closeAllTabs(ensureNotEmptyUrl = null)
                    _events.emit(BrowserEvent.ExitBrowser)
                }
            }
            BackButtonLongPressAction.REMEMBER_AND_EXIT -> {
                viewModelScope.launch {
                    persistAllSnapshots()
                    _events.emit(BrowserEvent.ExitBrowser)
                }
            }
            BackButtonLongPressAction.SHOW_URL_STACK -> showUrlStackForActiveTab()
            BackButtonLongPressAction.RETURN_TO_DOWNLOADS -> {
                viewModelScope.launch {
                    persistAllSnapshots()
                    _events.emit(BrowserEvent.ReturnToDownloads)
                }
            }
            BackButtonLongPressAction.RELOAD_ALL_TABS -> reloadAllTabs()
            BackButtonLongPressAction.LOAD_ALL_LAZY_TABS -> loadAllLazyTabs()
        }
    }

    fun showUrlStackForActiveTab() {
        val active = tabManager.activeTab ?: return
        val wv = webViewPool.getIfLive(active.id) ?: return
        val list = wv.copyBackForwardList()
        val items = (0 until list.size).mapNotNull { i ->
            val item = list.getItemAtIndex(i) ?: return@mapNotNull null
            HistoryStackItem(
                index = i,
                url = item.url.orEmpty(),
                title = item.title.orEmpty(),
                isCurrent = i == list.currentIndex,
            )
        }.reversed()
        _uiState.update { it.copy(urlStackItems = items, showUrlStackDialog = true) }
    }

    fun navigateToHistoryIndex(targetIndex: Int) {
        val active = tabManager.activeTab ?: return
        val wv = webViewPool.getIfLive(active.id) ?: return
        val list = wv.copyBackForwardList()
        val delta = targetIndex - list.currentIndex
        if (delta != 0 && wv.canGoBackOrForward(delta)) {
            wv.goBackOrForward(delta)
        }
        _uiState.update { it.copy(showUrlStackDialog = false) }
    }

    fun dismissUrlStack() {
        _uiState.update { it.copy(showUrlStackDialog = false) }
    }

    // Tab multi-select + range selection
    fun toggleTabSelection(tabId: String) {
        _uiState.update { state ->
            val next = state.selectedTabIds.toMutableSet()
            if (!next.add(tabId)) next.remove(tabId)
            state.copy(selectedTabIds = next, rangeAnchorTabId = tabId)
        }
    }

    fun selectTabRangeTo(targetTabId: String) {
        _uiState.update { state ->
            val ordered = state.filteredTabs
            val anchorId = state.rangeAnchorTabId ?: targetTabId
            val startIdx = ordered.indexOfFirst { it.id == anchorId }
            val endIdx = ordered.indexOfFirst { it.id == targetTabId }
            if (startIdx == -1 || endIdx == -1) return@update state
            val range = if (startIdx <= endIdx) startIdx..endIdx else endIdx..startIdx
            val next = state.selectedTabIds.toMutableSet()
            ordered.slice(range).forEach { next.add(it.id) }
            state.copy(selectedTabIds = next, rangeAnchorTabId = targetTabId)
        }
    }

    fun selectAllVisibleTabs() {
        _uiState.update { state ->
            state.copy(selectedTabIds = state.filteredTabs.map { it.id }.toSet())
        }
    }

    fun clearTabSelection() {
        _uiState.update { it.copy(selectedTabIds = emptySet(), rangeAnchorTabId = null) }
    }

    fun closeSelectedTabs() {
        val ids = _uiState.value.selectedTabIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ids.forEach { webViewPool.remove(it, destroy = true) }
            tabManager.closeMultipleTabs(ids, ensureNotEmptyUrl = _settings.value.browserHomeUrl.ifBlank { "about:blank" })
            clearTabSelection()
        }
    }

    fun reloadSelectedTabs() {
        _uiState.value.selectedTabIds.forEach { id ->
            webViewPool.getIfLive(id)?.reload()
        }
        clearTabSelection()
    }

    fun copyAllTabLinks() {
        val links = tabManager.getAllTabUrls().joinToString("\n")
        viewModelScope.launch {
            if (links.isNotBlank()) {
                _events.emit(BrowserEvent.CopyText("All tab links", links))
                _events.emit(BrowserEvent.Message("Copied ${tabManager.tabs.value.size} link(s)"))
            }
        }
    }

    // Find in page
    fun setFindInPageActive(active: Boolean) {
        _uiState.update {
            it.copy(
                isFindInPageActive = active,
                findQuery = if (!active) "" else it.findQuery,
                findMatchIndex = 0,
                findMatchCount = 0,
            )
        }
        if (!active) {
            tabManager.activeTab?.let { webViewPool.getIfLive(it.id)?.clearMatches() }
        }
    }

    fun updateFindQuery(query: String) {
        _uiState.update { it.copy(findQuery = query) }
        val active = tabManager.activeTab ?: return
        val wv = webViewPool.getIfLive(active.id) ?: return
        if (query.isBlank()) {
            wv.clearMatches()
            _uiState.update { it.copy(findMatchIndex = 0, findMatchCount = 0) }
        } else {
            wv.setFindListener { activeOrdinal, numberOfMatches, _ ->
                _uiState.update {
                    it.copy(
                        findMatchIndex = if (numberOfMatches > 0) activeOrdinal + 1 else 0,
                        findMatchCount = numberOfMatches,
                    )
                }
            }
            wv.findAllAsync(query)
        }
    }

    fun findNext(forward: Boolean) {
        val active = tabManager.activeTab ?: return
        webViewPool.getIfLive(active.id)?.findNext(forward)
    }

    // Page source
    fun viewActivePageSource() {
        val active = tabManager.activeTab ?: return
        val wv = webViewPool.getIfLive(active.id) ?: return
        wv.evaluateJavascript("(function(){return document.documentElement.outerHTML;})();") { raw ->
            val decoded = decodeJsString(raw)
            _uiState.update {
                it.copy(
                    showPageSourceDialog = true,
                    pageSourceTitle = "Source: ${active.title.ifBlank { active.url }}",
                    pageSourceContent = decoded,
                )
            }
        }
    }

    fun viewAllPageSources() {
        val liveTabs = tabManager.tabs.value.filter { webViewPool.getIfLive(it.id) != null }
        if (liveTabs.isEmpty()) return
        val collected = StringBuilder()
        var remaining = liveTabs.size
        liveTabs.forEach { tab ->
            val wv = webViewPool.getIfLive(tab.id)!!
            wv.evaluateJavascript("(function(){return document.documentElement.outerHTML;})();") { raw ->
                collected.append("<!-- === ").append(tab.url).append(" === -->\n")
                collected.append(decodeJsString(raw)).append("\n\n")
                remaining--
                if (remaining == 0) {
                    _uiState.update {
                        it.copy(
                            showPageSourceDialog = true,
                            pageSourceTitle = "All sources (${liveTabs.size} tabs)",
                            pageSourceContent = collected.toString(),
                        )
                    }
                }
            }
        }
    }

    fun dismissPageSource() {
        _uiState.update { it.copy(showPageSourceDialog = false, pageSourceContent = "") }
    }

    // UI toggles
    fun setTabDrawerOpen(open: Boolean) {
        _uiState.update { it.copy(isTabDrawerOpen = open, isMenuOpen = false) }
    }

    fun setMenuOpen(open: Boolean) {
        _uiState.update { it.copy(isMenuOpen = open, isTabDrawerOpen = false) }
    }

    fun setTabSearchQuery(query: String) {
        _uiState.update { it.copy(tabSearchQuery = query) }
    }

    fun setAddressBarFocused(focused: Boolean, initialText: String? = null) {
        _uiState.update {
            it.copy(
                isAddressBarFocused = focused,
                urlInput = initialText ?: it.urlInput,
            )
        }
    }

    fun setUrlInput(value: String) {
        _uiState.update { it.copy(urlInput = value) }
    }

    fun setFullscreenChromeHidden(hidden: Boolean) {
        _uiState.update { it.copy(isFullscreenChromeHidden = hidden) }
    }

    fun toggleHandMode() {
        _uiState.update { it.copy(isHandModeActive = !it.isHandModeActive) }
    }

    fun openPreview(url: String, bypassInterceptors: Boolean = false) {
        _uiState.update { it.copy(previewUrl = url, previewBypassInterceptors = bypassInterceptors) }
    }

    fun closePreview() {
        _uiState.update { it.copy(previewUrl = null, previewBypassInterceptors = false) }
    }

    fun setShowQrScanner(show: Boolean) { _uiState.update { it.copy(showQrScanner = show) } }
    fun setShowWebWorkersSheet(show: Boolean) { _uiState.update { it.copy(showWebWorkersSheet = show) } }
    fun setShowShortcutStripSettings(show: Boolean) { _uiState.update { it.copy(showShortcutStripSettings = show) } }
    fun setShowUrlToAppScreen(show: Boolean) { _uiState.update { it.copy(showUrlToAppScreen = show) } }
    fun setShowTextSizeDialog(show: Boolean) { _uiState.update { it.copy(showTextSizeDialog = show) } }
    fun setShowSavePdfDialog(show: Boolean) { _uiState.update { it.copy(showSavePdfDialog = show) } }
    fun setShowRenderingDialog(show: Boolean) { _uiState.update { it.copy(showRenderingDialog = show) } }
    fun setShowEncodingDialog(show: Boolean) { _uiState.update { it.copy(showEncodingDialog = show) } }
    fun setShowBrowserSettings(show: Boolean) { _uiState.update { it.copy(showBrowserSettings = show) } }
    fun dismissExternalAppPrompt() { _uiState.update { it.copy(pendingExternalAppPrompt = null) } }

    fun confirmExternalAppLaunch(prompt: ExternalAppPrompt) {
        _uiState.update { it.copy(pendingExternalAppPrompt = null) }
        viewModelScope.launch {
            _events.emit(BrowserEvent.LaunchExternalApp(prompt.url, prompt.packages))
        }
    }

    fun handleShortcut(shortcut: BrowserShortcut, isSystemDark: Boolean) {
        val active = tabManager.activeTab
        when (shortcut) {
            BrowserShortcut.BACK -> goBack()
            BrowserShortcut.FORWARD -> goForward()
            BrowserShortcut.RELOAD -> active?.let { reloadTab(it.id) }
            BrowserShortcut.HOME -> loadUrlInActiveTab(_settings.value.browserHomeUrl.ifBlank { "about:blank" })
            BrowserShortcut.DOWNLOADS -> viewModelScope.launch {
                persistAllSnapshots()
                _events.emit(BrowserEvent.ReturnToDownloads)
            }
            BrowserShortcut.TABS -> setTabDrawerOpen(true)
            BrowserShortcut.MENU -> setMenuOpen(true)
            BrowserShortcut.NEW_TAB -> openUrlInNewTab(_settings.value.browserHomeUrl.ifBlank { "about:blank" }, select = true)
            BrowserShortcut.INCOGNITO -> viewModelScope.launch { _events.emit(BrowserEvent.OpenInIncognitoWindow(null)) }
            BrowserShortcut.FIND -> setFindInPageActive(true)
            BrowserShortcut.DESKTOP -> toggleDesktopModeForActiveTab(isSystemDark)
            BrowserShortcut.DARK_MODE -> {
                val next = when (_settings.value.browserDarkMode) {
                    com.ariaboost.app.component.settings.BrowserDarkMode.ALWAYS_ON -> com.ariaboost.app.component.settings.BrowserDarkMode.ALWAYS_OFF
                    else -> com.ariaboost.app.component.settings.BrowserDarkMode.ALWAYS_ON
                }
                updateSettings { it.copy(browserDarkMode = next) }
            }
            BrowserShortcut.SHARE -> active?.let {
                viewModelScope.launch { _events.emit(BrowserEvent.ShareText(it.title.ifBlank { "Share link" }, it.url)) }
            }
            BrowserShortcut.COPY_URL -> active?.let {
                viewModelScope.launch {
                    _events.emit(BrowserEvent.CopyText("URL", it.url))
                    _events.emit(BrowserEvent.Message("Copied link"))
                }
            }
            BrowserShortcut.QR_SCAN -> setShowQrScanner(true)
            BrowserShortcut.HAND_MODE -> toggleHandMode()
            BrowserShortcut.FULLSCREEN -> {
                val next = !_settings.value.browserFullscreen
                updateSettings { it.copy(browserFullscreen = next) }
                setFullscreenChromeHidden(next)
            }
            BrowserShortcut.MUTE -> active?.let { toggleMuteTab(it.id) }
            BrowserShortcut.SAVE_PDF -> setShowSavePdfDialog(true)
            BrowserShortcut.PRINT -> active?.let {
                viewModelScope.launch { _events.emit(BrowserEvent.PrintCurrentPage(it.title.ifBlank { "AriaBoost page" })) }
            }
            BrowserShortcut.BOOKMARKS -> viewModelScope.launch { _events.emit(BrowserEvent.Message("Bookmarks coming in Phase 7")) }
            BrowserShortcut.DNS -> viewModelScope.launch { _events.emit(BrowserEvent.Message("DNS toggle hooked for Phase 11")) }
            BrowserShortcut.USERSCRIPTS -> viewModelScope.launch { _events.emit(BrowserEvent.Message("Userscripts hooked for Phase 10")) }
            BrowserShortcut.TRANSLATE -> viewModelScope.launch { _events.emit(BrowserEvent.Message("Page translator hooked for Phase 11")) }
        }
    }

    // Domain-to-app mapping CRUD
    private suspend fun loadUrlToAppRules() {
        if (isIncognito) {
            _uiState.update { it.copy(urlToAppRules = UrlToAppMatcher.DEFAULT_RULES) }
            return
        }
        val dao = database.urlToAppMappingDao()
        var rows = dao.getAllMappings()
        if (rows.isEmpty()) {
            val defaults = UrlToAppMatcher.DEFAULT_RULES.map {
                UrlToAppMappingEntity(it.pattern, it.packages.joinToString(","), it.enabled, it.priority)
            }
            dao.upsertAll(defaults)
            rows = dao.getAllMappings()
        }
        _uiState.update {
            it.copy(
                urlToAppRules = rows.map { e ->
                    UrlToAppRule(e.pattern, e.packageList(), e.enabled, e.priority)
                },
            )
        }
    }

    fun upsertUrlToAppRule(rule: UrlToAppRule) {
        viewModelScope.launch {
            if (!isIncognito) {
                database.urlToAppMappingDao().upsert(
                    UrlToAppMappingEntity(rule.pattern.trim(), rule.packages.joinToString(","), rule.enabled, rule.priority),
                )
            }
            loadUrlToAppRules()
        }
    }

    fun deleteUrlToAppRule(pattern: String) {
        viewModelScope.launch {
            if (!isIncognito) database.urlToAppMappingDao().delete(pattern)
            loadUrlToAppRules()
        }
    }

    fun resetUrlToAppRules() {
        viewModelScope.launch {
            if (!isIncognito) {
                database.urlToAppMappingDao().deleteAll()
            }
            loadUrlToAppRules()
        }
    }

    fun importUrlToAppRules(raw: String) {
        viewModelScope.launch {
            val parsed = runCatching { UrlToAppMatcher.importFromJson(raw) }
                .getOrElse { UrlToAppMatcher.importFromTxt(raw) }
            if (parsed.isEmpty()) {
                _events.emit(BrowserEvent.Message("No valid rules found"))
                return@launch
            }
            if (!isIncognito) {
                database.urlToAppMappingDao().upsertAll(
                    parsed.map { UrlToAppMappingEntity(it.pattern, it.packages.joinToString(","), it.enabled, it.priority) },
                )
            }
            loadUrlToAppRules()
            _events.emit(BrowserEvent.Message("Imported ${parsed.size} rule(s)"))
        }
    }

    fun handleExternalOrAppMapping(url: String): Boolean {
        val match = UrlToAppMatcher.match(url, _uiState.value.urlToAppRules)
        if (match != null) {
            _uiState.update { it.copy(pendingExternalAppPrompt = ExternalAppPrompt(url, match.packages)) }
            return true
        }
        return false
    }

    fun emitMessage(text: String) {
        viewModelScope.launch { _events.emit(BrowserEvent.Message(text)) }
    }

    fun emitCopy(label: String, text: String) {
        viewModelScope.launch { _events.emit(BrowserEvent.CopyText(label, text)) }
    }

    fun emitShare(title: String, text: String) {
        viewModelScope.launch { _events.emit(BrowserEvent.ShareText(title, text)) }
    }

    fun emitDownload(url: String, fileName: String? = null) {
        viewModelScope.launch {
            _events.emit(
                BrowserEvent.DownloadRequested(
                    url = url,
                    suggestedFilename = fileName,
                    skipEditor = _settings.value.browserSkipEditorImageDownload,
                ),
            )
        }
    }

    suspend fun persistAllSnapshots() {
        if (isIncognito) return
        webViewPool.snapshotAll().forEach { (id, bytes) ->
            tabManager.updateHistorySnapshot(id, bytes)
        }
        tabManager.persistAllTabsNow()
    }

    private fun decodeJsString(raw: String?): String {
        if (raw.isNullOrBlank() || raw == "null") return ""
        return runCatching {
            org.json.JSONTokener(raw).nextValue() as? String ?: raw
        }.getOrDefault(raw)
    }

    override fun onCleared() {
        webViewPool.destroyAll()
        super.onCleared()
    }
}
