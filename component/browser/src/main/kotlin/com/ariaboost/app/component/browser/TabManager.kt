package com.ariaboost.app.component.browser

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

interface TabPersistenceStore {
    suspend fun loadTabs(): List<TabEntity>
    suspend fun saveTab(tab: TabEntity)
    suspend fun saveTabs(tabs: List<TabEntity>)
    suspend fun deleteTab(id: String)
    suspend fun clearAll()
}

class RoomTabPersistenceStore(private val dao: TabDao) : TabPersistenceStore {
    override suspend fun loadTabs(): List<TabEntity> = dao.getAllTabs()
    override suspend fun saveTab(tab: TabEntity) = dao.upsertTab(tab)
    override suspend fun saveTabs(tabs: List<TabEntity>) = dao.upsertTabs(tabs)
    override suspend fun deleteTab(id: String) = dao.deleteTab(id)
    override suspend fun clearAll() = dao.deleteAllTabs()
}

class InMemoryTabPersistenceStore : TabPersistenceStore {
    private val map = LinkedHashMap<String, TabEntity>()
    override suspend fun loadTabs(): List<TabEntity> = map.values.sortedBy { it.orderIndex }
    override suspend fun saveTab(tab: TabEntity) { map[tab.id] = tab }
    override suspend fun saveTabs(tabs: List<TabEntity>) { tabs.forEach { map[it.id] = it } }
    override suspend fun deleteTab(id: String) { map.remove(id) }
    override suspend fun clearAll() { map.clear() }
}

/**
 * Manages unlimited normal and Incognito tabs with lazy restoration, cloning, reordering,
 * mute state, page-load timing, undo tokens, and excessive Web Worker monitoring.
 *
 * Incognito tabs are strictly held in memory and never persisted to disk.
 */
class TabManager(
    private val store: TabPersistenceStore,
    private val isIncognitoSession: Boolean = false,
) {
    private val _tabs = MutableStateFlow<List<TabUiModel>>(emptyList())
    val tabs: StateFlow<List<TabUiModel>> = _tabs.asStateFlow()

    private val _activeTabId = MutableStateFlow<String?>(null)
    val activeTabId: StateFlow<String?> = _activeTabId.asStateFlow()

    private val _lastUndoToken = MutableStateFlow<TabUndoToken?>(null)
    val lastUndoToken: StateFlow<TabUndoToken?> = _lastUndoToken.asStateFlow()

    private val _webWorkers = MutableStateFlow<List<WebWorkerSnapshot>>(emptyList())
    val webWorkers: StateFlow<List<WebWorkerSnapshot>> = _webWorkers.asStateFlow()

    private val historySnapshots = mutableMapOf<String, ByteArray>()
    private val pageLoadStartTimes = mutableMapOf<String, Long>()

    val activeTab: TabUiModel?
        get() = _tabs.value.firstOrNull { it.id == _activeTabId.value }

    suspend fun restoreTabs(restoreEnabled: Boolean, defaultHomeUrl: String = "about:blank"): TabUiModel {
        if (isIncognitoSession || !restoreEnabled) {
            return createTab(url = defaultHomeUrl, select = true, isIncognito = isIncognitoSession)
        }
        val persisted = store.loadTabs().sortedBy { it.orderIndex }
        if (persisted.isEmpty()) {
            return createTab(url = defaultHomeUrl, select = true, isIncognito = false)
        }
        val models = persisted.mapIndexed { idx, entity ->
            entity.historyState?.let { historySnapshots[entity.id] = it }
            TabUiModel(
                id = entity.id,
                url = entity.url,
                title = entity.title,
                orderIndex = idx,
                isIncognito = false,
                isDesktopMode = entity.isDesktopMode,
                isMuted = entity.isMuted,
                isLazy = true,
                loadTimeMs = entity.loadTimeMs,
                lastActiveAt = entity.lastActiveAt,
            )
        }
        _tabs.value = models
        val mostRecent = models.maxByOrNull { it.lastActiveAt } ?: models.last()
        _activeTabId.value = mostRecent.id
        markTabLoaded(mostRecent.id)
        return mostRecent
    }

    suspend fun createTab(
        url: String = "about:blank",
        title: String = "",
        select: Boolean = true,
        isIncognito: Boolean = isIncognitoSession,
        isDesktopMode: Boolean = false,
    ): TabUiModel {
        val current = _tabs.value
        val newTab = TabUiModel(
            id = UUID.randomUUID().toString(),
            url = url,
            title = title,
            orderIndex = current.size,
            isIncognito = isIncognito,
            isDesktopMode = isDesktopMode,
            isLazy = false,
            lastActiveAt = System.currentTimeMillis(),
        )
        _tabs.value = current + newTab
        if (select || _activeTabId.value == null) {
            _activeTabId.value = newTab.id
        }
        persistIfNormal(newTab)
        return newTab
    }

    suspend fun cloneTab(tabId: String, select: Boolean = true): TabUiModel? {
        val sourceIndex = _tabs.value.indexOfFirst { it.id == tabId }
        if (sourceIndex == -1) return null
        val source = _tabs.value[sourceIndex]
        val newId = UUID.randomUUID().toString()
        historySnapshots[source.id]?.let { bytes ->
            historySnapshots[newId] = bytes.copyOf()
        }
        val cloned = source.copy(
            id = newId,
            isLazy = false,
            isLoading = false,
            progress = 0,
            lastActiveAt = System.currentTimeMillis(),
        )
        val mutable = _tabs.value.toMutableList()
        mutable.add((sourceIndex + 1).coerceAtMost(mutable.size), cloned)
        val reindexed = mutable.mapIndexed { idx, tab -> tab.copy(orderIndex = idx) }
        _tabs.value = reindexed
        if (select) {
            _activeTabId.value = cloned.id
        }
        persistAllNormal(reindexed)
        return cloned
    }

    fun selectTab(tabId: String) {
        val exists = _tabs.value.any { it.id == tabId }
        if (!exists) return
        _activeTabId.value = tabId
        val now = System.currentTimeMillis()
        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(isLazy = false, lastActiveAt = now) else it }
        }
    }

    fun markTabLoaded(tabId: String) {
        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(isLazy = false) else it }
        }
    }

    fun loadAllLazyTabs(): List<String> {
        val lazyIds = _tabs.value.filter { it.isLazy }.map { it.id }
        if (lazyIds.isNotEmpty()) {
            _tabs.update { list -> list.map { it.copy(isLazy = false) } }
        }
        return lazyIds
    }

    suspend fun closeTab(
        tabId: String,
        snackbarDurationMs: Int = 4000,
        ensureNotEmptyUrl: String? = "about:blank",
    ): TabUndoToken? {
        val list = _tabs.value
        val index = list.indexOfFirst { it.id == tabId }
        if (index == -1) return null
        val removed = list[index]
        val snapshot = historySnapshots.remove(tabId)
        val token = TabUndoToken(
            tab = removed,
            historyStateBytes = snapshot,
            originalIndex = index,
            durationMs = snackbarDurationMs,
        )
        _lastUndoToken.value = token
        val remaining = list.toMutableList().apply { removeAt(index) }
            .mapIndexed { idx, tab -> tab.copy(orderIndex = idx) }
        _tabs.value = remaining
        _webWorkers.update { it.filterNot { w -> w.tabId == tabId } }
        if (!removed.isIncognito) {
            store.deleteTab(tabId)
        }
        if (remaining.isEmpty()) {
            if (ensureNotEmptyUrl != null) {
                createTab(url = ensureNotEmptyUrl, select = true, isIncognito = isIncognitoSession)
            } else {
                _activeTabId.value = null
            }
        } else {
            if (_activeTabId.value == tabId) {
                val nextIndex = index.coerceAtMost(remaining.lastIndex)
                _activeTabId.value = remaining[nextIndex].id
            }
            persistAllNormal(remaining)
        }
        return token
    }

    suspend fun undoClose(token: TabUndoToken): TabUiModel {
        val mutable = _tabs.value.toMutableList()
        val insertIndex = token.originalIndex.coerceIn(0, mutable.size)
        mutable.add(insertIndex, token.tab)
        val reindexed = mutable.mapIndexed { idx, tab -> tab.copy(orderIndex = idx) }
        token.historyStateBytes?.let { historySnapshots[token.tab.id] = it }
        _tabs.value = reindexed
        _activeTabId.value = token.tab.id
        if (_lastUndoToken.value == token) {
            _lastUndoToken.value = null
        }
        persistAllNormal(reindexed)
        return token.tab
    }

    fun clearUndoToken() {
        _lastUndoToken.value = null
    }

    suspend fun closeOtherTabs(keepTabId: String) {
        val kept = _tabs.value.firstOrNull { it.id == keepTabId } ?: return
        val removed = _tabs.value.filter { it.id != keepTabId }
        removed.forEach {
            historySnapshots.remove(it.id)
            if (!it.isIncognito) store.deleteTab(it.id)
        }
        val updated = listOf(kept.copy(orderIndex = 0))
        _tabs.value = updated
        _activeTabId.value = kept.id
        _webWorkers.update { list -> list.filter { it.tabId == keepTabId } }
        persistAllNormal(updated)
    }

    suspend fun closeMultipleTabs(tabIds: Set<String>, ensureNotEmptyUrl: String? = "about:blank") {
        val remaining = _tabs.value.filterNot { it.id in tabIds }
            .mapIndexed { idx, tab -> tab.copy(orderIndex = idx) }
        tabIds.forEach { id ->
            historySnapshots.remove(id)
            if (!isIncognitoSession) store.deleteTab(id)
        }
        _tabs.value = remaining
        _webWorkers.update { list -> list.filterNot { it.tabId in tabIds } }
        if (remaining.isEmpty()) {
            if (ensureNotEmptyUrl != null) {
                createTab(url = ensureNotEmptyUrl, select = true, isIncognito = isIncognitoSession)
            } else {
                _activeTabId.value = null
            }
        } else {
            if (_activeTabId.value in tabIds) {
                _activeTabId.value = remaining.last().id
            }
            persistAllNormal(remaining)
        }
    }

    suspend fun closeAllTabs(ensureNotEmptyUrl: String? = "about:blank") {
        historySnapshots.clear()
        _webWorkers.value = emptyList()
        if (!isIncognitoSession) {
            store.clearAll()
        }
        _tabs.value = emptyList()
        _activeTabId.value = null
        if (ensureNotEmptyUrl != null) {
            createTab(url = ensureNotEmptyUrl, select = true, isIncognito = isIncognitoSession)
        }
    }

    suspend fun moveTab(fromIndex: Int, toIndex: Int) {
        val list = _tabs.value
        if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) return
        val mutable = list.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        val reindexed = mutable.mapIndexed { idx, tab -> tab.copy(orderIndex = idx) }
        _tabs.value = reindexed
        persistAllNormal(reindexed)
    }

    suspend fun updateTabMetadata(
        tabId: String,
        url: String? = null,
        title: String? = null,
        isLoading: Boolean? = null,
        progress: Int? = null,
        canGoBack: Boolean? = null,
        canGoForward: Boolean? = null,
    ) {
        var updatedTab: TabUiModel? = null
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id != tabId) {
                    tab
                } else {
                    tab.copy(
                        url = url ?: tab.url,
                        title = title ?: tab.title,
                        isLoading = isLoading ?: tab.isLoading,
                        progress = progress ?: tab.progress,
                        canGoBack = canGoBack ?: tab.canGoBack,
                        canGoForward = canGoForward ?: tab.canGoForward,
                    ).also { updatedTab = it }
                }
            }
        }
        updatedTab?.let { if (url != null || title != null) persistIfNormal(it) }
    }

    fun onPageStarted(tabId: String, url: String, startTimeMs: Long = System.currentTimeMillis()) {
        pageLoadStartTimes[tabId] = startTimeMs
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id == tabId) {
                    tab.copy(url = url, isLoading = true, isLazy = false, progress = 5)
                } else {
                    tab
                }
            }
        }
    }

    suspend fun onPageFinished(
        tabId: String,
        url: String,
        title: String,
        canGoBack: Boolean,
        canGoForward: Boolean,
        endTimeMs: Long = System.currentTimeMillis(),
    ) {
        val elapsed = pageLoadStartTimes.remove(tabId)?.let { (endTimeMs - it).coerceAtLeast(0L) }
        var updatedTab: TabUiModel? = null
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id == tabId) {
                    tab.copy(
                        url = url,
                        title = title.ifBlank { tab.title },
                        isLoading = false,
                        progress = 100,
                        canGoBack = canGoBack,
                        canGoForward = canGoForward,
                        loadTimeMs = elapsed ?: tab.loadTimeMs,
                    ).also { updatedTab = it }
                } else {
                    tab
                }
            }
        }
        updatedTab?.let { persistIfNormal(it) }
    }

    suspend fun toggleMute(tabId: String): Boolean {
        var nextMuted = false
        var updatedTab: TabUiModel? = null
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id == tabId) {
                    nextMuted = !tab.isMuted
                    tab.copy(isMuted = nextMuted).also { updatedTab = it }
                } else {
                    tab
                }
            }
        }
        updatedTab?.let { persistIfNormal(it) }
        return nextMuted
    }

    suspend fun toggleDesktopMode(tabId: String): Boolean {
        var nextDesktop = false
        var updatedTab: TabUiModel? = null
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id == tabId) {
                    nextDesktop = !tab.isDesktopMode
                    tab.copy(isDesktopMode = nextDesktop).also { updatedTab = it }
                } else {
                    tab
                }
            }
        }
        updatedTab?.let { persistIfNormal(it) }
        return nextDesktop
    }

    fun updateHistorySnapshot(tabId: String, bytes: ByteArray?) {
        if (bytes == null) {
            historySnapshots.remove(tabId)
        } else {
            historySnapshots[tabId] = bytes
        }
    }

    fun getHistorySnapshot(tabId: String): ByteArray? = historySnapshots[tabId]

    fun reportWebWorkerCount(tabId: String, count: Int) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(webWorkerCount = count) else it }
        }
        _webWorkers.update { existing ->
            val filtered = existing.filterNot { it.tabId == tabId }
            if (count > 0) {
                filtered + WebWorkerSnapshot(
                    tabId = tabId,
                    tabTitle = tab.title.ifBlank { tab.url },
                    url = tab.url,
                    workerCount = count,
                )
            } else {
                filtered
            }
        }
    }

    fun getAdjacentTabId(currentTabId: String, offset: Int): String? {
        val list = _tabs.value
        if (list.size <= 1) return null
        val index = list.indexOfFirst { it.id == currentTabId }
        if (index == -1) return null
        val next = (index + offset).mod(list.size)
        return list[next].id
    }

    fun getAllTabUrls(): List<String> = _tabs.value.map { it.url }.filter { it.isNotBlank() }

    suspend fun persistAllTabsNow() {
        if (isIncognitoSession) return
        persistAllNormal(_tabs.value)
    }

    private suspend fun persistIfNormal(tab: TabUiModel) {
        if (isIncognitoSession || tab.isIncognito) return
        store.saveTab(tab.toEntity())
    }

    private suspend fun persistAllNormal(tabs: List<TabUiModel>) {
        if (isIncognitoSession) return
        val normalTabs = tabs.filterNot { it.isIncognito }
        store.saveTabs(normalTabs.mapIndexed { idx, tab -> tab.copy(orderIndex = idx).toEntity() })
    }

    private fun TabUiModel.toEntity(): TabEntity = TabEntity(
        id = id,
        url = url,
        title = title,
        orderIndex = orderIndex,
        isDesktopMode = isDesktopMode,
        isMuted = isMuted,
        historyState = historySnapshots[id],
        loadTimeMs = loadTimeMs,
        lastActiveAt = lastActiveAt,
    )
}
