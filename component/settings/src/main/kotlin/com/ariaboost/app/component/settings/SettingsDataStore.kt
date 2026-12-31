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
        }
    }
}
