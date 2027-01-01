package com.ariaboost.app.feature.settings

data class SettingsRegistryEntry(
    val key: String,
    val title: String,
    val summary: String,
    val category: String,
    val keywords: List<String> = emptyList(),
)

object SettingsRegistry {
    val entries: List<SettingsRegistryEntry> = listOf(
        SettingsRegistryEntry("wifi_only", "Wi-Fi only", "Pause downloads when disconnected from Wi-Fi", "Network", listOf("mobile", "data", "cellular")),
        SettingsRegistryEntry("pause_on_metered", "Pause on metered network", "Stop active transfers on metered mobile data", "Network", listOf("hotspot", "data")),
        SettingsRegistryEntry("max_concurrent", "Simultaneous downloads", "Number of active downloads at once", "Network", listOf("queue", "parallel")),
        SettingsRegistryEntry("default_connections", "Default parts", "Parallel connections per download (1-32)", "Engine", listOf("split", "threads", "connections")),
        SettingsRegistryEntry("pre_allocate", "Pre-allocate files", "Reserve disk space before downloading", "Engine", listOf("disk", "trunc")),
        SettingsRegistryEntry("okhttp_provider", "OkHttp fallback engine", "Use OkHttp for HTTP/2 and >16-part downloads", "Engine", listOf("http2", "transport")),
        SettingsRegistryEntry("speed_recovery", "HTTP speed recovery", "Reassign stalled tail bytes to idle workers", "Engine", listOf("stall", "chunk")),
        SettingsRegistryEntry("retry_enabled", "Auto-retry failed downloads", "Retry transient errors automatically", "Retry", listOf("retries", "timeout")),
        SettingsRegistryEntry("retry_count", "Retry count", "0 means unlimited retries", "Retry", listOf("max-tries", "unlimited")),
        SettingsRegistryEntry("retry_interval", "Retry interval", "Seconds to wait between retries", "Retry", listOf("backoff", "wait")),
        SettingsRegistryEntry("wake_lock", "Keep CPU awake", "Hold WakeLock while downloads are active", "Power", listOf("screen", "sleep")),
        SettingsRegistryEntry("wifi_lock", "Keep Wi-Fi awake", "Hold WifiLock while downloads are active", "Power", listOf("sleep", "idle")),
        SettingsRegistryEntry("battery_stop", "Stop on low battery", "Pause queue below threshold when unplugged", "Power", listOf("charging", "percent")),
        SettingsRegistryEntry("file_cataloging", "File cataloging", "Sort downloads into category subfolders", "Storage", listOf("folders", "subtitles", "video")),
        SettingsRegistryEntry("domain_part_limits", "Domain part limits", "Cap parallel parts per host", "Rules", listOf("host", "throttle", "split")),
        SettingsRegistryEntry("website_limits", "Website download limits", "Cap simultaneous downloads per domain", "Rules", listOf("concurrent", "host")),
        SettingsRegistryEntry("saved_credentials", "Saved HTTP credentials", "Manage encrypted HTTP basic auth logins", "Security", listOf("password", "auth", "login")),
        SettingsRegistryEntry("notifications", "Notifications", "Combined alerts, lock screen, sound, vibration, and toasts", "Alerts", listOf("ringtone", "vibrate", "toast", "mute")),
        SettingsRegistryEntry("overlay", "Overlay progress window", "Floating on-top progress box over other apps", "Alerts", listOf("floating", "bubble", "window")),
        SettingsRegistryEntry("scheduler", "Scheduler", "Exact-alarm download windows and recurrence rules", "Automation", listOf("alarm", "timer", "repeat")),
        SettingsRegistryEntry("automation", "Automation", "Auto-move files, prune old links, and completion behavior", "Automation", listOf("wifi", "exit", "cleanup")),
        SettingsRegistryEntry("torrent_settings", "BitTorrent settings", "Discovery, encryption, trackers, IP filter, and disk buffer tuning", "BitTorrent", listOf("magnet", "dht", "pex", "lsd", "tracker", "ipfilter", "seed")),
        SettingsRegistryEntry("torrent_disable", "Disable BitTorrent", "Hide torrent actions and ignore magnet/.torrent links", "BitTorrent", listOf("magnet", "off")),
        SettingsRegistryEntry("torrent_trackers", "Default trackers", "Manage tracker list URL and automatic tracker fetching", "BitTorrent", listOf("announce", "udp", "dturl")),
        SettingsRegistryEntry("torrent_encryption", "Torrent encryption", "Incoming/outgoing peer encryption mode and level", "BitTorrent", listOf("crypto", "arc4", "handshake")),
        SettingsRegistryEntry("torrent_ip_filter", "IP filter", "Import .dat or .p2p blocklist file for BitTorrent", "BitTorrent", listOf("blocklist", "dat", "p2p")),
        SettingsRegistryEntry("torrent_peer_info", "Show peer info", "Toggle live peer list tab for stability", "BitTorrent", listOf("peers", "low-end")),
        SettingsRegistryEntry("speed_limiter_cascade", "Apply speed limit to all", "Cascade global speed limit to new and existing downloads", "Engine", listOf("throttle", "limit", "cascade")),
        SettingsRegistryEntry("keep_screen_on", "Keep screen on", "Always keep screen on while app is open", "Power", listOf("awake", "screen", "display")),
        SettingsRegistryEntry("companion_open_sheet", "Use AriaBoost open sheet", "Use custom open-with sheet for files and links", "General", listOf("open", "sheet", "links")),
        SettingsRegistryEntry("disable_subtitle_capture", "Disable subtitle capture", "Stop automatic subtitle capture in browser", "Media", listOf("subtitles", "srt", "vtt")),
        SettingsRegistryEntry("download_subtitles_videos_folder", "Download subtitles in video folder", "Save subtitles alongside videos", "Storage", listOf("subtitles", "folder", "video")),
        SettingsRegistryEntry("hide_vpn_message", "Hide VPN offer", "Hide VPN offer message when disconnected", "General", listOf("vpn", "banner", "message")),
        SettingsRegistryEntry("open_browser_home_back_lp", "Open browser on home back long-press", "Long-press back on home screen to open browser", "Browser", listOf("back", "shortcut", "browser")),
    )
}
