package com.ariaboost.app.feature.downloads

import com.ariaboost.app.component.downloads.AddDownloadRequest
import com.ariaboost.app.component.downloads.DownloadCategory
import com.ariaboost.app.component.downloads.DownloadKind
import com.ariaboost.app.component.downloads.DownloadTask
import com.ariaboost.app.component.downloads.FilterTab
import com.ariaboost.app.component.downloads.SortOrder
import com.ariaboost.app.component.downloads.TimeFilter

data class AddSheetSeed(
    val url: String = "",
    val fileName: String = "",
    val kind: DownloadKind = DownloadKind.URI,
    val payloadBase64: String? = null,
    val isRetryEditForId: String? = null,
    val isEditOptionsForId: String? = null,
    val isRedownloadWithOptions: Boolean = false,
    val referer: String = "",
    val connections: Int? = null,
    val wifiOnly: Boolean = false,
    val retryEnabled: Boolean = true,
    val useProxy: Boolean = false,
    val hiddenFile: Boolean = false,
    val advanceMethod: Boolean = true,
    val sequential: Boolean = false,
    val firstLastPieces: Boolean = false,
    val disableFileMove: Boolean = false,
    val useSystemDownloader: Boolean = false,
    val usePageTitle: Boolean = false,
    val decryptionKeyBase64: String = "",
    val decryptionIvBase64: String = "",
    val saveDir: String = "",
    val maxSpeedKbps: String = "",
    val uploadLimitKbps: String = "",
    val userAgentPresetName: String = "DEFAULT",
)

data class DownloadsUiState(
    val filterTab: FilterTab = FilterTab.ALL,
    val selectedCategory: DownloadCategory = DownloadCategory.ALL,
    val selectedTimeFilter: TimeFilter = TimeFilter.ALL,
    val sortOrder: SortOrder = SortOrder.DATE_DESC,
    val searchQuery: String = "",
    val searchActive: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val activeDetailId: String? = null,
    val addSheetSeed: AddSheetSeed? = null,
    val requestNotificationPermission: Boolean = false,
    val requestLocalNetworkForRequest: AddDownloadRequest? = null,
    val showStorageInfoDialog: Boolean = false,
    val propertiesTask: DownloadTask? = null,
    val renameTask: DownloadTask? = null,
    val updateRefererTask: DownloadTask? = null,
    val removeConfirmTask: DownloadTask? = null,
)

sealed interface DownloadsEvent {
    data class Message(val text: String) : DownloadsEvent
    data class RemovedWithUndo(val task: DownloadTask, val message: String) : DownloadsEvent
    data class ShareText(val title: String, val text: String) : DownloadsEvent
    data class OpenUrlInBrowser(val url: String) : DownloadsEvent
}
