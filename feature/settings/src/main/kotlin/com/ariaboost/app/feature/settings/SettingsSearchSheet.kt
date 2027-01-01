package com.ariaboost.app.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp

fun searchSettingsRegistry(
    query: String,
    entries: List<SettingsRegistryEntry> = SettingsRegistry.entries,
): List<SettingsRegistryEntry> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return entries
    return entries.filter { entry ->
        entry.title.lowercase().contains(q) ||
            entry.summary.lowercase().contains(q) ||
            entry.category.lowercase().contains(q) ||
            entry.key.lowercase().contains(q) ||
            entry.keywords.any { it.lowercase().contains(q) }
    }
}

internal enum class SettingsSearchTarget {
    DOMAIN_PART_LIMITS,
    WEBSITE_LIMITS,
    SAVED_CREDENTIALS,
    NOTIFICATIONS,
    OVERLAY,
    SCHEDULER,
    AUTOMATION,
    TORRENT,
    QS_TILES,
    SDK_ACCESS,
    ONE_TIME_MESSAGES,
    FEEDBACK_DIALOG,
    HELP_CHANGELOG,
    INT_SETTING,
    BOOLEAN_SETTING,
    SEARCH_ENGINES,
}

internal fun resolveSettingsSearchTarget(key: String): SettingsSearchTarget? = when (key) {
    "domain_part_limits" -> SettingsSearchTarget.DOMAIN_PART_LIMITS
    "website_limits" -> SettingsSearchTarget.WEBSITE_LIMITS
    "saved_credentials" -> SettingsSearchTarget.SAVED_CREDENTIALS
    "notifications" -> SettingsSearchTarget.NOTIFICATIONS
    "overlay" -> SettingsSearchTarget.OVERLAY
    "scheduler" -> SettingsSearchTarget.SCHEDULER
    "automation" -> SettingsSearchTarget.AUTOMATION
    "torrent_settings",
    "torrent_disable",
    "torrent_trackers",
    "torrent_encryption",
    "torrent_ip_filter",
    "torrent_peer_info",
    -> SettingsSearchTarget.TORRENT
    "qs_tiles" -> SettingsSearchTarget.QS_TILES
    "sdk_access" -> SettingsSearchTarget.SDK_ACCESS
    "one_time_messages" -> SettingsSearchTarget.ONE_TIME_MESSAGES
    "feedback", "diagnostics", "logcat_capture" -> SettingsSearchTarget.FEEDBACK_DIALOG
    "battery_optimization", "changelog" -> SettingsSearchTarget.HELP_CHANGELOG
    "max_concurrent",
    "default_connections",
    "retry_count",
    "retry_interval",
    "battery_stop",
    -> SettingsSearchTarget.INT_SETTING
    "wifi_only",
    "pause_on_metered",
    "pre_allocate",
    "okhttp_provider",
    "speed_recovery",
    "retry_enabled",
    "wake_lock",
    "wifi_lock",
    "file_cataloging",
    "speed_limiter_cascade",
    "keep_screen_on",
    "companion_open_sheet",
    "disable_subtitle_capture",
    "download_subtitles_videos_folder",
    "hide_vpn_message",
    "open_browser_home_back_lp",
    "bookmark_show_folders_first",
    "exclude_bookmark_search_sug",
    "allow_bookmarklet_search_sug",
    "browser_news_feed",
    -> SettingsSearchTarget.BOOLEAN_SETTING
    "browser_search_engines" -> SettingsSearchTarget.SEARCH_ENGINES
    else -> null
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSearchSheet(
    onSelect: (SettingsRegistryEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    val results = remember(query) { searchSettingsRegistry(query) }
    var isImeVisible by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = !isImeVisible),
    ) {
        val density = LocalDensity.current
        val imeBottom = WindowInsets.ime.getBottom(density)
        val keyboardController = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current

        LaunchedEffect(imeBottom) {
            isImeVisible = imeBottom > 0
        }

        BackHandler(enabled = isImeVisible) {
            keyboardController?.hide()
            focusManager.clearFocus()
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = "Search settings",
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Try: torrent, proxy, tile, sdk, logcat…") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
            ) {
                if (results.isEmpty()) {
                    item {
                        Text(
                            text = "No matching settings found.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                } else {
                    items(results, key = { it.key }) { entry ->
                        ListItem(
                            headlineContent = { Text(entry.title) },
                            supportingContent = { Text("${entry.category} · ${entry.summary}") },
                            modifier = Modifier.clickable {
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                onSelect(entry)
                                onDismiss()
                            },
                        )
                        HorizontalDivider()
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
