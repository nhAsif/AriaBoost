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
        // Phase 3: Notifications
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val SUPPRESS_PROGRESS_SCREEN_OFF = booleanPreferencesKey("suppress_progress_screen_off")
        val HIDE_NOTIFICATIONS_LOCK_SCREEN = booleanPreferencesKey("hide_notifications_lock_screen")
        val SHOW_NOTIFICATIONS_LOCK_SCREEN_SILENTLY = booleanPreferencesKey("show_notifications_lock_screen_silently")
        val CLOSE_APP_ON_EXIT_CLICK = booleanPreferencesKey("close_app_on_exit_click")
        val SHOW_PROGRESS_BAR_NOTIFICATION = booleanPreferencesKey("show_progress_bar_notification")
        val SHOW_ACTION_BUTTONS_NOTIFICATION = booleanPreferencesKey("show_action_buttons_notification")
        val COMBINE_NOTIFICATIONS = booleanPreferencesKey("combine_notifications")
        val COMBINE_NOTIFICATIONS_DETAILED = booleanPreferencesKey("combine_notifications_detailed")
        val COMBINE_NOTIFICATIONS_SHOW_FILENAME = booleanPreferencesKey("combine_notifications_show_filename")
        val AUTO_CLEAR_NOTIFICATIONS = booleanPreferencesKey("auto_clear_notifications")
        val DISABLE_TOAST_ADDED_STARTED = booleanPreferencesKey("disable_toast_added_started")
        val SHOW_TOAST_ON_ERROR = booleanPreferencesKey("show_toast_on_error")
        val SHOW_TOAST_ON_COMPLETE = booleanPreferencesKey("show_toast_on_complete")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_RINGTONE_START = stringPreferencesKey("sound_ringtone_start")
        val SOUND_RINGTONE_ERROR = stringPreferencesKey("sound_ringtone_error")
        val SOUND_RINGTONE_COMPLETE = stringPreferencesKey("sound_ringtone_complete")
        val SOUND_RINGTONE_COMPLETE_ALL = stringPreferencesKey("sound_ringtone_complete_all")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val VIBRATE_START_MS = intPreferencesKey("vibrate_start_ms")
        val VIBRATE_ERROR_MS = intPreferencesKey("vibrate_error_ms")
        val VIBRATE_COMPLETE_MS = intPreferencesKey("vibrate_complete_ms")
        val VIBRATE_COMPLETE_ALL_MS = intPreferencesKey("vibrate_complete_all_ms")
        val MUTED_TASK_IDS_CSV = stringPreferencesKey("muted_task_ids_csv")
        val MUTED_CATEGORIES_CSV = stringPreferencesKey("muted_categories_csv")
        // Phase 3: Overlay
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val OVERLAY_COMBINE = booleanPreferencesKey("overlay_combine")
        val OVERLAY_INFO_FIELDS_CSV = stringPreferencesKey("overlay_info_fields_csv")
        val OVERLAY_WIDTH_DP = intPreferencesKey("overlay_width_dp")
        val OVERLAY_HEIGHT_DP = intPreferencesKey("overlay_height_dp")
        val OVERLAY_TEXT_SIZE_SP = intPreferencesKey("overlay_text_size_sp")
        val OVERLAY_TEXT_COLOR_HEX = stringPreferencesKey("overlay_text_color_hex")
        val OVERLAY_BG_COLOR_HEX = stringPreferencesKey("overlay_bg_color_hex")
        val OVERLAY_BAR_COLOR_HEX = stringPreferencesKey("overlay_bar_color_hex")
        val OVERLAY_H_ALIGN = stringPreferencesKey("overlay_h_align")
        val OVERLAY_V_ALIGN = stringPreferencesKey("overlay_v_align")
        val OVERLAY_H_OFFSET_PX = intPreferencesKey("overlay_h_offset_px")
        val OVERLAY_V_OFFSET_PX = intPreferencesKey("overlay_v_offset_px")
        val OVERLAY_DRAGGABLE = booleanPreferencesKey("overlay_draggable")
        // Phase 3: Scheduler & Automation
        val SCHEDULER_AUTO_ADD_NEW_LINKS = booleanPreferencesKey("scheduler_auto_add_new_links")
        val SCHEDULER_USE_ALARM_CLOCK = booleanPreferencesKey("scheduler_use_alarm_clock")
        val AUTO_REMOVE_LINK_AFTER_FINISH = booleanPreferencesKey("auto_remove_link_after_finish")
        val AUTO_MOVE_FILES_AFTER_FINISH = booleanPreferencesKey("auto_move_files_after_finish")
        val AUTO_MOVE_TARGET_SAF_URI = stringPreferencesKey("auto_move_target_saf_uri")
        val AUTO_DELETE_OLD_LINKS_DAYS = intPreferencesKey("auto_delete_old_links_days")
        val AUTO_DELETE_OLD_LINKS_ONLY_FINISHED = booleanPreferencesKey("auto_delete_old_links_only_finished")
        val AUTO_WIFI_OFF_ON_ALL_FINISH = booleanPreferencesKey("auto_wifi_off_on_all_finish")
        val AUTO_WIFI_OFF_ONLY_ALL_FINISHED = booleanPreferencesKey("auto_wifi_off_only_all_finished")
        val ALL_DONE_BEHAVIOR = intPreferencesKey("all_done_behavior")
        // Phase 5: BitTorrent & Magnet
        val TORRENT_DISABLED = booleanPreferencesKey("disable_torrent")
        val TORRENT_CLIENT_NAME = stringPreferencesKey("idm_pref_torrent_user_agent")
        val TORRENT_RANDOM_PORT = booleanPreferencesKey("use_random_port")
        val TORRENT_LISTEN_PORT = intPreferencesKey("custom_port_number")
        val TORRENT_DHT_ENABLED = booleanPreferencesKey("enable_dht")
        val TORRENT_LSD_ENABLED = booleanPreferencesKey("enable_lsd")
        val TORRENT_PEX_ENABLED = booleanPreferencesKey("enable_pex")
        val TORRENT_UTP_ENABLED = booleanPreferencesKey("enable_utp")
        val TORRENT_UPNP_ENABLED = booleanPreferencesKey("enable_upnp")
        val TORRENT_NAT_PMP_ENABLED = booleanPreferencesKey("enable_nat_pmp")
        val TORRENT_CONTACT_ALL_TRACKERS = booleanPreferencesKey("acatracker")
        val TORRENT_DEFAULT_TRACKERS = stringPreferencesKey("default_trackers")
        val TORRENT_TRACKER_LIST_URL = stringPreferencesKey("dturl")
        val TORRENT_VALIDATE_HTTPS_TRACKERS = booleanPreferencesKey("validate_https_trackers")
        val TORRENT_FETCH_MAGNET_METADATA = booleanPreferencesKey("idm_pref_fetch_metadata")
        val TORRENT_AUTO_SAVE_TORRENT_FILE = booleanPreferencesKey("auto_save_torrent_file")
        val TORRENT_AUTO_SAVE_TORRENT_DIR = stringPreferencesKey("auto_save_torrent_folder")
        val TORRENT_ADD_TRACKERS_TO_DUPLICATE = booleanPreferencesKey("idm_pref_add_tracker_auto")
        val TORRENT_DEFAULT_FOLDER_VIEW = booleanPreferencesKey("folder_view_default")
        val TORRENT_SHOW_PEER_INFO = booleanPreferencesKey("idm_pref_display_peerinfo")
        val TORRENT_ENCRYPT_INCOMING = intPreferencesKey("encrypt_incoming_connection")
        val TORRENT_ENCRYPT_OUTGOING = intPreferencesKey("encrypt_outgoing_connection")
        val TORRENT_ENCRYPT_LEVEL = intPreferencesKey("encrypt_level_connection")
        val TORRENT_IP_FILTER_ENABLED = booleanPreferencesKey("enable_ip_filtering")
        val TORRENT_IP_FILTER_PATH = stringPreferencesKey("ip_filter_path")
        val TORRENT_SEQUENTIAL_DEFAULT = booleanPreferencesKey("sequential_download")
        val TORRENT_FIRST_LAST_PIECES_DEFAULT = booleanPreferencesKey("torrent_first_last_pieces")
        val TORRENT_SEED_FINISHED = booleanPreferencesKey("seed_finished_torrent")
        val TORRENT_MAX_CONNECTIONS = intPreferencesKey("max_connection")
        val TORRENT_MAX_PEERS = intPreferencesKey("max_peers")
        val TORRENT_SEPARATE_DISK_THREAD = booleanPreferencesKey("torrent_disk_thread")
        val TORRENT_HASH_MEMORY_PIECE_SIZE = intPreferencesKey("torrent_hash_piece_size")
        val TORRENT_MERGE_DISK_WRITE_BUFFER = intPreferencesKey("torrent_merge_buffer_size")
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
        notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
        suppressProgressWhenScreenOff = prefs[Keys.SUPPRESS_PROGRESS_SCREEN_OFF] ?: false,
        hideNotificationsLockScreen = prefs[Keys.HIDE_NOTIFICATIONS_LOCK_SCREEN] ?: false,
        showNotificationsLockScreenSilently = prefs[Keys.SHOW_NOTIFICATIONS_LOCK_SCREEN_SILENTLY] ?: false,
        closeAppOnExitClick = prefs[Keys.CLOSE_APP_ON_EXIT_CLICK] ?: false,
        showProgressBarInNotification = prefs[Keys.SHOW_PROGRESS_BAR_NOTIFICATION] ?: true,
        showActionButtonsInNotification = prefs[Keys.SHOW_ACTION_BUTTONS_NOTIFICATION] ?: true,
        combineNotifications = prefs[Keys.COMBINE_NOTIFICATIONS] ?: false,
        combineNotificationsDetailed = prefs[Keys.COMBINE_NOTIFICATIONS_DETAILED] ?: true,
        combineNotificationsShowFilename = prefs[Keys.COMBINE_NOTIFICATIONS_SHOW_FILENAME] ?: false,
        autoClearNotifications = prefs[Keys.AUTO_CLEAR_NOTIFICATIONS] ?: false,
        disableToastDownloadAddedStarted = prefs[Keys.DISABLE_TOAST_ADDED_STARTED] ?: false,
        showToastOnError = prefs[Keys.SHOW_TOAST_ON_ERROR] ?: false,
        showToastOnComplete = prefs[Keys.SHOW_TOAST_ON_COMPLETE] ?: false,
        soundEnabled = prefs[Keys.SOUND_ENABLED] ?: false,
        soundRingtoneStart = prefs[Keys.SOUND_RINGTONE_START] ?: "",
        soundRingtoneError = prefs[Keys.SOUND_RINGTONE_ERROR] ?: "content://settings/system/notification_sound",
        soundRingtoneComplete = prefs[Keys.SOUND_RINGTONE_COMPLETE] ?: "content://settings/system/notification_sound",
        soundRingtoneCompleteAll = prefs[Keys.SOUND_RINGTONE_COMPLETE_ALL] ?: "content://settings/system/notification_sound",
        vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: false,
        vibrateStartMs = (prefs[Keys.VIBRATE_START_MS] ?: 0).coerceIn(0, 1000),
        vibrateErrorMs = (prefs[Keys.VIBRATE_ERROR_MS] ?: 30).coerceIn(0, 1000),
        vibrateCompleteMs = (prefs[Keys.VIBRATE_COMPLETE_MS] ?: 20).coerceIn(0, 1000),
        vibrateCompleteAllMs = (prefs[Keys.VIBRATE_COMPLETE_ALL_MS] ?: 20).coerceIn(0, 1000),
        mutedNotificationTaskIdsCsv = prefs[Keys.MUTED_TASK_IDS_CSV] ?: "",
        mutedNotificationCategoriesCsv = prefs[Keys.MUTED_CATEGORIES_CSV] ?: "",
        overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: false,
        overlayCombineNotifications = prefs[Keys.OVERLAY_COMBINE] ?: false,
        overlayInfoFieldsCsv = prefs[Keys.OVERLAY_INFO_FIELDS_CSV] ?: "FILE_NAME,PERCENT,SPEED,ETA",
        overlayWidthDp = (prefs[Keys.OVERLAY_WIDTH_DP] ?: 75).coerceIn(40, 320),
        overlayHeightDp = (prefs[Keys.OVERLAY_HEIGHT_DP] ?: 30).coerceIn(20, 200),
        overlayTextSizeSp = (prefs[Keys.OVERLAY_TEXT_SIZE_SP] ?: 11).coerceIn(8, 32),
        overlayTextColorHex = prefs[Keys.OVERLAY_TEXT_COLOR_HEX] ?: "#FFFFFF",
        overlayBackgroundColorHex = prefs[Keys.OVERLAY_BG_COLOR_HEX] ?: "#CCF46C36",
        overlayProgressBarColorHex = prefs[Keys.OVERLAY_BAR_COLOR_HEX] ?: "#CC8CA638",
        overlayHorizontalAlign = prefs[Keys.OVERLAY_H_ALIGN]
            ?.let { runCatching { OverlayHorizontalAlign.valueOf(it) }.getOrNull() }
            ?: OverlayHorizontalAlign.LEFT,
        overlayVerticalAlign = prefs[Keys.OVERLAY_V_ALIGN]
            ?.let { runCatching { OverlayVerticalAlign.valueOf(it) }.getOrNull() }
            ?: OverlayVerticalAlign.TOP,
        overlayHorizontalOffsetPx = (prefs[Keys.OVERLAY_H_OFFSET_PX] ?: 0).coerceIn(0, 1000),
        overlayVerticalOffsetPx = (prefs[Keys.OVERLAY_V_OFFSET_PX] ?: 0).coerceIn(0, 1000),
        overlayDraggable = prefs[Keys.OVERLAY_DRAGGABLE] ?: true,
        schedulerAutoAddNewLinks = prefs[Keys.SCHEDULER_AUTO_ADD_NEW_LINKS] ?: true,
        schedulerUseAlarmClock = prefs[Keys.SCHEDULER_USE_ALARM_CLOCK] ?: false,
        autoRemoveLinkAfterFinish = prefs[Keys.AUTO_REMOVE_LINK_AFTER_FINISH] ?: false,
        autoMoveFilesAfterFinish = prefs[Keys.AUTO_MOVE_FILES_AFTER_FINISH] ?: false,
        autoMoveTargetSafTreeUri = prefs[Keys.AUTO_MOVE_TARGET_SAF_URI]?.takeIf { it.isNotBlank() },
        autoDeleteOldLinksDays = (prefs[Keys.AUTO_DELETE_OLD_LINKS_DAYS] ?: 0).coerceAtLeast(0),
        autoDeleteOldLinksOnlyFinished = prefs[Keys.AUTO_DELETE_OLD_LINKS_ONLY_FINISHED] ?: true,
        autoWifiOffOnAllFinish = prefs[Keys.AUTO_WIFI_OFF_ON_ALL_FINISH] ?: false,
        autoWifiOffOnlyWhenAllFinished = prefs[Keys.AUTO_WIFI_OFF_ONLY_ALL_FINISHED] ?: false,
        allDoneBehavior = AllDoneBehavior.fromCode(prefs[Keys.ALL_DONE_BEHAVIOR] ?: AllDoneBehavior.DEFAULT.code),
        torrentDisabled = prefs[Keys.TORRENT_DISABLED] ?: false,
        torrentClientName = prefs[Keys.TORRENT_CLIENT_NAME] ?: "",
        torrentRandomPort = prefs[Keys.TORRENT_RANDOM_PORT] ?: true,
        torrentListenPort = (prefs[Keys.TORRENT_LISTEN_PORT] ?: 6881).coerceIn(1024, 65535),
        torrentDhtEnabled = prefs[Keys.TORRENT_DHT_ENABLED] ?: true,
        torrentLsdEnabled = prefs[Keys.TORRENT_LSD_ENABLED] ?: true,
        torrentPexEnabled = prefs[Keys.TORRENT_PEX_ENABLED] ?: true,
        torrentUtpEnabled = prefs[Keys.TORRENT_UTP_ENABLED] ?: false,
        torrentUpnpEnabled = prefs[Keys.TORRENT_UPNP_ENABLED] ?: true,
        torrentNatPmpEnabled = prefs[Keys.TORRENT_NAT_PMP_ENABLED] ?: true,
        torrentContactAllTrackers = prefs[Keys.TORRENT_CONTACT_ALL_TRACKERS] ?: true,
        torrentDefaultTrackers = prefs[Keys.TORRENT_DEFAULT_TRACKERS] ?: "",
        torrentTrackerListUrl = prefs[Keys.TORRENT_TRACKER_LIST_URL] ?: "",
        torrentValidateHttpsTrackers = prefs[Keys.TORRENT_VALIDATE_HTTPS_TRACKERS] ?: false,
        torrentFetchMagnetMetadata = prefs[Keys.TORRENT_FETCH_MAGNET_METADATA] ?: true,
        torrentAutoSaveTorrentFile = prefs[Keys.TORRENT_AUTO_SAVE_TORRENT_FILE] ?: false,
        torrentAutoSaveTorrentDir = prefs[Keys.TORRENT_AUTO_SAVE_TORRENT_DIR]?.takeIf { it.isNotBlank() },
        torrentAddTrackersToDuplicate = prefs[Keys.TORRENT_ADD_TRACKERS_TO_DUPLICATE] ?: false,
        torrentDefaultFolderView = prefs[Keys.TORRENT_DEFAULT_FOLDER_VIEW] ?: false,
        torrentShowPeerInfo = prefs[Keys.TORRENT_SHOW_PEER_INFO] ?: false,
        torrentEncryptIncoming = TorrentEncryptionMode.fromCode(prefs[Keys.TORRENT_ENCRYPT_INCOMING] ?: TorrentEncryptionMode.PREFER.code),
        torrentEncryptOutgoing = TorrentEncryptionMode.fromCode(prefs[Keys.TORRENT_ENCRYPT_OUTGOING] ?: TorrentEncryptionMode.PREFER.code),
        torrentEncryptLevel = TorrentEncryptionLevel.fromCode(prefs[Keys.TORRENT_ENCRYPT_LEVEL] ?: TorrentEncryptionLevel.BOTH.code),
        torrentIpFilterEnabled = prefs[Keys.TORRENT_IP_FILTER_ENABLED] ?: false,
        torrentIpFilterPath = prefs[Keys.TORRENT_IP_FILTER_PATH]?.takeIf { it.isNotBlank() },
        torrentSequentialDefault = prefs[Keys.TORRENT_SEQUENTIAL_DEFAULT] ?: false,
        torrentFirstLastPiecesDefault = prefs[Keys.TORRENT_FIRST_LAST_PIECES_DEFAULT] ?: false,
        torrentSeedFinished = prefs[Keys.TORRENT_SEED_FINISHED] ?: false,
        torrentMaxConnections = (prefs[Keys.TORRENT_MAX_CONNECTIONS] ?: 500).coerceIn(1, 5000),
        torrentMaxPeers = (prefs[Keys.TORRENT_MAX_PEERS] ?: 500).coerceIn(1, 5000),
        torrentSeparateDiskThread = prefs[Keys.TORRENT_SEPARATE_DISK_THREAD] ?: true,
        torrentHashMemoryPieceSizeBytes = (prefs[Keys.TORRENT_HASH_MEMORY_PIECE_SIZE] ?: 4_194_304).coerceAtLeast(0),
        torrentMergeDiskWriteBufferBytes = (prefs[Keys.TORRENT_MERGE_DISK_WRITE_BUFFER] ?: 1_048_576).coerceAtLeast(0),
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
            prefs[Keys.NOTIFICATIONS_ENABLED] = next.notificationsEnabled
            prefs[Keys.SUPPRESS_PROGRESS_SCREEN_OFF] = next.suppressProgressWhenScreenOff
            prefs[Keys.HIDE_NOTIFICATIONS_LOCK_SCREEN] = next.hideNotificationsLockScreen
            prefs[Keys.SHOW_NOTIFICATIONS_LOCK_SCREEN_SILENTLY] = next.showNotificationsLockScreenSilently
            prefs[Keys.CLOSE_APP_ON_EXIT_CLICK] = next.closeAppOnExitClick
            prefs[Keys.SHOW_PROGRESS_BAR_NOTIFICATION] = next.showProgressBarInNotification
            prefs[Keys.SHOW_ACTION_BUTTONS_NOTIFICATION] = next.showActionButtonsInNotification
            prefs[Keys.COMBINE_NOTIFICATIONS] = next.combineNotifications
            prefs[Keys.COMBINE_NOTIFICATIONS_DETAILED] = next.combineNotificationsDetailed
            prefs[Keys.COMBINE_NOTIFICATIONS_SHOW_FILENAME] = next.combineNotificationsShowFilename
            prefs[Keys.AUTO_CLEAR_NOTIFICATIONS] = next.autoClearNotifications
            prefs[Keys.DISABLE_TOAST_ADDED_STARTED] = next.disableToastDownloadAddedStarted
            prefs[Keys.SHOW_TOAST_ON_ERROR] = next.showToastOnError
            prefs[Keys.SHOW_TOAST_ON_COMPLETE] = next.showToastOnComplete
            prefs[Keys.SOUND_ENABLED] = next.soundEnabled
            prefs[Keys.SOUND_RINGTONE_START] = next.soundRingtoneStart
            prefs[Keys.SOUND_RINGTONE_ERROR] = next.soundRingtoneError
            prefs[Keys.SOUND_RINGTONE_COMPLETE] = next.soundRingtoneComplete
            prefs[Keys.SOUND_RINGTONE_COMPLETE_ALL] = next.soundRingtoneCompleteAll
            prefs[Keys.VIBRATION_ENABLED] = next.vibrationEnabled
            prefs[Keys.VIBRATE_START_MS] = next.vibrateStartMs.coerceIn(0, 1000)
            prefs[Keys.VIBRATE_ERROR_MS] = next.vibrateErrorMs.coerceIn(0, 1000)
            prefs[Keys.VIBRATE_COMPLETE_MS] = next.vibrateCompleteMs.coerceIn(0, 1000)
            prefs[Keys.VIBRATE_COMPLETE_ALL_MS] = next.vibrateCompleteAllMs.coerceIn(0, 1000)
            prefs[Keys.MUTED_TASK_IDS_CSV] = next.mutedNotificationTaskIdsCsv
            prefs[Keys.MUTED_CATEGORIES_CSV] = next.mutedNotificationCategoriesCsv
            prefs[Keys.OVERLAY_ENABLED] = next.overlayEnabled
            prefs[Keys.OVERLAY_COMBINE] = next.overlayCombineNotifications
            prefs[Keys.OVERLAY_INFO_FIELDS_CSV] = next.overlayInfoFieldsCsv
            prefs[Keys.OVERLAY_WIDTH_DP] = next.overlayWidthDp.coerceIn(40, 320)
            prefs[Keys.OVERLAY_HEIGHT_DP] = next.overlayHeightDp.coerceIn(20, 200)
            prefs[Keys.OVERLAY_TEXT_SIZE_SP] = next.overlayTextSizeSp.coerceIn(8, 32)
            prefs[Keys.OVERLAY_TEXT_COLOR_HEX] = next.overlayTextColorHex
            prefs[Keys.OVERLAY_BG_COLOR_HEX] = next.overlayBackgroundColorHex
            prefs[Keys.OVERLAY_BAR_COLOR_HEX] = next.overlayProgressBarColorHex
            prefs[Keys.OVERLAY_H_ALIGN] = next.overlayHorizontalAlign.name
            prefs[Keys.OVERLAY_V_ALIGN] = next.overlayVerticalAlign.name
            prefs[Keys.OVERLAY_H_OFFSET_PX] = next.overlayHorizontalOffsetPx.coerceIn(0, 1000)
            prefs[Keys.OVERLAY_V_OFFSET_PX] = next.overlayVerticalOffsetPx.coerceIn(0, 1000)
            prefs[Keys.OVERLAY_DRAGGABLE] = next.overlayDraggable
            prefs[Keys.SCHEDULER_AUTO_ADD_NEW_LINKS] = next.schedulerAutoAddNewLinks
            prefs[Keys.SCHEDULER_USE_ALARM_CLOCK] = next.schedulerUseAlarmClock
            prefs[Keys.AUTO_REMOVE_LINK_AFTER_FINISH] = next.autoRemoveLinkAfterFinish
            prefs[Keys.AUTO_MOVE_FILES_AFTER_FINISH] = next.autoMoveFilesAfterFinish
            if (next.autoMoveTargetSafTreeUri.isNullOrBlank()) {
                prefs.remove(Keys.AUTO_MOVE_TARGET_SAF_URI)
            } else {
                prefs[Keys.AUTO_MOVE_TARGET_SAF_URI] = next.autoMoveTargetSafTreeUri
            }
            prefs[Keys.AUTO_DELETE_OLD_LINKS_DAYS] = next.autoDeleteOldLinksDays.coerceAtLeast(0)
            prefs[Keys.AUTO_DELETE_OLD_LINKS_ONLY_FINISHED] = next.autoDeleteOldLinksOnlyFinished
            prefs[Keys.AUTO_WIFI_OFF_ON_ALL_FINISH] = next.autoWifiOffOnAllFinish
            prefs[Keys.AUTO_WIFI_OFF_ONLY_ALL_FINISHED] = next.autoWifiOffOnlyWhenAllFinished
            prefs[Keys.ALL_DONE_BEHAVIOR] = next.allDoneBehavior.code
            prefs[Keys.TORRENT_DISABLED] = next.torrentDisabled
            prefs[Keys.TORRENT_CLIENT_NAME] = next.torrentClientName
            prefs[Keys.TORRENT_RANDOM_PORT] = next.torrentRandomPort
            prefs[Keys.TORRENT_LISTEN_PORT] = next.torrentListenPort.coerceIn(1024, 65535)
            prefs[Keys.TORRENT_DHT_ENABLED] = next.torrentDhtEnabled
            prefs[Keys.TORRENT_LSD_ENABLED] = next.torrentLsdEnabled
            prefs[Keys.TORRENT_PEX_ENABLED] = next.torrentPexEnabled
            prefs[Keys.TORRENT_UTP_ENABLED] = next.torrentUtpEnabled
            prefs[Keys.TORRENT_UPNP_ENABLED] = next.torrentUpnpEnabled
            prefs[Keys.TORRENT_NAT_PMP_ENABLED] = next.torrentNatPmpEnabled
            prefs[Keys.TORRENT_CONTACT_ALL_TRACKERS] = next.torrentContactAllTrackers
            prefs[Keys.TORRENT_DEFAULT_TRACKERS] = next.torrentDefaultTrackers
            prefs[Keys.TORRENT_TRACKER_LIST_URL] = next.torrentTrackerListUrl
            prefs[Keys.TORRENT_VALIDATE_HTTPS_TRACKERS] = next.torrentValidateHttpsTrackers
            prefs[Keys.TORRENT_FETCH_MAGNET_METADATA] = next.torrentFetchMagnetMetadata
            prefs[Keys.TORRENT_AUTO_SAVE_TORRENT_FILE] = next.torrentAutoSaveTorrentFile
            if (next.torrentAutoSaveTorrentDir.isNullOrBlank()) {
                prefs.remove(Keys.TORRENT_AUTO_SAVE_TORRENT_DIR)
            } else {
                prefs[Keys.TORRENT_AUTO_SAVE_TORRENT_DIR] = next.torrentAutoSaveTorrentDir
            }
            prefs[Keys.TORRENT_ADD_TRACKERS_TO_DUPLICATE] = next.torrentAddTrackersToDuplicate
            prefs[Keys.TORRENT_DEFAULT_FOLDER_VIEW] = next.torrentDefaultFolderView
            prefs[Keys.TORRENT_SHOW_PEER_INFO] = next.torrentShowPeerInfo
            prefs[Keys.TORRENT_ENCRYPT_INCOMING] = next.torrentEncryptIncoming.code
            prefs[Keys.TORRENT_ENCRYPT_OUTGOING] = next.torrentEncryptOutgoing.code
            prefs[Keys.TORRENT_ENCRYPT_LEVEL] = next.torrentEncryptLevel.code
            prefs[Keys.TORRENT_IP_FILTER_ENABLED] = next.torrentIpFilterEnabled
            if (next.torrentIpFilterPath.isNullOrBlank()) {
                prefs.remove(Keys.TORRENT_IP_FILTER_PATH)
            } else {
                prefs[Keys.TORRENT_IP_FILTER_PATH] = next.torrentIpFilterPath
            }
            prefs[Keys.TORRENT_SEQUENTIAL_DEFAULT] = next.torrentSequentialDefault
            prefs[Keys.TORRENT_FIRST_LAST_PIECES_DEFAULT] = next.torrentFirstLastPiecesDefault
            prefs[Keys.TORRENT_SEED_FINISHED] = next.torrentSeedFinished
            prefs[Keys.TORRENT_MAX_CONNECTIONS] = next.torrentMaxConnections.coerceIn(1, 5000)
            prefs[Keys.TORRENT_MAX_PEERS] = next.torrentMaxPeers.coerceIn(1, 5000)
            prefs[Keys.TORRENT_SEPARATE_DISK_THREAD] = next.torrentSeparateDiskThread
            prefs[Keys.TORRENT_HASH_MEMORY_PIECE_SIZE] = next.torrentHashMemoryPieceSizeBytes.coerceAtLeast(0)
            prefs[Keys.TORRENT_MERGE_DISK_WRITE_BUFFER] = next.torrentMergeDiskWriteBufferBytes.coerceAtLeast(0)
        }
    }
}
