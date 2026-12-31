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

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val wifiOnly: Boolean = false,
    val pauseOnMetered: Boolean = false,
    val maxConcurrentDownloads: Int = 3,
    val defaultConnections: Int = 8,
    val globalDownloadLimitKbps: Int = 0,
    val globalUploadLimitKbps: Int = 0,
    val speedLimitEnabled: Boolean = false,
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
) {
    fun resolveUserAgent(): String = when (defaultUserAgentPreset) {
        UserAgentPreset.CUSTOM -> customUserAgent.trim()
        else -> defaultUserAgentPreset.userAgent
    }
}
