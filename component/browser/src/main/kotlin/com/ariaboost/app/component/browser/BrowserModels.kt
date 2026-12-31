package com.ariaboost.app.component.browser

import kotlinx.serialization.Serializable

@Serializable
data class TabUiModel(
    val id: String,
    val url: String,
    val title: String = "",
    val orderIndex: Int = 0,
    val isIncognito: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isMuted: Boolean = false,
    val isLazy: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val loadTimeMs: Long? = null,
    val webWorkerCount: Int = 0,
    val activeScriptOrigins: List<String> = emptyList(),
    val lastActiveAt: Long = System.currentTimeMillis(),
)

data class TabUndoToken(
    val tab: TabUiModel,
    val historyStateBytes: ByteArray? = null,
    val originalIndex: Int = 0,
    val durationMs: Int = 4000,
    val createdAt: Long = System.currentTimeMillis(),
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is TabUndoToken) return false
        return tab == other.tab &&
            originalIndex == other.originalIndex &&
            durationMs == other.durationMs &&
            createdAt == other.createdAt
    }

    override fun hashCode(): Int {
        var result = tab.hashCode()
        result = 31 * result + originalIndex
        result = 31 * result + durationMs
        result = 31 * result + createdAt.hashCode()
        return result
    }
}

data class HistoryStackItem(
    val index: Int,
    val url: String,
    val title: String,
    val isCurrent: Boolean,
)

data class WebWorkerSnapshot(
    val tabId: String,
    val tabTitle: String,
    val url: String,
    val workerCount: Int,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
enum class BrowserShortcut(val label: String, val shortLabel: String) {
    BACK("Back", "Back"),
    FORWARD("Forward", "Fwd"),
    RELOAD("Reload", "Reload"),
    HOME("Home", "Home"),
    DOWNLOADS("AriaBoost", "DL"),
    TABS("Tabs", "Tabs"),
    MENU("Menu", "Menu"),
    NEW_TAB("New tab", "New"),
    INCOGNITO("New incognito", "Priv"),
    BOOKMARKS("Bookmarks", "Marks"),
    FIND("Find in page", "Find"),
    DESKTOP("Desktop site", "Desk"),
    DARK_MODE("Dark mode", "Dark"),
    SHARE("Share", "Share"),
    COPY_URL("Copy link", "Copy"),
    QR_SCAN("QR scanner", "QR"),
    HAND_MODE("Hand mode", "Hand"),
    FULLSCREEN("Fullscreen", "Full"),
    DNS("DNS toggle", "DNS"),
    USERSCRIPTS("Userscripts", "JS"),
    TRANSLATE("Translate", "Trans"),
    MUTE("Mute tab", "Mute"),
    SAVE_PDF("Save PDF", "PDF"),
    PRINT("Print", "Print");

    companion object {
        val DEFAULT_STRIP: List<BrowserShortcut> = listOf(
            BACK, FORWARD, RELOAD, HOME, DOWNLOADS, TABS, MENU,
        )

        val DEFAULT_ADDRESS_BAR: List<BrowserShortcut> = listOf(
            HOME, TABS, MENU,
        )

        fun parseCsv(csv: String, fallback: List<BrowserShortcut> = DEFAULT_STRIP): List<BrowserShortcut> {
            val parsed = csv.split(',')
                .map { it.trim().uppercase() }
                .filter { it.isNotEmpty() }
                .mapNotNull { name -> entries.firstOrNull { it.name == name } }
                .distinct()
            return parsed.ifEmpty { fallback }
        }

        fun toCsv(items: List<BrowserShortcut>): String =
            items.distinct().joinToString(",") { it.name }
    }
}

sealed class BrowserNavigationTarget {
    data class LoadUrl(val url: String) : BrowserNavigationTarget()
    data class ExternalApp(val url: String, val packages: List<String>) : BrowserNavigationTarget()
    data class Download(val url: String, val suggestedFilename: String? = null, val mimeType: String? = null, val userAgent: String? = null, val contentDisposition: String? = null) : BrowserNavigationTarget()
}
