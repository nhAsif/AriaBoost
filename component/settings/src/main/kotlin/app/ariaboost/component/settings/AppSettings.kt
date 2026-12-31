package app.ariaboost.component.settings

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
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
    val seedRatio: Double = 1.0,
    val seedTimeMinutes: Int = 60,
    val defaultSafTreeUri: String? = null,
    val onboardingCompleted: Boolean = false,
    val allowLocalPeerDiscovery: Boolean = false,
    val notificationPromptShown: Boolean = false,
)
