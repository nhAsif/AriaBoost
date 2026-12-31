package com.ariaboost.app.feature.grabber

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.ariaboost.app.component.downloads.AddDownloadRequest
import com.ariaboost.app.component.extractors.CloudAuthStore
import com.ariaboost.app.component.extractors.CloudExtractResult
import com.ariaboost.app.component.extractors.CloudFileEntry
import com.ariaboost.app.component.extractors.CrawlConfig
import com.ariaboost.app.component.extractors.CrawlProgress
import com.ariaboost.app.component.extractors.DropboxExtractor
import com.ariaboost.app.component.extractors.GoogleDriveExtractor
import com.ariaboost.app.component.extractors.GrabbedItem
import com.ariaboost.app.component.extractors.GrabbedItemType
import com.ariaboost.app.component.extractors.GrabberFilter
import com.ariaboost.app.component.extractors.GrabberSortField
import com.ariaboost.app.component.extractors.MegaExtractor
import com.ariaboost.app.component.extractors.SocialMediaItem
import com.ariaboost.app.component.extractors.SocialPostExtractor
import com.ariaboost.app.component.extractors.WebsiteCrawler
import com.ariaboost.app.integration.downloadengine.DownloadRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

data class GrabberUiState(
    val urlInput: String = "",
    val maxDepth: Int = 1,
    val threadCount: Int = 4,
    val skipExistingUrls: Boolean = false,
    val skipExistingFiles: Boolean = false,
    val allItems: List<GrabbedItem> = emptyList(),
    val visibleItems: List<GrabbedItem> = emptyList(),
    val filter: GrabberFilter = GrabberFilter(),
    val progress: CrawlProgress = CrawlProgress(),
    val showDepthDialog: Boolean = false,
    val showFilterDialog: Boolean = false,
    val showDropboxTokenDialog: Boolean = false,
    val showMegaLoginDialog: Boolean = false,
    val cloudFolderDialog: CloudExtractResult.Folder? = null,
    val socialItemsDialog: List<SocialMediaItem>? = null,
    val socialTitle: String = "Social Media",
    val errorBanner: String? = null,
    val hasDropboxToken: Boolean = false,
    val hasMegaSession: Boolean = false,
    val hasGoogleDriveToken: Boolean = false,
) {
    val selectedCount: Int get() = visibleItems.count { it.selected }
}

sealed interface GrabberEvent {
    data class Message(val text: String) : GrabberEvent
    data class ExportText(val title: String, val content: String) : GrabberEvent
}

class GrabberViewModel(
    private val repository: DownloadRepository,
    private val authStore: CloudAuthStore,
) : ViewModel() {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val driveExtractor = GoogleDriveExtractor(tokenProvider = { authStore.getGoogleDriveToken() })
    private val dropboxExtractor = DropboxExtractor(tokenProvider = { authStore.getDropboxToken() })
    private val megaExtractor = MegaExtractor(sessionIdProvider = { authStore.getMegaSessionId() })

    private val crawler = WebsiteCrawler(
        cloudExpanders = listOf(driveExtractor, dropboxExtractor, megaExtractor),
        existingUrlChecker = { url -> repository.tasks.value.any { it.url == url } },
        existingFileChecker = { name ->
            File(repository.defaultPublicDownloadDir(), name).exists()
        },
    )

    private var crawlJob: Job? = null

    private val _uiState = MutableStateFlow(
        GrabberUiState(
            hasDropboxToken = authStore.getDropboxToken().isNotBlank(),
            hasMegaSession = authStore.getMegaSessionId().isNotBlank(),
            hasGoogleDriveToken = authStore.getGoogleDriveToken().isNotBlank(),
        ),
    )
    val uiState: StateFlow<GrabberUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<GrabberEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<GrabberEvent> = _events.asSharedFlow()

    fun setUrlInput(url: String) {
        _uiState.update { it.copy(urlInput = url, errorBanner = null) }
    }

    fun setDepthAndThreads(depth: Int, threads: Int) {
        _uiState.update {
            it.copy(
                maxDepth = depth.coerceIn(0, 5),
                threadCount = threads.coerceIn(1, 16),
                showDepthDialog = false,
            )
        }
    }

    fun setShowDepthDialog(show: Boolean) {
        _uiState.update { it.copy(showDepthDialog = show) }
    }

    fun setShowFilterDialog(show: Boolean) {
        _uiState.update { it.copy(showFilterDialog = show) }
    }

    fun setShowDropboxTokenDialog(show: Boolean) {
        _uiState.update { it.copy(showDropboxTokenDialog = show) }
    }

    fun setShowMegaLoginDialog(show: Boolean) {
        _uiState.update { it.copy(showMegaLoginDialog = show) }
    }

    fun dismissCloudFolderDialog() {
        _uiState.update { it.copy(cloudFolderDialog = null) }
    }

    fun dismissSocialDialog() {
        _uiState.update { it.copy(socialItemsDialog = null) }
    }

    fun updateSearchQuery(query: String) {
        updateFilter { it.copy(query = query) }
    }

    fun updateSort(field: GrabberSortField, ascending: Boolean) {
        updateFilter { it.copy(sortField = field, sortAscending = ascending) }
    }

    fun updateFilter(transform: (GrabberFilter) -> GrabberFilter) {
        _uiState.update { state ->
            val newFilter = transform(state.filter)
            state.copy(
                filter = newFilter,
                visibleItems = applyFilterAndSort(state.allItems, newFilter),
            )
        }
    }

    fun toggleSkipExistingUrls(enabled: Boolean) {
        _uiState.update { it.copy(skipExistingUrls = enabled) }
        updateFilter { it.copy(hideExistingUrls = enabled) }
    }

    fun toggleSkipExistingFiles(enabled: Boolean) {
        _uiState.update { it.copy(skipExistingFiles = enabled) }
        updateFilter { it.copy(hideExistingFiles = enabled) }
    }

    fun loadPreCapturedItems(items: List<GrabbedItem>, sourceUrl: String = "") {
        _uiState.update { state ->
            val merged = (state.allItems + items).distinctBy { it.url }
            state.copy(
                urlInput = sourceUrl.ifBlank { state.urlInput },
                allItems = merged,
                visibleItems = applyFilterAndSort(merged, state.filter),
                errorBanner = null,
            )
        }
    }

    fun startCrawl(overrideUrl: String? = null) {
        val targetUrl = (overrideUrl ?: _uiState.value.urlInput).trim()
        if (targetUrl.isEmpty()) {
            _uiState.update { it.copy(errorBanner = "Enter a website, cloud, or social media URL.") }
            return
        }
        crawlJob?.cancel()
        _uiState.update {
            it.copy(
                urlInput = targetUrl,
                allItems = emptyList(),
                visibleItems = emptyList(),
                errorBanner = null,
                progress = CrawlProgress(running = true, activeUrl = targetUrl),
            )
        }

        crawlJob = viewModelScope.launch {
            when {
                driveExtractor.canHandle(targetUrl) -> handleCloudResult(driveExtractor.extract(targetUrl))
                dropboxExtractor.canHandle(targetUrl) -> handleCloudResult(dropboxExtractor.extract(targetUrl))
                megaExtractor.canHandle(targetUrl) -> handleCloudResult(megaExtractor.extract(targetUrl))
                else -> {
                    val state = _uiState.value
                    val config = CrawlConfig(
                        startUrl = targetUrl,
                        maxDepth = state.maxDepth,
                        threadCount = state.threadCount,
                        skipExistingUrls = state.skipExistingUrls,
                        skipExistingFiles = state.skipExistingFiles,
                    )
                    val buffer = ArrayList<GrabbedItem>()
                    val items = crawler.crawl(
                        config = config,
                        onProgress = { progress ->
                            _uiState.update { it.copy(progress = progress) }
                        },
                        onItemFound = { item ->
                            buffer.add(item)
                            if (buffer.size <= 30 || buffer.size % 10 == 0) {
                                val snapshot = buffer.toList()
                                _uiState.update { s ->
                                    s.copy(
                                        allItems = snapshot,
                                        visibleItems = applyFilterAndSort(snapshot, s.filter),
                                    )
                                }
                            }
                        },
                    )
                    _uiState.update { s ->
                        s.copy(
                            allItems = items,
                            visibleItems = applyFilterAndSort(items, s.filter),
                            progress = s.progress.copy(running = false, itemsFound = items.size),
                        )
                    }
                }
            }
        }
    }

    fun stopCrawl() {
        crawlJob?.cancel()
        crawlJob = null
        _uiState.update { it.copy(progress = it.progress.copy(running = false)) }
    }

    fun openSocialHtmlSnippet(html: String, pageUrl: String) {
        val items = SocialPostExtractor.extractFromHtml(html, pageUrl)
        if (items.isEmpty()) {
            _events.tryEmit(GrabberEvent.Message("No downloadable media found in this post."))
            return
        }
        val platform = SocialPostExtractor.detectPlatform(pageUrl)
        _uiState.update { it.copy(socialItemsDialog = items, socialTitle = platform.label) }
    }

    private fun handleCloudResult(result: CloudExtractResult) {
        _uiState.update { it.copy(progress = it.progress.copy(running = false)) }
        when (result) {
            is CloudExtractResult.SingleFile -> {
                val entry = result.item
                val grabbed = GrabbedItem(
                    id = entry.id,
                    url = entry.downloadUrl,
                    fileName = entry.name,
                    extension = entry.name.substringAfterLast('.', ""),
                    type = if (entry.mimeType.startsWith("video/")) GrabbedItemType.VIDEO else GrabbedItemType.OTHER,
                    sizeBytes = entry.sizeBytes,
                    mimeType = entry.mimeType,
                    cloudProvider = entry.provider,
                    selected = true,
                )
                loadPreCapturedItems(listOf(grabbed))
            }
            is CloudExtractResult.Folder -> {
                _uiState.update { it.copy(cloudFolderDialog = result) }
            }
            is CloudExtractResult.AuthExpired -> {
                _uiState.update {
                    it.copy(
                        errorBanner = result.message,
                        showDropboxTokenDialog = result.provider == DropboxExtractor.PROVIDER,
                        showMegaLoginDialog = result.provider == MegaExtractor.PROVIDER,
                    )
                }
            }
            is CloudExtractResult.DownloadDisabled -> {
                _uiState.update { it.copy(errorBanner = result.message) }
            }
            is CloudExtractResult.Error -> {
                _uiState.update { it.copy(errorBanner = result.message) }
            }
        }
    }

    fun toggleItemSelection(id: String) {
        _uiState.update { state ->
            val updated = state.allItems.map { if (it.id == id) it.copy(selected = !it.selected) else it }
            state.copy(
                allItems = updated,
                visibleItems = applyFilterAndSort(updated, state.filter),
            )
        }
    }

    fun setAllVisibleSelected(selected: Boolean) {
        _uiState.update { state ->
            val visibleIds = state.visibleItems.mapTo(HashSet()) { it.id }
            val updated = state.allItems.map {
                if (it.id in visibleIds) it.copy(selected = selected) else it
            }
            state.copy(
                allItems = updated,
                visibleItems = applyFilterAndSort(updated, state.filter),
            )
        }
    }

    fun queueSelectedItems() {
        val selected = _uiState.value.visibleItems.filter { it.selected }
        if (selected.isEmpty()) {
            _events.tryEmit(GrabberEvent.Message("No items selected."))
            return
        }
        viewModelScope.launch {
            val defaultSaf = repository.settings.value.defaultSafTreeUri
            var queued = 0
            for (item in selected) {
                repository.addDownload(
                    AddDownloadRequest(
                        url = item.url,
                        fileName = item.fileName,
                        referer = item.referrer,
                        safTreeUri = defaultSaf,
                    ),
                ).onSuccess { queued++ }
            }
            _events.tryEmit(GrabberEvent.Message("Queued $queued download${if (queued == 1) "" else "s"}."))
        }
    }

    fun queueCloudEntries(entries: List<CloudFileEntry>) {
        viewModelScope.launch {
            val defaultSaf = repository.settings.value.defaultSafTreeUri
            var queued = 0
            for (entry in entries) {
                val headers = entry.headers.map { (k, v) -> "$k: $v" }
                repository.addDownload(
                    AddDownloadRequest(
                        url = entry.downloadUrl,
                        fileName = entry.name,
                        headers = headers,
                        safTreeUri = defaultSaf,
                    ),
                ).onSuccess { queued++ }
            }
            _uiState.update { it.copy(cloudFolderDialog = null) }
            _events.tryEmit(GrabberEvent.Message("Queued $queued cloud file${if (queued == 1) "" else "s"}."))
        }
    }

    fun queueSocialItems(items: List<SocialMediaItem>, useTitleAsFilename: Boolean, wifiOnly: Boolean) {
        viewModelScope.launch {
            val defaultSaf = repository.settings.value.defaultSafTreeUri
            var queued = 0
            for (item in items) {
                val fileName = SocialPostExtractor.resolveFileName(item, useTitleAsFilename)
                repository.addDownload(
                    AddDownloadRequest(
                        url = item.url,
                        fileName = fileName,
                        wifiOnly = wifiOnly,
                        safTreeUri = defaultSaf,
                    ),
                ).onSuccess { queued++ }
            }
            _uiState.update { it.copy(socialItemsDialog = null) }
            _events.tryEmit(GrabberEvent.Message("Queued $queued media item${if (queued == 1) "" else "s"}."))
        }
    }

    fun exportLinksAsText() {
        val items = _uiState.value.visibleItems.filter { it.selected }.ifEmpty { _uiState.value.visibleItems }
        if (items.isEmpty()) {
            _events.tryEmit(GrabberEvent.Message("Nothing to export."))
            return
        }
        val text = items.joinToString("\n") { it.url }
        _events.tryEmit(GrabberEvent.ExportText("Grabbed Links", text))
    }

    fun exportLinksAsJson() {
        val items = _uiState.value.visibleItems.filter { it.selected }.ifEmpty { _uiState.value.visibleItems }
        if (items.isEmpty()) {
            _events.tryEmit(GrabberEvent.Message("Nothing to export."))
            return
        }
        val content = json.encodeToString(items)
        _events.tryEmit(GrabberEvent.ExportText("Grabbed Links (JSON)", content))
    }

    fun saveDropboxToken(token: String) {
        if (token.isBlank()) authStore.clearDropboxToken() else authStore.saveDropboxToken(token.trim())
        _uiState.update {
            it.copy(
                hasDropboxToken = authStore.getDropboxToken().isNotBlank(),
                showDropboxTokenDialog = false,
            )
        }
        _events.tryEmit(GrabberEvent.Message(if (token.isBlank()) "Dropbox token cleared." else "Dropbox token saved securely."))
    }

    fun saveMegaSession(email: String, sessionToken: String) {
        if (sessionToken.isBlank()) {
            authStore.clearMegaSession()
        } else {
            authStore.saveMegaSession(sessionId = sessionToken.trim(), email = email.trim())
        }
        _uiState.update {
            it.copy(
                hasMegaSession = authStore.getMegaSessionId().isNotBlank(),
                showMegaLoginDialog = false,
            )
        }
        _events.tryEmit(GrabberEvent.Message(if (sessionToken.isBlank()) "MEGA session cleared." else "MEGA session saved securely."))
    }

    fun saveGoogleDriveToken(token: String) {
        if (token.isBlank()) authStore.clearGoogleDriveToken() else authStore.saveGoogleDriveToken(token.trim())
        _uiState.update { it.copy(hasGoogleDriveToken = authStore.getGoogleDriveToken().isNotBlank()) }
    }

    private fun applyFilterAndSort(items: List<GrabbedItem>, filter: GrabberFilter): List<GrabbedItem> {
        val query = filter.query.trim().lowercase()
        val minSize = filter.minSizeBytes
        val maxSize = filter.maxSizeBytes
        val minDur = filter.minDurationMs
        val maxDur = filter.maxDurationMs
        val filtered = items.asSequence().filter { item ->
            if (filter.hideExistingUrls && item.alreadyInQueue) return@filter false
            if (filter.hideExistingFiles && item.alreadyOnDisk) return@filter false
            if (filter.types.isNotEmpty() && item.type !in filter.types) return@filter false
            if (filter.extensions.isNotEmpty() && item.extension.lowercase() !in filter.extensions) return@filter false
            if (minSize != null && item.sizeBytes >= 0 && item.sizeBytes < minSize) return@filter false
            if (maxSize != null && item.sizeBytes >= 0 && item.sizeBytes > maxSize) return@filter false
            if (minDur != null && item.durationMs >= 0 && item.durationMs < minDur) return@filter false
            if (maxDur != null && item.durationMs >= 0 && item.durationMs > maxDur) return@filter false
            if (query.isNotEmpty() && !item.fileName.lowercase().contains(query) && !item.url.lowercase().contains(query)) {
                return@filter false
            }
            true
        }
        val comparator = when (filter.sortField) {
            GrabberSortField.DETECTED -> compareBy<GrabbedItem> { it.detectedAtMs }
            GrabberSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { item: GrabbedItem -> item.fileName }
            GrabberSortField.SIZE -> compareBy<GrabbedItem> { it.sizeBytes }
            GrabberSortField.TYPE -> compareBy<GrabbedItem> { it.type.label }.thenBy { it.extension }
        }
        return (if (filter.sortAscending) filtered.sortedWith(comparator) else filtered.sortedWith(comparator.reversed())).toList()
    }

    class Factory(
        private val repository: DownloadRepository,
        private val authStore: CloudAuthStore,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            GrabberViewModel(repository, authStore) as T
    }
}
