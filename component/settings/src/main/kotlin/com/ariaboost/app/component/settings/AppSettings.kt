package com.ariaboost.app.component.settings

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class FilenameConflictMode(val label: String) {
    AUTO_RENAME("Auto-rename"),
    OVERWRITE("Overwrite"),
}

enum class VibrationMode(val label: String) {
    NONE("None"),
    SUCCESS("Success only"),
    FAILURE("Failure only"),
    BOTH("Success & failure"),
}

enum class RowIconAction(val label: String) {
    EXPAND_FILENAME("Expand/collapse filename"),
    SELECT_ROW("Select row"),
}

enum class AllDoneBehavior(val label: String, val code: Int) {
    DEFAULT("Default (do nothing)", 1),
    EXIT_SERVICE("Exit download service (if smart download disabled)", 2),
    EXIT_UI_BACKGROUND("Exit app UI (if in background)", 3),
    EXIT_UI_FORCED("Exit app UI (forced)", 4),
    EXIT_UI_BG_AND_SERVICE("Exit app UI (background) + download service", 5),
    EXIT_UI_FORCED_AND_SERVICE("Exit app UI (forced) + download service", 6);

    companion object {
        fun fromCode(code: Int): AllDoneBehavior =
            entries.firstOrNull { it.code == code } ?: DEFAULT
    }
}

enum class OverlayHorizontalAlign(val label: String) {
    LEFT("Left"),
    CENTER("Center"),
    RIGHT("Right"),
}

enum class OverlayVerticalAlign(val label: String) {
    TOP("Top"),
    CENTER("Center"),
    BOTTOM("Bottom"),
}

enum class UserAgentPreset(val label: String, val userAgent: String) {
    DEFAULT("Default", ""),
    CHROME_ANDROID("Chrome Android", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"),
    CHROME_DESKTOP("Chrome Desktop", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"),
    FIREFOX_ANDROID("Firefox Android", "Mozilla/5.0 (Android 14; Mobile; rv:133.0) Gecko/133.0 Firefox/133.0"),
    FIREFOX_DESKTOP("Firefox Desktop", "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:133.0) Gecko/20100101 Firefox/133.0"),
    SAFARI_IOS("Safari iOS", "Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1"),
    CURL("curl", "curl/8.7.1"),
    CUSTOM("Custom", ""),
}

enum class TorrentEncryptionMode(val label: String, val code: Int) {
    PREFER("Prefer encryption", 0),
    REQUIRE("Require encryption", 1),
    DISABLE("Disable encryption", 2);

    companion object {
        fun fromCode(code: Int): TorrentEncryptionMode =
            entries.firstOrNull { it.code == code } ?: PREFER
    }
}

enum class TorrentEncryptionLevel(val label: String, val code: Int) {
    BOTH("Both", 0),
    BOTH_PREFER_FULL("Both (prefer full stream)", 1),
    HANDSHAKE_ONLY("Handshake only", 2),
    FULL_STREAM_ONLY("Full stream only", 3);

    companion object {
        fun fromCode(code: Int): TorrentEncryptionLevel =
            entries.firstOrNull { it.code == code } ?: BOTH
    }
}

enum class BrowserDarkMode(val label: String, val code: Int) {
    FOLLOW_THEME("Based on theme", 0),
    ALWAYS_ON("Always ON", 1),
    ALWAYS_OFF("Always OFF", 2);

    companion object {
        fun fromCode(code: Int): BrowserDarkMode =
            entries.firstOrNull { it.code == code } ?: FOLLOW_THEME
    }
}

enum class BackButtonEmptyStackAction(val label: String, val code: Int) {
    DO_NOTHING("Do nothing", 0),
    CLOSE_TAB_OR_EXIT("Close tab / exit browser", 1),
    CLOSE_ALL_TABS_EXIT("Close all tabs & exit", 2),
    REMEMBER_AND_EXIT("Remember tabs & exit", 3),
    RETURN_TO_DOWNLOADS("Return to AriaBoost", 4);

    companion object {
        fun fromCode(code: Int): BackButtonEmptyStackAction =
            entries.firstOrNull { it.code == code } ?: CLOSE_TAB_OR_EXIT
    }
}

enum class BackButtonLongPressAction(val label: String, val code: Int) {
    DEFAULT("Default", 0),
    CLOSE_TAB("Close tab", 1),
    CLOSE_OTHER_TABS("Close other tabs", 2),
    CLOSE_ALL_TABS("Close all tabs", 3),
    CLOSE_ALL_TABS_EXIT("Close all tabs & exit", 4),
    REMEMBER_AND_EXIT("Remember tabs & exit", 5),
    SHOW_URL_STACK("Show URL stack", 6),
    RETURN_TO_DOWNLOADS("Return to AriaBoost", 7),
    RELOAD_ALL_TABS("Reload all tabs", 8),
    LOAD_ALL_LAZY_TABS("Load all lazy tabs", 9);

    companion object {
        fun fromCode(code: Int): BackButtonLongPressAction =
            entries.firstOrNull { it.code == code } ?: DEFAULT
    }
}

enum class UrlBoxDisplayMode(val label: String, val code: Int) {
    DOMAIN("Domain", 0),
    FULL_URL("Full URL", 1),
    TITLE("Page title", 2),
    URL_NO_SCHEME_WWW("URL without scheme/www", 3),
    DOMAIN_NO_WWW("Domain without www", 4);

    companion object {
        fun fromCode(code: Int): UrlBoxDisplayMode =
            entries.firstOrNull { it.code == code } ?: DOMAIN_NO_WWW
    }
}

enum class BrowserPopupHandling(val label: String, val code: Int) {
    DEFAULT("Default", 0),
    ALLOW_ALL("Allow all", 1),
    ASK_NEW_TAB("Ask before opening", 2),
    OPEN_IN_CURRENT_TAB("Open in current tab", 3),
    OPEN_IN_BACKGROUND("Open in background", 4),
    BLOCK_ALL("Block all", 5);

    companion object {
        fun fromCode(code: Int): BrowserPopupHandling =
            entries.firstOrNull { it.code == code } ?: ASK_NEW_TAB
    }
}

enum class BrowserRenderingMode(val label: String, val code: Int) {
    NORMAL("Normal", 0),
    INVERTED("Inverted", 1),
    GRAYSCALE("Grayscale", 2),
    INVERTED_GRAYSCALE("Inverted grayscale", 3);

    companion object {
        fun fromCode(code: Int): BrowserRenderingMode =
            entries.firstOrNull { it.code == code } ?: NORMAL
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val wifiOnly: Boolean = false,
    val pauseOnMetered: Boolean = false,
    val maxConcurrentDownloads: Int = 3,
    val defaultConnections: Int = 8,
    val globalDownloadLimitKbps: Int = 0,
    val globalUploadLimitKbps: Int = 0,
    val speedLimitEnabled: Boolean = false,
    val speedLimiterCascade: Boolean = false,
    val keepScreenOn: Boolean = false,
    val useCompanionOpenSheet: Boolean = true,
    val disableSubtitleCapture: Boolean = false,
    val downloadSubtitlesInVideosFolder: Boolean = true,
    val hideVpnMessage: Boolean = false,
    val openBrowserOnHomeBackLongPress: Boolean = false,
    val seedRatio: Double = 1.0,
    val seedTimeMinutes: Int = 60,
    val defaultSafTreeUri: String? = null,
    val onboardingCompleted: Boolean = false,
    val allowLocalPeerDiscovery: Boolean = false,
    val notificationPromptShown: Boolean = false,
    val preAllocate: Boolean = true,
    val advanceDownloadMethod: Boolean = true,
    val httpSpeedRecovery: Boolean = true,
    val useOkHttpProvider: Boolean = true,
    val autoRestartNonResumable: Boolean = false,
    val connectionTimeoutSec: Int = 60,
    val retryEnabled: Boolean = true,
    val retryCount: Int = 999999,
    val retryIntervalSec: Int = 5,
    val alwaysRetryUnrecoverable: Boolean = false,
    val acquireWakeLock: Boolean = true,
    val acquireWifiLock: Boolean = true,
    val batteryStopPercent: Int = 0,
    val fileCatalogingEnabled: Boolean = true,
    val forcePhoneStorageMultipart: Boolean = false,
    val defaultUserAgentPreset: UserAgentPreset = UserAgentPreset.DEFAULT,
    val customUserAgent: String = "",
    val filenameConflictMode: FilenameConflictMode = FilenameConflictMode.AUTO_RENAME,
    // Phase 2: Queue UI, tabs, progress bar & chrome
    val visibleTabsCsv: String = "ALL,DOWNLOADING,FINISHED,ERROR,SCHEDULED",
    val showTabCounts: Boolean = true,
    val pullToRefreshEnabled: Boolean = true,
    val rowIconAction: RowIconAction = RowIconAction.SELECT_ROW,
    val showProgressChunks: Boolean = true,
    val progressTextTemplate: String = "{percent}  {size}  {speed}  {eta}",
    val progressBarHeightDp: Int = 8,
    val speedUnitBitsPerSecond: Boolean = false,
    val showActiveTimeInEta: Boolean = true,
    val showFullFilenameInBar: Boolean = false,
    val bottomDockedProgressBar: Boolean = false,
    val showBrowserFab: Boolean = false,
    val swapFabPositions: Boolean = false,
    val hideHelpButtons: Boolean = false,
    // Phase 2: Download editor & skip-editor / smart capture
    val advancedOptionsDefaultOpen: Boolean = false,
    val skipDownloadEditor: Boolean = false,
    val autoStartOnSkipEditor: Boolean = true,
    val showDialogWhenUnknownSize: Boolean = false,
    val showDialogWhenNotWifi: Boolean = false,
    val showDialogWhenLargeFile: Boolean = false,
    val largeFileThresholdMb: Int = 100,
    val showDialogWhenPasswordProtected: Boolean = false,
    val showDialogWhenTorrent: Boolean = false,
    val autoOpenHtmlPage: Boolean = false,
    val browserSkipEditorEnabled: Boolean = false,
    val clipboardMonitorEnabled: Boolean = false,
    val clipboardCaptureAllValidUrls: Boolean = true,
    val clipboardExcludedExtensions: String = "jpg,jpeg,png,gif,webp,svg,ico,css,js",
    val clipboardVibrationMode: VibrationMode = VibrationMode.SUCCESS,
    val suppressCaptureToasts: Boolean = false,
    val persistentClipboardNotification: Boolean = false,
    // Phase 2: External URL interception
    val downloaderUrlHandlerEnabled: Boolean = true,
    // Phase 3: Notifications, Sound, Vibration, Toasts & Opt-outs
    val notificationsEnabled: Boolean = true,
    val suppressProgressWhenScreenOff: Boolean = false,
    val hideNotificationsLockScreen: Boolean = false,
    val showNotificationsLockScreenSilently: Boolean = false,
    val closeAppOnExitClick: Boolean = false,
    val showProgressBarInNotification: Boolean = true,
    val showActionButtonsInNotification: Boolean = true,
    val combineNotifications: Boolean = false,
    val combineNotificationsDetailed: Boolean = true,
    val combineNotificationsShowFilename: Boolean = false,
    val autoClearNotifications: Boolean = false,
    val disableToastDownloadAddedStarted: Boolean = false,
    val showToastOnError: Boolean = false,
    val showToastOnComplete: Boolean = false,
    val soundEnabled: Boolean = false,
    val soundRingtoneStart: String = "",
    val soundRingtoneError: String = "content://settings/system/notification_sound",
    val soundRingtoneComplete: String = "content://settings/system/notification_sound",
    val soundRingtoneCompleteAll: String = "content://settings/system/notification_sound",
    val vibrationEnabled: Boolean = false,
    val vibrateStartMs: Int = 0,
    val vibrateErrorMs: Int = 30,
    val vibrateCompleteMs: Int = 20,
    val vibrateCompleteAllMs: Int = 20,
    val mutedNotificationTaskIdsCsv: String = "",
    val mutedNotificationCategoriesCsv: String = "",
    // Phase 3: Floating overlay notification window
    val overlayEnabled: Boolean = false,
    val overlayCombineNotifications: Boolean = false,
    val overlayInfoFieldsCsv: String = "FILE_NAME,PERCENT,SPEED,ETA",
    val overlayWidthDp: Int = 75,
    val overlayHeightDp: Int = 30,
    val overlayTextSizeSp: Int = 11,
    val overlayTextColorHex: String = "#FFFFFF",
    val overlayBackgroundColorHex: String = "#CCF46C36",
    val overlayProgressBarColorHex: String = "#CC8CA638",
    val overlayHorizontalAlign: OverlayHorizontalAlign = OverlayHorizontalAlign.LEFT,
    val overlayVerticalAlign: OverlayVerticalAlign = OverlayVerticalAlign.TOP,
    val overlayHorizontalOffsetPx: Int = 0,
    val overlayVerticalOffsetPx: Int = 0,
    val overlayDraggable: Boolean = true,
    // Phase 3: Scheduler & Automation
    val schedulerAutoAddNewLinks: Boolean = true,
    val schedulerUseAlarmClock: Boolean = false,
    val autoRemoveLinkAfterFinish: Boolean = false,
    val autoMoveFilesAfterFinish: Boolean = false,
    val autoMoveTargetSafTreeUri: String? = null,
    val autoDeleteOldLinksDays: Int = 0,
    val autoDeleteOldLinksOnlyFinished: Boolean = true,
    val autoWifiOffOnAllFinish: Boolean = false,
    val autoWifiOffOnlyWhenAllFinished: Boolean = false,
    val allDoneBehavior: AllDoneBehavior = AllDoneBehavior.DEFAULT,
    // Phase 5: BitTorrent & Magnet Engine (pref_torrent.xml)
    val torrentDisabled: Boolean = false,
    val torrentClientName: String = "",
    val torrentRandomPort: Boolean = true,
    val torrentListenPort: Int = 6881,
    val torrentDhtEnabled: Boolean = true,
    val torrentLsdEnabled: Boolean = true,
    val torrentPexEnabled: Boolean = true,
    val torrentUtpEnabled: Boolean = false,
    val torrentUpnpEnabled: Boolean = true,
    val torrentNatPmpEnabled: Boolean = true,
    val torrentContactAllTrackers: Boolean = true,
    val torrentDefaultTrackers: String = "",
    val torrentTrackerListUrl: String = "",
    val torrentValidateHttpsTrackers: Boolean = false,
    val torrentFetchMagnetMetadata: Boolean = true,
    val torrentAutoSaveTorrentFile: Boolean = false,
    val torrentAutoSaveTorrentDir: String? = null,
    val torrentAddTrackersToDuplicate: Boolean = false,
    val torrentDefaultFolderView: Boolean = false,
    val torrentShowPeerInfo: Boolean = false,
    val torrentEncryptIncoming: TorrentEncryptionMode = TorrentEncryptionMode.PREFER,
    val torrentEncryptOutgoing: TorrentEncryptionMode = TorrentEncryptionMode.PREFER,
    val torrentEncryptLevel: TorrentEncryptionLevel = TorrentEncryptionLevel.BOTH,
    val torrentIpFilterEnabled: Boolean = false,
    val torrentIpFilterPath: String? = null,
    val torrentSequentialDefault: Boolean = false,
    val torrentFirstLastPiecesDefault: Boolean = false,
    val torrentSeedFinished: Boolean = false,
    val torrentMaxConnections: Int = 500,
    val torrentMaxPeers: Int = 500,
    val torrentSeparateDiskThread: Boolean = true,
    val torrentHashMemoryPieceSizeBytes: Int = 4_194_304,
    val torrentMergeDiskWriteBufferBytes: Int = 1_048_576,
    // Phase 6: Inbuilt Web Browser (1DM preference_general/display/accessibility/advanced)
    val browserDisablePullRefresh: Boolean = false,
    val browserDontSelectUrlOnClick: Boolean = false,
    val browserShowDownloadFab: Boolean = false,
    val browserShowSwitchHomeFab: Boolean = false,
    val browserSwitchHomeFabLeft: Boolean = false,
    val browserSkipEditorRowClick: Boolean = false,
    val browserSkipEditorImageDownload: Boolean = false,
    val browserUseServerFilenameForImage: Boolean = false,
    val browserSkipEditorWebsiteDownload: Boolean = false,
    val browserBlockImages: Boolean = false,
    val browserJavaScriptEnabled: Boolean = true,
    val browserColorMode: Boolean = false,
    val browserTabReorderingEnabled: Boolean = true,
    val browserRequestDesktopPersist: Boolean = false,
    val browserSimpleHomepage: Boolean = false,
    val browserHomeUrl: String = "about:blank",
    val browserSearchEngineUrl: String = "https://www.google.com/search?q=%s",
    val browserDarkMode: BrowserDarkMode = BrowserDarkMode.FOLLOW_THEME,
    val browserDisableDarkModePreviewDialog: Boolean = false,
    val browserSwapDrawers: Boolean = false,
    val browserForceZoom: Boolean = false,
    val browserShowTabNumberAndTotal: Boolean = false,
    val browserShowPageLoadedTime: Boolean = true,
    val browserFullscreen: Boolean = false,
    val browserFullscreenEdgeSwipe: Boolean = false,
    val browserWideViewport: Boolean = true,
    val browserOverviewMode: Boolean = true,
    val browserTextReflow: Boolean = false,
    val browserTextSizePercent: Int = 100,
    val browserBottomAddressBar: Boolean = false,
    val browserReverseTabDrawerBottomBar: Boolean = true,
    val browserMenuHeightPercent: Int = 75,
    val browserAddressBarSwipeSwitchTabs: Boolean = true,
    val browserExtraAddressBarIconSpacingDp: Int = 0,
    val browserPageSwipeTabsMenu: Boolean = false,
    val browserHandModeHeightPercent: Int = 60,
    val browserBackButtonAction: BackButtonEmptyStackAction = BackButtonEmptyStackAction.CLOSE_TAB_OR_EXIT,
    val browserBackButtonLongPressAction: BackButtonLongPressAction = BackButtonLongPressAction.DEFAULT,
    val browserUseOldLongPressMethod: Boolean = false,
    val browserLongPressMenuAsPopup: Boolean = true,
    val browserUrlBoxDisplayMode: UrlBoxDisplayMode = UrlBoxDisplayMode.DOMAIN_NO_WWW,
    val browserHandModeEnabled: Boolean = false,
    val browserAskNewTabsOpen: Boolean = false,
    val browserOpenNewTabsBackground: Boolean = false,
    val browserForceSelectionCopyPaste: Boolean = false,
    val browserPopupHandling: BrowserPopupHandling = BrowserPopupHandling.ASK_NEW_TAB,
    val browserBottomMarginDp: Int = 0,
    val browserShowTargetUrlInPopup: Boolean = true,
    val browserTargetUrlMaxChars: Int = 128,
    val browserIncognitoDefault: Boolean = false,
    val browserDisableSwipeOpenDrawer: Boolean = false,
    val browserShowTabClosedUndo: Boolean = false,
    val browserTabClosedSnackbarDurationMs: Int = 4000,
    val browserCloseTabAfterDownloadCapture: Boolean = false,
    val browserAllowCookies: Boolean = true,
    val browserIncognitoCookies: Boolean = true,
    val browserRestoreTabsOnStart: Boolean = true,
    val browserSafeBrowsingEnabled: Boolean = true,
    val browserPauseJsOnBackgroundTab: Boolean = true,
    val browserTextEncoding: String = "UTF-8",
    val browserRenderingMode: BrowserRenderingMode = BrowserRenderingMode.NORMAL,
    val browserOldPreviewUrlStyle: Boolean = false,
    val browserWebViewDebuggingEnabled: Boolean = false,
    val browserWebWorkerWarningEnabled: Boolean = true,
    val browserOverrideSystemNavGesture: Boolean = false,
    val browserShortcutStripCsv: String = "BACK,FORWARD,RELOAD,HOME,DOWNLOADS,TABS,MENU",
    val browserShortcutStripVertical: Boolean = false,
    val browserShortcutStripShowLabels: Boolean = false,
    val browserAddressBarShortcutsCsv: String = "HOME,TABS,MENU",
    val browserLauncherNormalEnabled: Boolean = false,
    val browserLauncherIncognitoEnabled: Boolean = false,
    val browserUrlHandlerEnabled: Boolean = false,
    // Grouped to keep AppSettings.<init>$default safely below DEX's 255-arg invoke-direct/range limit
    val phase7: BrowserPhase7Settings = BrowserPhase7Settings(),
    val phase12: Phase12Settings = Phase12Settings(),
) {
    val browserBookmarkShowFoldersFirst: Boolean get() = phase7.bookmarkShowFoldersFirst
    val browserExcludeBookmarkSuggestions: Boolean get() = phase7.excludeBookmarkSuggestions
    val browserAllowBookmarkletSuggestions: Boolean get() = phase7.allowBookmarkletSuggestions
    val browserBookmarkItemWidthDp: Int get() = phase7.bookmarkItemWidthDp
    val browserSearchEngineNormal: String get() = phase7.searchEngineNormal
    val browserSearchEngineIncognito: String get() = phase7.searchEngineIncognito
    val browserCustomSearchTemplate: String get() = phase7.customSearchTemplate
    val browserSuggestionProviderNormal: String get() = phase7.suggestionProviderNormal
    val browserSuggestionProviderIncognito: String get() = phase7.suggestionProviderIncognito
    val browserReverseImageNormal: String get() = phase7.reverseImageNormal
    val browserReverseImageIncognito: String get() = phase7.reverseImageIncognito
    val browserNewsFeedEnabled: Boolean get() = phase7.newsFeedEnabled
    val browserNewsProvider: String get() = phase7.newsProvider
    val browserNewsLanguage: String get() = phase7.newsLanguage
    val browserNewsCountry: String get() = phase7.newsCountry
    val browserNewsCacheMinutes: Int get() = phase7.newsCacheMinutes
    val browserArchiveUseTitleFilename: Boolean get() = phase7.archiveUseTitleFilename
    val browserHistoryResultLimit: Int get() = phase7.historyResultLimit
    fun resolveUserAgent(): String = when (defaultUserAgentPreset) {
        UserAgentPreset.CUSTOM -> customUserAgent.trim()
        else -> defaultUserAgentPreset.userAgent
    }

    fun visibleTabNames(): Set<String> = visibleTabsCsv
        .split(',')
        .map { it.trim().uppercase() }
        .filter { it.isNotEmpty() }
        .toSet()
        .ifEmpty { setOf("ALL", "DOWNLOADING", "FINISHED", "ERROR") }

    fun mutedTaskIds(): Set<String> = mutedNotificationTaskIdsCsv
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()

    fun mutedCategories(): Set<String> = mutedNotificationCategoriesCsv
        .split(',')
        .map { it.trim().uppercase() }
        .filter { it.isNotEmpty() }
        .toSet()

    fun overlayInfoFields(): Set<String> = overlayInfoFieldsCsv
        .split(',')
        .map { it.trim().uppercase() }
        .filter { it.isNotEmpty() }
        .toSet()
        .ifEmpty { setOf("PERCENT", "SPEED") }
}

data class BrowserPhase7Settings(
    val bookmarkShowFoldersFirst: Boolean = false,
    val excludeBookmarkSuggestions: Boolean = false,
    val allowBookmarkletSuggestions: Boolean = true,
    val bookmarkItemWidthDp: Int = 180,
    val searchEngineNormal: String = "google",
    val searchEngineIncognito: String = "duckduckgo",
    val customSearchTemplate: String = "",
    val suggestionProviderNormal: String = "google",
    val suggestionProviderIncognito: String = "none",
    val reverseImageNormal: String = "google_lens",
    val reverseImageIncognito: String = "yandex_images",
    val newsFeedEnabled: Boolean = false,
    val newsProvider: String = "google",
    val newsLanguage: String = "en",
    val newsCountry: String = "US",
    val newsCacheMinutes: Int = 15,
    val archiveUseTitleFilename: Boolean = true,
    val historyResultLimit: Int = 200,
)

enum class QuickSettingsTileAction(val label: String, val code: Int) {
    START_PAUSE_ALL("Start / Pause all", 0),
    START_PAUSE_SCHEDULED("Start / Pause scheduled", 1),
    TOGGLE_SMART_DOWNLOAD("Toggle Smart Download", 2),
    TOGGLE_CUSTOM_DNS("Toggle Custom DNS", 3),
    OPEN_BROWSER("Open Browser", 4),
    NEW_TAB("New Tab", 5),
    NEW_INCOGNITO_TAB("New Incognito Tab", 6),
    EXIT_SERVICE("Exit service", 7),
    EXIT_APP_AND_SERVICE("Exit app & service", 8);

    companion object {
        fun fromCode(code: Int): QuickSettingsTileAction =
            entries.firstOrNull { it.code == code } ?: START_PAUSE_ALL
    }
}

data class Phase12Settings(
    val qsTilePrimaryAction: QuickSettingsTileAction = QuickSettingsTileAction.START_PAUSE_ALL,
    val qsTileSecondaryAction: QuickSettingsTileAction = QuickSettingsTileAction.START_PAUSE_SCHEDULED,
    val qsTileTertiaryAction: QuickSettingsTileAction = QuickSettingsTileAction.OPEN_BROWSER,
    val qsTileQuaternaryAction: QuickSettingsTileAction = QuickSettingsTileAction.NEW_INCOGNITO_TAB,
    val smartDownloadEnabled: Boolean = false,
    val customDnsEnabled: Boolean = false,
    val sdkAllowOtherApps: Boolean = false,
    val diagnosticsEnabled: Boolean = false,
    val dismissedOneTimeMessagesCsv: String = "",
) {
    fun dismissedOneTimeMessages(): Set<String> = dismissedOneTimeMessagesCsv
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .toSet()
}
