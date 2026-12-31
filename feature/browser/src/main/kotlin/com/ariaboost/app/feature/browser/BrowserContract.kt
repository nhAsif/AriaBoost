package com.ariaboost.app.feature.browser

import com.ariaboost.app.component.browser.HistoryStackItem
import com.ariaboost.app.component.browser.TabUiModel
import com.ariaboost.app.component.browser.TabUndoToken
import com.ariaboost.app.component.browser.UrlToAppRule
import com.ariaboost.app.component.browser.WebWorkerSnapshot

data class BrowserUiState(
    val tabs: List<TabUiModel> = emptyList(),
    val activeTabId: String? = null,
    val isIncognito: Boolean = false,
    val urlInput: String = "",
    val isAddressBarFocused: Boolean = false,
    val isTabDrawerOpen: Boolean = false,
    val isMenuOpen: Boolean = false,
    val isFindInPageActive: Boolean = false,
    val findQuery: String = "",
    val findMatchIndex: Int = 0,
    val findMatchCount: Int = 0,
    val isFullscreenChromeHidden: Boolean = false,
    val isHandModeActive: Boolean = false,
    val tabSearchQuery: String = "",
    val selectedTabIds: Set<String> = emptySet(),
    val rangeAnchorTabId: String? = null,
    val pendingNewTabUrl: String? = null,
    val urlStackItems: List<HistoryStackItem> = emptyList(),
    val showUrlStackDialog: Boolean = false,
    val previewUrl: String? = null,
    val previewBypassInterceptors: Boolean = false,
    val showPageSourceDialog: Boolean = false,
    val pageSourceTitle: String = "",
    val pageSourceContent: String = "",
    val showQrScanner: Boolean = false,
    val showWebWorkersSheet: Boolean = false,
    val webWorkers: List<WebWorkerSnapshot> = emptyList(),
    val showShortcutStripSettings: Boolean = false,
    val showUrlToAppScreen: Boolean = false,
    val urlToAppRules: List<UrlToAppRule> = emptyList(),
    val showTextSizeDialog: Boolean = false,
    val showSavePdfDialog: Boolean = false,
    val showRenderingDialog: Boolean = false,
    val showEncodingDialog: Boolean = false,
    val showBrowserSettings: Boolean = false,
    val pendingExternalAppPrompt: ExternalAppPrompt? = null,
    val capturedDownloadCount: Int = 0,
) {
    val activeTab: TabUiModel?
        get() = tabs.firstOrNull { it.id == activeTabId }

    val activeTabIndex: Int
        get() = tabs.indexOfFirst { it.id == activeTabId }.takeIf { it >= 0 } ?: 0

    val filteredTabs: List<TabUiModel>
        get() {
            val q = tabSearchQuery.trim().lowercase()
            if (q.isEmpty()) return tabs
            return tabs.filter {
                it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
            }
        }
}

data class ExternalAppPrompt(
    val url: String,
    val packages: List<String>,
)

sealed class BrowserEvent {
    data class Message(val text: String) : BrowserEvent()
    data class TabClosedUndo(val token: TabUndoToken) : BrowserEvent()
    data class CopyText(val label: String, val text: String) : BrowserEvent()
    data class ShareText(val title: String, val text: String) : BrowserEvent()
    data class DownloadRequested(
        val url: String,
        val suggestedFilename: String? = null,
        val mimeType: String? = null,
        val userAgent: String? = null,
        val contentDisposition: String? = null,
        val skipEditor: Boolean = false,
    ) : BrowserEvent()
    data class LaunchExternalApp(val url: String, val packages: List<String>) : BrowserEvent()
    data class PrintCurrentPage(val title: String) : BrowserEvent()
    data class SavePdfCurrentPage(val fileName: String) : BrowserEvent()
    data class OpenInIncognitoWindow(val url: String?) : BrowserEvent()
    data object ReturnToDownloads : BrowserEvent()
    data object ExitBrowser : BrowserEvent()
}
