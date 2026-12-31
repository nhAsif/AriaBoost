package app.ariaboost.feature.downloads

import app.ariaboost.component.downloads.AddDownloadRequest
import app.ariaboost.component.downloads.DownloadCategory
import app.ariaboost.component.downloads.DownloadKind
import app.ariaboost.component.downloads.DownloadTask
import app.ariaboost.component.downloads.FilterTab
import app.ariaboost.component.downloads.SortOrder

data class AddSheetSeed(
    val url: String = "",
    val fileName: String = "",
    val kind: DownloadKind = DownloadKind.URI,
    val payloadBase64: String? = null,
    val isRetryEditForId: String? = null,
)

data class DownloadsUiState(
    val filterTab: FilterTab = FilterTab.ALL,
    val selectedCategory: DownloadCategory = DownloadCategory.ALL,
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val searchQuery: String = "",
    val searchActive: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val activeDetailId: String? = null,
    val addSheetSeed: AddSheetSeed? = null,
    val requestNotificationPermission: Boolean = false,
    val requestLocalNetworkForRequest: AddDownloadRequest? = null,
)

sealed interface DownloadsEvent {
    data class Message(val text: String) : DownloadsEvent
    data class RemovedWithUndo(val task: DownloadTask, val message: String) : DownloadsEvent
}
