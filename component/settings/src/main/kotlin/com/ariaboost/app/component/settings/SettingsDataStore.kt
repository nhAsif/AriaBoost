package com.ariaboost.app.component.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "ariaboost_settings")

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val PAUSE_ON_METERED = booleanPreferencesKey("pause_on_metered")
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent")
        val DEFAULT_CONNECTIONS = intPreferencesKey("default_connections")
        val GLOBAL_DL_LIMIT_KBPS = intPreferencesKey("global_dl_limit_kbps")
        val GLOBAL_UL_LIMIT_KBPS = intPreferencesKey("global_ul_limit_kbps")
        val SPEED_LIMIT_ENABLED = booleanPreferencesKey("speed_limit_enabled")
        val SEED_RATIO = doublePreferencesKey("seed_ratio")
        val SEED_TIME_MINUTES = intPreferencesKey("seed_time_minutes")
        val DEFAULT_SAF_TREE_URI = stringPreferencesKey("default_saf_tree_uri")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ALLOW_LPD = booleanPreferencesKey("allow_lpd")
        val NOTIFICATION_PROMPT_SHOWN = booleanPreferencesKey("notification_prompt_shown")
        val PRE_ALLOCATE = booleanPreferencesKey("pre_allocate")
        val ADVANCE_DOWNLOAD_METHOD = booleanPreferencesKey("advance_download_method")
        val HTTP_SPEED_RECOVERY = booleanPreferencesKey("http_speed_recovery")
        val USE_OKHTTP_PROVIDER = booleanPreferencesKey("use_okhttp_provider")
        val AUTO_RESTART_NON_RESUMABLE = booleanPreferencesKey("auto_restart_non_resumable")
        val CONNECTION_TIMEOUT_SEC = intPreferencesKey("connection_timeout_sec")
        val RETRY_ENABLED = booleanPreferencesKey("retry_enabled")
        val RETRY_COUNT = intPreferencesKey("retry_count")
        val RETRY_INTERVAL_SEC = intPreferencesKey("retry_interval_sec")
        val ALWAYS_RETRY_UNRECOVERABLE = booleanPreferencesKey("always_retry_unrecoverable")
        val ACQUIRE_WAKE_LOCK = booleanPreferencesKey("acquire_wake_lock")
        val ACQUIRE_WIFI_LOCK = booleanPreferencesKey("acquire_wifi_lock")
        val BATTERY_STOP_PERCENT = intPreferencesKey("battery_stop_percent")
        val FILE_CATALOGING_ENABLED = booleanPreferencesKey("file_cataloging_enabled")
        val FORCE_PHONE_STORAGE_MULTIPART = booleanPreferencesKey("force_phone_storage_multipart")
        val DEFAULT_USER_AGENT_PRESET = stringPreferencesKey("default_user_agent_preset")
        val CUSTOM_USER_AGENT = stringPreferencesKey("custom_user_agent")
        val FILENAME_CONFLICT_MODE = stringPreferencesKey("filename_conflict_mode")
        val VISIBLE_TABS_CSV = stringPreferencesKey("visible_tabs_csv")
        val SHOW_TAB_COUNTS = booleanPreferencesKey("show_tab_counts")
        val PULL_TO_REFRESH_ENABLED = booleanPreferencesKey("pull_to_refresh_enabled")
        val ROW_ICON_ACTION = stringPreferencesKey("row_icon_action")
        val SHOW_PROGRESS_CHUNKS = booleanPreferencesKey("show_progress_chunks")
        val PROGRESS_TEXT_TEMPLATE = stringPreferencesKey("progress_text_template")
        val PROGRESS_BAR_HEIGHT_DP = intPreferencesKey("progress_bar_height_dp")
        val SPEED_UNIT_BITS_PER_SECOND = booleanPreferencesKey("speed_unit_bits_per_second")
        val SHOW_ACTIVE_TIME_IN_ETA = booleanPreferencesKey("show_active_time_in_eta")
        val SHOW_FULL_FILENAME_IN_BAR = booleanPreferencesKey("show_full_filename_in_bar")
        val BOTTOM_DOCKED_PROGRESS_BAR = booleanPreferencesKey("bottom_docked_progress_bar")
        val SHOW_BROWSER_FAB = booleanPreferencesKey("show_browser_fab")
        val SWAP_FAB_POSITIONS = booleanPreferencesKey("swap_fab_positions")
        val HIDE_HELP_BUTTONS = booleanPreferencesKey("hide_help_buttons")
        val ADVANCED_OPTIONS_DEFAULT_OPEN = booleanPreferencesKey("advanced_options_default_open")
        val SKIP_DOWNLOAD_EDITOR = booleanPreferencesKey("skip_download_editor")
        val AUTO_START_ON_SKIP_EDITOR = booleanPreferencesKey("auto_start_on_skip_editor")
        val SHOW_DIALOG_UNKNOWN_SIZE = booleanPreferencesKey("show_dialog_unknown_size")
        val SHOW_DIALOG_NOT_WIFI = booleanPreferencesKey("show_dialog_not_wifi")
        val SHOW_DIALOG_LARGE_FILE = booleanPreferencesKey("show_dialog_large_file")
        val LARGE_FILE_THRESHOLD_MB = intPreferencesKey("large_file_threshold_mb")
        val SHOW_DIALOG_PASSWORD_PROTECTED = booleanPreferencesKey("show_dialog_password_protected")
        val SHOW_DIALOG_TORRENT = booleanPreferencesKey("show_dialog_torrent")
        val AUTO_OPEN_HTML_PAGE = booleanPreferencesKey("auto_open_html_page")
        val BROWSER_SKIP_EDITOR_ENABLED = booleanPreferencesKey("browser_skip_editor_enabled")
        val CLIPBOARD_MONITOR_ENABLED = booleanPreferencesKey("clipboard_monitor_enabled")
        val CLIPBOARD_CAPTURE_ALL_VALID_URLS = booleanPreferencesKey("clipboard_capture_all_valid_urls")
        val CLIPBOARD_EXCLUDED_EXTENSIONS = stringPreferencesKey("clipboard_excluded_extensions")
        val CLIPBOARD_VIBRATION_MODE = stringPreferencesKey("clipboard_vibration_mode")
        val SUPPRESS_CAPTURE_TOASTS = booleanPreferencesKey("suppress_capture_toasts")
        val PERSISTENT_CLIPBOARD_NOTIFICATION = booleanPreferencesKey("persistent_clipboard_notification")
        val DOWNLOADER_URL_HANDLER_ENABLED = booleanPreferencesKey("downloader_url_handler_enabled")
    }

    private fun readSettings(prefs: Preferences): AppSettings = AppSettings(
        themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
        wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
        pauseOnMetered = prefs[Keys.PAUSE_ON_METERED] ?: false,
        maxConcurrentDownloads = (prefs[Keys.MAX_CONCURRENT] ?: 3).coerceIn(1, 16),
        defaultConnections = (prefs[Keys.DEFAULT_CONNECTIONS] ?: 8).coerceIn(1, 32),
        globalDownloadLimitKbps = (prefs[Keys.GLOBAL_DL_LIMIT_KBPS] ?: 0).coerceAtLeast(0),
        globalUploadLimitKbps = (prefs[Keys.GLOBAL_UL_LIMIT_KBPS] ?: 0).coerceAtLeast(0),
        speedLimitEnabled = prefs[Keys.SPEED_LIMIT_ENABLED] ?: false,
        seedRatio = (prefs[Keys.SEED_RATIO] ?: 1.0).coerceAtLeast(0.0),
        seedTimeMinutes = (prefs[Keys.SEED_TIME_MINUTES] ?: 60).coerceAtLeast(0),
        defaultSafTreeUri = prefs[Keys.DEFAULT_SAF_TREE_URI]?.takeIf { it.isNotBlank() },
        onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
        allowLocalPeerDiscovery = prefs[Keys.ALLOW_LPD] ?: false,
        notificationPromptShown = prefs[Keys.NOTIFICATION_PROMPT_SHOWN] ?: false,
        preAllocate = prefs[Keys.PRE_ALLOCATE] ?: true,
        advanceDownloadMethod = prefs[Keys.ADVANCE_DOWNLOAD_METHOD] ?: true,
        httpSpeedRecovery = prefs[Keys.HTTP_SPEED_RECOVERY] ?: true,
        useOkHttpProvider = prefs[Keys.USE_OKHTTP_PROVIDER] ?: true,
        autoRestartNonResumable = prefs[Keys.AUTO_RESTART_NON_RESUMABLE] ?: false,
        connectionTimeoutSec = (prefs[Keys.CONNECTION_TIMEOUT_SEC] ?: 60).coerceIn(5, 600),
        retryEnabled = prefs[Keys.RETRY_ENABLED] ?: true,
        retryCount = (prefs[Keys.RETRY_COUNT] ?: 999999).coerceAtLeast(0),
        retryIntervalSec = (prefs[Keys.RETRY_INTERVAL_SEC] ?: 5).coerceIn(0, 3600),
        alwaysRetryUnrecoverable = prefs[Keys.ALWAYS_RETRY_UNRECOVERABLE] ?: false,
        acquireWakeLock = prefs[Keys.ACQUIRE_WAKE_LOCK] ?: true,
        acquireWifiLock = prefs[Keys.ACQUIRE_WIFI_LOCK] ?: true,
        batteryStopPercent = (prefs[Keys.BATTERY_STOP_PERCENT] ?: 0).coerceIn(0, 100),
        fileCatalogingEnabled = prefs[Keys.FILE_CATALOGING_ENABLED] ?: true,
        forcePhoneStorageMultipart = prefs[Keys.FORCE_PHONE_STORAGE_MULTIPART] ?: false,
        defaultUserAgentPreset = prefs[Keys.DEFAULT_USER_AGENT_PRESET]
            ?.let { runCatching { UserAgentPreset.valueOf(it) }.getOrNull() }
            ?: UserAgentPreset.DEFAULT,
        customUserAgent = prefs[Keys.CUSTOM_USER_AGENT] ?: "",
        filenameConflictMode = prefs[Keys.FILENAME_CONFLICT_MODE]
            ?.let { runCatching { FilenameConflictMode.valueOf(it) }.getOrNull() }
            ?: FilenameConflictMode.AUTO_RENAME,
        visibleTabsCsv = prefs[Keys.VISIBLE_TABS_CSV] ?: "ALL,DOWNLOADING,FINISHED,ERROR,SCHEDULED",
        showTabCounts = prefs[Keys.SHOW_TAB_COUNTS] ?: true,
        pullToRefreshEnabled = prefs[Keys.PULL_TO_REFRESH_ENABLED] ?: true,
        rowIconAction = prefs[Keys.ROW_ICON_ACTION]
            ?.let { runCatching { RowIconAction.valueOf(it) }.getOrNull() }
            ?: RowIconAction.SELECT_ROW,
        showProgressChunks = prefs[Keys.SHOW_PROGRESS_CHUNKS] ?: true,
        progressTextTemplate = prefs[Keys.PROGRESS_TEXT_TEMPLATE] ?: "{percent}  {size}  {speed}  {eta}",
        progressBarHeightDp = (prefs[Keys.PROGRESS_BAR_HEIGHT_DP] ?: 8).coerceIn(4, 24),
        speedUnitBitsPerSecond = prefs[Keys.SPEED_UNIT_BITS_PER_SECOND] ?: false,
        showActiveTimeInEta = prefs[Keys.SHOW_ACTIVE_TIME_IN_ETA] ?: false,
        showFullFilenameInBar = prefs[Keys.SHOW_FULL_FILENAME_IN_BAR] ?: false,
        bottomDockedProgressBar = prefs[Keys.BOTTOM_DOCKED_PROGRESS_BAR] ?: false,
        showBrowserFab = prefs[Keys.SHOW_BROWSER_FAB] ?: false,
        swapFabPositions = prefs[Keys.SWAP_FAB_POSITIONS] ?: false,
        hideHelpButtons = prefs[Keys.HIDE_HELP_BUTTONS] ?: false,
        advancedOptionsDefaultOpen = prefs[Keys.ADVANCED_OPTIONS_DEFAULT_OPEN] ?: false,
        skipDownloadEditor = prefs[Keys.SKIP_DOWNLOAD_EDITOR] ?: false,
        autoStartOnSkipEditor = prefs[Keys.AUTO_START_ON_SKIP_EDITOR] ?: true,
        showDialogWhenUnknownSize = prefs[Keys.SHOW_DIALOG_UNKNOWN_SIZE] ?: false,
        showDialogWhenNotWifi = prefs[Keys.SHOW_DIALOG_NOT_WIFI] ?: false,
        showDialogWhenLargeFile = prefs[Keys.SHOW_DIALOG_LARGE_FILE] ?: false,
        largeFileThresholdMb = (prefs[Keys.LARGE_FILE_THRESHOLD_MB] ?: 100).coerceIn(1, 100_000),
        showDialogWhenPasswordProtected = prefs[Keys.SHOW_DIALOG_PASSWORD_PROTECTED] ?: false,
        showDialogWhenTorrent = prefs[Keys.SHOW_DIALOG_TORRENT] ?: false,
        autoOpenHtmlPage = prefs[Keys.AUTO_OPEN_HTML_PAGE] ?: false,
        browserSkipEditorEnabled = prefs[Keys.BROWSER_SKIP_EDITOR_ENABLED] ?: false,
        clipboardMonitorEnabled = prefs[Keys.CLIPBOARD_MONITOR_ENABLED] ?: false,
        clipboardCaptureAllValidUrls = prefs[Keys.CLIPBOARD_CAPTURE_ALL_VALID_URLS] ?: true,
        clipboardExcludedExtensions = prefs[Keys.CLIPBOARD_EXCLUDED_EXTENSIONS] ?: "jpg,jpeg,png,gif,webp,svg,ico,css,js",
        clipboardVibrationMode = prefs[Keys.CLIPBOARD_VIBRATION_MODE]
            ?.let { runCatching { VibrationMode.valueOf(it) }.getOrNull() }
            ?: VibrationMode.SUCCESS,
        suppressCaptureToasts = prefs[Keys.SUPPRESS_CAPTURE_TOASTS] ?: false,
        persistentClipboardNotification = prefs[Keys.PERSISTENT_CLIPBOARD_NOTIFICATION] ?: false,
        downloaderUrlHandlerEnabled = prefs[Keys.DOWNLOADER_URL_HANDLER_ENABLED] ?: true,
    )

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map(::readSettings)

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { prefs ->
            val next = transform(readSettings(prefs))
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = next.dynamicColor
            prefs[Keys.WIFI_ONLY] = next.wifiOnly
            prefs[Keys.PAUSE_ON_METERED] = next.pauseOnMetered
            prefs[Keys.MAX_CONCURRENT] = next.maxConcurrentDownloads.coerceIn(1, 16)
            prefs[Keys.DEFAULT_CONNECTIONS] = next.defaultConnections.coerceIn(1, 32)
            prefs[Keys.GLOBAL_DL_LIMIT_KBPS] = next.globalDownloadLimitKbps.coerceAtLeast(0)
            prefs[Keys.GLOBAL_UL_LIMIT_KBPS] = next.globalUploadLimitKbps.coerceAtLeast(0)
            prefs[Keys.SPEED_LIMIT_ENABLED] = next.speedLimitEnabled
            prefs[Keys.SEED_RATIO] = next.seedRatio.coerceAtLeast(0.0)
            prefs[Keys.SEED_TIME_MINUTES] = next.seedTimeMinutes.coerceAtLeast(0)
            if (next.defaultSafTreeUri.isNullOrBlank()) {
                prefs.remove(Keys.DEFAULT_SAF_TREE_URI)
            } else {
                prefs[Keys.DEFAULT_SAF_TREE_URI] = next.defaultSafTreeUri
            }
            prefs[Keys.ONBOARDING_COMPLETED] = next.onboardingCompleted
            prefs[Keys.ALLOW_LPD] = next.allowLocalPeerDiscovery
            prefs[Keys.NOTIFICATION_PROMPT_SHOWN] = next.notificationPromptShown
            prefs[Keys.PRE_ALLOCATE] = next.preAllocate
            prefs[Keys.ADVANCE_DOWNLOAD_METHOD] = next.advanceDownloadMethod
            prefs[Keys.HTTP_SPEED_RECOVERY] = next.httpSpeedRecovery
            prefs[Keys.USE_OKHTTP_PROVIDER] = next.useOkHttpProvider
            prefs[Keys.AUTO_RESTART_NON_RESUMABLE] = next.autoRestartNonResumable
            prefs[Keys.CONNECTION_TIMEOUT_SEC] = next.connectionTimeoutSec.coerceIn(5, 600)
            prefs[Keys.RETRY_ENABLED] = next.retryEnabled
            prefs[Keys.RETRY_COUNT] = next.retryCount.coerceAtLeast(0)
            prefs[Keys.RETRY_INTERVAL_SEC] = next.retryIntervalSec.coerceIn(0, 3600)
            prefs[Keys.ALWAYS_RETRY_UNRECOVERABLE] = next.alwaysRetryUnrecoverable
            prefs[Keys.ACQUIRE_WAKE_LOCK] = next.acquireWakeLock
            prefs[Keys.ACQUIRE_WIFI_LOCK] = next.acquireWifiLock
            prefs[Keys.BATTERY_STOP_PERCENT] = next.batteryStopPercent.coerceIn(0, 100)
            prefs[Keys.FILE_CATALOGING_ENABLED] = next.fileCatalogingEnabled
            prefs[Keys.FORCE_PHONE_STORAGE_MULTIPART] = next.forcePhoneStorageMultipart
            prefs[Keys.DEFAULT_USER_AGENT_PRESET] = next.defaultUserAgentPreset.name
            prefs[Keys.CUSTOM_USER_AGENT] = next.customUserAgent
            prefs[Keys.FILENAME_CONFLICT_MODE] = next.filenameConflictMode.name
            prefs[Keys.VISIBLE_TABS_CSV] = next.visibleTabsCsv
            prefs[Keys.SHOW_TAB_COUNTS] = next.showTabCounts
            prefs[Keys.PULL_TO_REFRESH_ENABLED] = next.pullToRefreshEnabled
            prefs[Keys.ROW_ICON_ACTION] = next.rowIconAction.name
            prefs[Keys.SHOW_PROGRESS_CHUNKS] = next.showProgressChunks
            prefs[Keys.PROGRESS_TEXT_TEMPLATE] = next.progressTextTemplate
            prefs[Keys.PROGRESS_BAR_HEIGHT_DP] = next.progressBarHeightDp.coerceIn(4, 24)
            prefs[Keys.SPEED_UNIT_BITS_PER_SECOND] = next.speedUnitBitsPerSecond
            prefs[Keys.SHOW_ACTIVE_TIME_IN_ETA] = next.showActiveTimeInEta
            prefs[Keys.SHOW_FULL_FILENAME_IN_BAR] = next.showFullFilenameInBar
            prefs[Keys.BOTTOM_DOCKED_PROGRESS_BAR] = next.bottomDockedProgressBar
            prefs[Keys.SHOW_BROWSER_FAB] = next.showBrowserFab
            prefs[Keys.SWAP_FAB_POSITIONS] = next.swapFabPositions
            prefs[Keys.HIDE_HELP_BUTTONS] = next.hideHelpButtons
            prefs[Keys.ADVANCED_OPTIONS_DEFAULT_OPEN] = next.advancedOptionsDefaultOpen
            prefs[Keys.SKIP_DOWNLOAD_EDITOR] = next.skipDownloadEditor
            prefs[Keys.AUTO_START_ON_SKIP_EDITOR] = next.autoStartOnSkipEditor
            prefs[Keys.SHOW_DIALOG_UNKNOWN_SIZE] = next.showDialogWhenUnknownSize
            prefs[Keys.SHOW_DIALOG_NOT_WIFI] = next.showDialogWhenNotWifi
            prefs[Keys.SHOW_DIALOG_LARGE_FILE] = next.showDialogWhenLargeFile
            prefs[Keys.LARGE_FILE_THRESHOLD_MB] = next.largeFileThresholdMb.coerceIn(1, 100_000)
            prefs[Keys.SHOW_DIALOG_PASSWORD_PROTECTED] = next.showDialogWhenPasswordProtected
            prefs[Keys.SHOW_DIALOG_TORRENT] = next.showDialogWhenTorrent
            prefs[Keys.AUTO_OPEN_HTML_PAGE] = next.autoOpenHtmlPage
            prefs[Keys.BROWSER_SKIP_EDITOR_ENABLED] = next.browserSkipEditorEnabled
            prefs[Keys.CLIPBOARD_MONITOR_ENABLED] = next.clipboardMonitorEnabled
            prefs[Keys.CLIPBOARD_CAPTURE_ALL_VALID_URLS] = next.clipboardCaptureAllValidUrls
            prefs[Keys.CLIPBOARD_EXCLUDED_EXTENSIONS] = next.clipboardExcludedExtensions
            prefs[Keys.CLIPBOARD_VIBRATION_MODE] = next.clipboardVibrationMode.name
            prefs[Keys.SUPPRESS_CAPTURE_TOASTS] = next.suppressCaptureToasts
            prefs[Keys.PERSISTENT_CLIPBOARD_NOTIFICATION] = next.persistentClipboardNotification
            prefs[Keys.DOWNLOADER_URL_HANDLER_ENABLED] = next.downloaderUrlHandlerEnabled
        }
    }
}
