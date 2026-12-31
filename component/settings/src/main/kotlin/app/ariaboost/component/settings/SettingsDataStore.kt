package app.ariaboost.component.settings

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
        val SEED_RATIO = doublePreferencesKey("seed_ratio")
        val SEED_TIME_MINUTES = intPreferencesKey("seed_time_minutes")
        val DEFAULT_SAF_TREE_URI = stringPreferencesKey("default_saf_tree_uri")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ALLOW_LPD = booleanPreferencesKey("allow_lpd")
        val NOTIFICATION_PROMPT_SHOWN = booleanPreferencesKey("notification_prompt_shown")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
            wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
            pauseOnMetered = prefs[Keys.PAUSE_ON_METERED] ?: false,
            maxConcurrentDownloads = (prefs[Keys.MAX_CONCURRENT] ?: 3).coerceIn(1, 16),
            defaultConnections = (prefs[Keys.DEFAULT_CONNECTIONS] ?: 8).coerceIn(1, 16),
            globalDownloadLimitKbps = (prefs[Keys.GLOBAL_DL_LIMIT_KBPS] ?: 0).coerceAtLeast(0),
            globalUploadLimitKbps = (prefs[Keys.GLOBAL_UL_LIMIT_KBPS] ?: 0).coerceAtLeast(0),
            seedRatio = (prefs[Keys.SEED_RATIO] ?: 1.0).coerceAtLeast(0.0),
            seedTimeMinutes = (prefs[Keys.SEED_TIME_MINUTES] ?: 60).coerceAtLeast(0),
            defaultSafTreeUri = prefs[Keys.DEFAULT_SAF_TREE_URI]?.takeIf { it.isNotBlank() },
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            allowLocalPeerDiscovery = prefs[Keys.ALLOW_LPD] ?: false,
            notificationPromptShown = prefs[Keys.NOTIFICATION_PROMPT_SHOWN] ?: false,
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { prefs ->
            val current = AppSettings(
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
                dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
                wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
                pauseOnMetered = prefs[Keys.PAUSE_ON_METERED] ?: false,
                maxConcurrentDownloads = (prefs[Keys.MAX_CONCURRENT] ?: 3).coerceIn(1, 16),
                defaultConnections = (prefs[Keys.DEFAULT_CONNECTIONS] ?: 8).coerceIn(1, 16),
                globalDownloadLimitKbps = (prefs[Keys.GLOBAL_DL_LIMIT_KBPS] ?: 0).coerceAtLeast(0),
                globalUploadLimitKbps = (prefs[Keys.GLOBAL_UL_LIMIT_KBPS] ?: 0).coerceAtLeast(0),
                seedRatio = (prefs[Keys.SEED_RATIO] ?: 1.0).coerceAtLeast(0.0),
                seedTimeMinutes = (prefs[Keys.SEED_TIME_MINUTES] ?: 60).coerceAtLeast(0),
                defaultSafTreeUri = prefs[Keys.DEFAULT_SAF_TREE_URI]?.takeIf { it.isNotBlank() },
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                allowLocalPeerDiscovery = prefs[Keys.ALLOW_LPD] ?: false,
                notificationPromptShown = prefs[Keys.NOTIFICATION_PROMPT_SHOWN] ?: false,
            )
            val next = transform(current)
            prefs[Keys.THEME_MODE] = next.themeMode.name
            prefs[Keys.DYNAMIC_COLOR] = next.dynamicColor
            prefs[Keys.WIFI_ONLY] = next.wifiOnly
            prefs[Keys.PAUSE_ON_METERED] = next.pauseOnMetered
            prefs[Keys.MAX_CONCURRENT] = next.maxConcurrentDownloads.coerceIn(1, 16)
            prefs[Keys.DEFAULT_CONNECTIONS] = next.defaultConnections.coerceIn(1, 16)
            prefs[Keys.GLOBAL_DL_LIMIT_KBPS] = next.globalDownloadLimitKbps.coerceAtLeast(0)
            prefs[Keys.GLOBAL_UL_LIMIT_KBPS] = next.globalUploadLimitKbps.coerceAtLeast(0)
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
        }
    }
}
