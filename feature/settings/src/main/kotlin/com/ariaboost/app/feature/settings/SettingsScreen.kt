package com.ariaboost.app.feature.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import com.ariaboost.app.component.sdk.SdkAppRecord
import com.ariaboost.app.component.sdk.SdkPermission
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.ThemeMode
import com.ariaboost.app.component.system.DiagnosticsLogger
import com.ariaboost.app.component.system.LogcatCaptureHelper
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.component.engine.EngineState

private enum class SettingsSubPage {
    MAIN,
    DOMAIN_PART_LIMITS,
    WEBSITE_LIMITS,
    SAVED_CREDENTIALS,
    NOTIFICATIONS,
    NOTIFICATION_OPT_OUTS,
    OVERLAY,
    AUTOMATION,
    TORRENT,
    SDK_ACCESS,
    ONE_TIME_MESSAGES,
    HELP_CHANGELOG,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    engineState: EngineState,
    folderLabel: String,
    freeSpaceLabel: String,
    onBack: () -> Unit,
    onPickDefaultFolder: () -> Unit,
    onResetDefaultFolder: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenScheduler: (() -> Unit)? = null,
    viewModel: SettingsViewModel? = null,
    sdkApps: List<SdkAppRecord> = emptyList(),
    onSdkToggleAppEnabled: (String, Boolean) -> Unit = { _, _ -> },
    onSdkTogglePermission: (String, SdkPermission, Boolean) -> Unit = { _, _, _ -> },
    onSdkRemoveApp: (String) -> Unit = {},
    onSdkReauthorizeApp: (String) -> Unit = {},
    onOpenTileSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editingIntSetting by remember { mutableStateOf<IntSettingDialog?>(null) }
    var subPage by remember { mutableStateOf(SettingsSubPage.MAIN) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }

    if (viewModel != null) {
        val domainLimits by viewModel.domainPartLimits.collectAsState()
        val websiteLimits by viewModel.websiteDownloadLimits.collectAsState()
        val savedCreds by viewModel.savedHttpCredentials.collectAsState()

        when (subPage) {
            SettingsSubPage.DOMAIN_PART_LIMITS -> {
                DomainPartLimitsScreen(
                    items = domainLimits,
                    onBack = { subPage = SettingsSubPage.MAIN },
                    onUpsert = viewModel::upsertDomainPartLimit,
                    onDelete = viewModel::deleteDomainPartLimit,
                    onDeleteAll = viewModel::clearDomainPartLimits,
                    onImportAll = viewModel::importDomainPartLimits,
                    modifier = modifier,
                )
                return
            }
            SettingsSubPage.WEBSITE_LIMITS -> {
                WebsiteLimitsScreen(
                    items = websiteLimits,
                    onBack = { subPage = SettingsSubPage.MAIN },
                    onUpsert = viewModel::upsertWebsiteLimit,
                    onDelete = viewModel::deleteWebsiteLimit,
                    onDeleteAll = viewModel::clearWebsiteLimits,
                    onImportAll = viewModel::importWebsiteLimits,
                    modifier = modifier,
                )
                return
            }
            SettingsSubPage.SAVED_CREDENTIALS -> {
                SavedCredentialsScreen(
                    items = savedCreds,
                    onBack = { subPage = SettingsSubPage.MAIN },
                    onUpsert = viewModel::upsertSavedCredential,
                    onDelete = viewModel::deleteSavedCredential,
                    onDeleteAll = viewModel::clearSavedCredentials,
                    modifier = modifier,
                )
                return
            }
            SettingsSubPage.NOTIFICATIONS -> {
                NotificationSettingsScreen(
                    settings = settings,
                    onBack = { subPage = SettingsSubPage.MAIN },
                    onUpdateSettings = onUpdateSettings,
                    onOpenOptOuts = { subPage = SettingsSubPage.NOTIFICATION_OPT_OUTS },
                    modifier = modifier,
                )
                return
            }
            SettingsSubPage.NOTIFICATION_OPT_OUTS -> {
                NotificationOptOutsScreen(
                    settings = settings,
                    onBack = { subPage = SettingsSubPage.NOTIFICATIONS },
                    onUpdateSettings = onUpdateSettings,
                    modifier = modifier,
                )
                return
            }
            SettingsSubPage.OVERLAY -> {
                OverlaySettingsScreen(
                    settings = settings,
                    onBack = { subPage = SettingsSubPage.MAIN },
                    onUpdateSettings = onUpdateSettings,
                    modifier = modifier,
                )
                return
            }
            SettingsSubPage.AUTOMATION -> {
                AutomationSettingsScreen(
                    settings = settings,
                    onBack = { subPage = SettingsSubPage.MAIN },
                    onUpdateSettings = onUpdateSettings,
                    modifier = modifier,
                )
                return
            }
            SettingsSubPage.TORRENT -> {
                TorrentSettingsScreen(
                    settings = settings,
                    onBack = { subPage = SettingsSubPage.MAIN },
                    onUpdateSettings = onUpdateSettings,
                    modifier = modifier,
                )
                return
            }
            SettingsSubPage.SDK_ACCESS -> {
                SdkAccessManagerScreen(
                    masterEnabled = settings.phase12.sdkAllowOtherApps,
                    apps = sdkApps,
                    onBack = { subPage = SettingsSubPage.MAIN },
                    onToggleMaster = { enabled ->
                        onUpdateSettings { it.copy(phase12 = it.phase12.copy(sdkAllowOtherApps = enabled)) }
                    },
                    onToggleAppEnabled = onSdkToggleAppEnabled,
                    onTogglePermission = onSdkTogglePermission,
                    onRemoveApp = onSdkRemoveApp,
                    onReauthorizeSignature = onSdkReauthorizeApp,
                    modifier = modifier,
                )
                return
            }
            SettingsSubPage.ONE_TIME_MESSAGES -> {
                OneTimeMessagesScreen(
                    dismissedIds = settings.phase12.dismissedOneTimeMessages(),
                    onBack = { subPage = SettingsSubPage.MAIN },
                    onResetOne = { id ->
                        onUpdateSettings { s ->
                            val next = s.phase12.dismissedOneTimeMessages() - id
                            s.copy(phase12 = s.phase12.copy(dismissedOneTimeMessagesCsv = next.joinToString(",")))
                        }
                    },
                    onResetAll = {
                        onUpdateSettings { s ->
                            s.copy(phase12 = s.phase12.copy(dismissedOneTimeMessagesCsv = ""))
                        }
                    },
                    modifier = modifier,
                )
                return
            }
            SettingsSubPage.HELP_CHANGELOG -> {
                HelpChangelogScreen(
                    onBack = { subPage = SettingsSubPage.MAIN },
                    onClearCache = {
                        runCatching { context.cacheDir.deleteRecursively() }
                        android.widget.Toast.makeText(context, "Cache cleared", android.widget.Toast.LENGTH_SHORT).show()
                    },
                    modifier = modifier,
                )
                return
            }
            SettingsSubPage.MAIN -> Unit
        }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(DesignR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { showSearchSheet = true }) {
                        Text("Search")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(bottom = AriaBoostSpacing.Xxl),
        ) {
            SectionHeader("Network")
            ListItem(
                onClick = { onUpdateSettings { it.copy(wifiOnly = !it.wifiOnly) } },
                supportingContent = { Text("Pause downloads when disconnected from Wi-Fi") },
                trailingContent = {
                    Switch(
                        checked = settings.wifiOnly,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(wifiOnly = checked) } },
                    )
                },
            ) { Text("Wi-Fi only") }
            ListItem(
                onClick = { onUpdateSettings { it.copy(pauseOnMetered = !it.pauseOnMetered) } },
                supportingContent = { Text("Stop active transfers on metered mobile data") },
                trailingContent = {
                    Switch(
                        checked = settings.pauseOnMetered,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(pauseOnMetered = checked) } },
                    )
                },
            ) { Text("Pause on metered network") }
            ListItem(
                onClick = {
                    editingIntSetting = IntSettingDialog(
                        title = "Simultaneous downloads",
                        label = "Count (1 to 16)",
                        initial = settings.maxConcurrentDownloads,
                    ) { v -> onUpdateSettings { it.copy(maxConcurrentDownloads = v.coerceIn(1, 16)) } }
                },
                supportingContent = { Text("${settings.maxConcurrentDownloads} at once") },
            ) { Text("Simultaneous downloads") }
            ListItem(
                onClick = {
                    editingIntSetting = IntSettingDialog(
                        title = "Default connections per task",
                        label = "Count (1 to 16)",
                        initial = settings.defaultConnections,
                    ) { v -> onUpdateSettings { it.copy(defaultConnections = v.coerceIn(1, 16)) } }
                },
                supportingContent = { Text("${settings.defaultConnections} connections") },
            ) { Text("Connections per task") }
            ListItem(
                onClick = {
                    editingIntSetting = IntSettingDialog(
                        title = "Global download speed limit",
                        label = "KB/s (0 for unlimited)",
                        initial = settings.globalDownloadLimitKbps,
                    ) { v -> onUpdateSettings { it.copy(globalDownloadLimitKbps = v.coerceAtLeast(0)) } }
                },
                supportingContent = {
                    Text(if (settings.globalDownloadLimitKbps == 0) "Unlimited" else "${settings.globalDownloadLimitKbps} KB/s")
                },
            ) { Text("Download speed limit") }
            ListItem(
                onClick = {
                    editingIntSetting = IntSettingDialog(
                        title = "Global upload speed limit",
                        label = "KB/s (0 for unlimited)",
                        initial = settings.globalUploadLimitKbps,
                    ) { v -> onUpdateSettings { it.copy(globalUploadLimitKbps = v.coerceAtLeast(0)) } }
                },
                supportingContent = {
                    Text(if (settings.globalUploadLimitKbps == 0) "Unlimited" else "${settings.globalUploadLimitKbps} KB/s")
                },
            ) { Text("Upload speed limit") }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            SectionHeader("Storage")
            ListItem(
                onClick = onPickDefaultFolder,
                supportingContent = { Text("$folderLabel ($freeSpaceLabel free)") },
                trailingContent = if (!settings.defaultSafTreeUri.isNullOrBlank()) {
                    { TextButton(onClick = onResetDefaultFolder) { Text("Reset") } }
                } else null,
            ) { Text("Default download folder") }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            SectionHeader("BitTorrent")
            ListItem(
                onClick = { subPage = SettingsSubPage.TORRENT },
                supportingContent = {
                    Text(
                        if (settings.torrentDisabled) "Disabled" else "Discovery, trackers, encryption, IP filter, and performance",
                    )
                },
            ) { Text("Advanced BitTorrent settings") }
            ListItem(
                onClick = {
                    editingIntSetting = IntSettingDialog(
                        title = "Seed time limit",
                        label = "Minutes (0 to stop immediately)",
                        initial = settings.seedTimeMinutes,
                    ) { v -> onUpdateSettings { it.copy(seedTimeMinutes = v.coerceAtLeast(0)) } }
                },
                supportingContent = { Text("${settings.seedTimeMinutes} minutes (ratio ${"%.1f".format(settings.seedRatio)})") },
            ) { Text("Seeding time limit") }
            ListItem(
                onClick = {
                    val next = if (settings.seedRatio >= 2.0) 0.0 else settings.seedRatio + 0.5
                    onUpdateSettings { it.copy(seedRatio = next) }
                },
                supportingContent = {
                    Text(if (settings.seedRatio <= 0.0) "Stop seeding immediately" else "Stop at ratio ${"%.1f".format(settings.seedRatio)}")
                },
            ) { Text("Seeding ratio limit") }
            ListItem(
                onClick = { onUpdateSettings { it.copy(allowLocalPeerDiscovery = !it.allowLocalPeerDiscovery) } },
                supportingContent = { Text("Disabled by default for local network privacy") },
                trailingContent = {
                    Switch(
                        checked = settings.allowLocalPeerDiscovery,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(allowLocalPeerDiscovery = checked) } },
                    )
                },
            ) { Text("Local peer discovery") }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            SectionHeader("Appearance")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
            ) {
                Text("Theme", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(AriaBoostSpacing.Sm))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                ) {
                    val modes = ThemeMode.entries
                    modes.forEachIndexed { index, mode ->
                        ToggleButton(
                            checked = settings.themeMode == mode,
                            onCheckedChange = { onUpdateSettings { it.copy(themeMode = mode) } },
                            modifier = Modifier
                                .weight(1f)
                                .semantics { role = Role.RadioButton },
                            shapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                modes.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            },
                        ) { Text(mode.label) }
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ListItem(
                    onClick = { onUpdateSettings { it.copy(dynamicColor = !it.dynamicColor) } },
                    supportingContent = { Text("Use colors from your wallpaper") },
                    trailingContent = {
                        Switch(
                            checked = settings.dynamicColor,
                            onCheckedChange = { checked -> onUpdateSettings { it.copy(dynamicColor = checked) } },
                        )
                    },
                ) { Text("Dynamic color") }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            SectionHeader("Notifications & Automation")
            ListItem(
                onClick = { subPage = SettingsSubPage.NOTIFICATIONS },
                supportingContent = { Text("Combined mode, lock screen, sound, vibration, and toasts") },
            ) { Text("Notifications") }
            ListItem(
                onClick = { subPage = SettingsSubPage.OVERLAY },
                supportingContent = { Text("Floating on-top progress box over other apps") },
            ) { Text("Overlay progress window") }
            if (onOpenScheduler != null) {
                ListItem(
                    onClick = onOpenScheduler,
                    supportingContent = { Text("Schedule start/stop windows and recurrence") },
                ) { Text("Download scheduler") }
            }
            ListItem(
                onClick = { subPage = SettingsSubPage.AUTOMATION },
                supportingContent = { Text("Auto-move files, prune old links, and completion behavior") },
            ) { Text("Automation") }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            SectionHeader("Rules & Security")
            ListItem(
                onClick = { showFolderPicker = true },
                supportingContent = { Text("Browse folders, create directories, or open system picker") },
            ) { Text("Built-in folder picker") }
            if (viewModel != null) {
                ListItem(
                    onClick = { subPage = SettingsSubPage.DOMAIN_PART_LIMITS },
                    supportingContent = { Text("Cap parallel connections per host") },
                ) { Text("Domain part limits") }
                ListItem(
                    onClick = { subPage = SettingsSubPage.WEBSITE_LIMITS },
                    supportingContent = { Text("Cap simultaneous downloads per domain") },
                ) { Text("Website download limits") }
                ListItem(
                    onClick = { subPage = SettingsSubPage.SAVED_CREDENTIALS },
                    supportingContent = { Text("Manage encrypted HTTP basic auth logins") },
                ) { Text("Saved HTTP credentials") }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            SectionHeader("About")
            ListItem(
                supportingContent = {
                    val engineText = when (engineState) {
                        is EngineState.Running -> "aria2 ${engineState.version} (127.0.0.1:${engineState.port})"
                        is EngineState.Starting -> "Starting aria2 engine"
                        is EngineState.Error -> engineState.message
                        EngineState.Stopped -> "Prebuilt aria2 1.37.0 (idle)"
                    }
                    Text(engineText)
                },
            ) { Text("Download engine") }
            ListItem(
                onClick = onOpenLicenses,
                supportingContent = { Text("aria2 GPLv2 with OpenSSL linking exception") },
            ) { Text("Open source licenses") }

            SectionHeader("System, SDK & Diagnostics")
            if (onOpenTileSettings != null) {
                ListItem(
                    onClick = onOpenTileSettings,
                    supportingContent = { Text("Assign actions to AriaBoost Quick Settings Tile 1–4") },
                ) { Text("Quick Settings tiles") }
            }
            ListItem(
                onClick = { subPage = SettingsSubPage.SDK_ACCESS },
                supportingContent = {
                    Text(
                        if (settings.phase12.sdkAllowOtherApps) {
                            "Enabled · ${sdkApps.count { it.enabled }} app(s) allowed"
                        } else {
                            "Disabled · third-party apps blocked"
                        },
                    )
                },
            ) { Text("External Downloader SDK") }
            ListItem(
                onClick = {
                    val next = !settings.phase12.diagnosticsEnabled
                    DiagnosticsLogger.enabled = next
                    onUpdateSettings { it.copy(phase12 = it.phase12.copy(diagnosticsEnabled = next)) }
                },
                supportingContent = { Text("Off by default. Excludes URLs, paths, and filenames.") },
                trailingContent = {
                    Switch(
                        checked = settings.phase12.diagnosticsEnabled,
                        onCheckedChange = { checked ->
                            DiagnosticsLogger.enabled = checked
                            onUpdateSettings { it.copy(phase12 = it.phase12.copy(diagnosticsEnabled = checked)) }
                        },
                    )
                },
            ) { Text("Download diagnostics") }
            ListItem(
                onClick = {
                    val text = DiagnosticsLogger.formatForShare()
                    val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(android.content.Intent.EXTRA_SUBJECT, "AriaBoost Diagnostics")
                        putExtra(android.content.Intent.EXTRA_TEXT, text)
                    }
                    runCatching { context.startActivity(android.content.Intent.createChooser(share, "Share diagnostics")) }
                },
                supportingContent = { Text("Share redacted diagnostic ring-buffer events") },
            ) { Text("Share diagnostics log") }
            ListItem(
                onClick = {
                    scope.launch {
                        val logFile = LogcatCaptureHelper.captureToFile(context)
                        val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_SUBJECT, "AriaBoost Logcat")
                            putExtra(android.content.Intent.EXTRA_TEXT, logFile.readText().take(32_000))
                        }
                        runCatching { context.startActivity(android.content.Intent.createChooser(share, "Share logcat")) }
                    }
                },
                supportingContent = { Text("Capture app-scoped logcat snapshot and share") },
            ) { Text("Capture app logcat") }
            ListItem(
                onClick = { subPage = SettingsSubPage.ONE_TIME_MESSAGES },
                supportingContent = { Text("View and re-enable dismissed tips") },
            ) { Text("One-time messages") }
            ListItem(
                onClick = { showFeedbackDialog = true },
                supportingContent = { Text("Report a bug or suggest a feature") },
            ) { Text("Submit feedback / report issue") }
            ListItem(
                onClick = { subPage = SettingsSubPage.HELP_CHANGELOG },
                supportingContent = { Text("Battery guide, cache cleanup, FAQs, and changelog") },
            ) { Text("Help, FAQs & changelog") }
        }
    }

    if (showSearchSheet) {
        SettingsSearchSheet(
            onSelect = { entry ->
                when (entry.key) {
                    "domain_part_limits" -> subPage = SettingsSubPage.DOMAIN_PART_LIMITS
                    "website_limits" -> subPage = SettingsSubPage.WEBSITE_LIMITS
                    "saved_credentials" -> subPage = SettingsSubPage.SAVED_CREDENTIALS
                    "notifications" -> subPage = SettingsSubPage.NOTIFICATIONS
                    "overlay" -> subPage = SettingsSubPage.OVERLAY
                    "scheduler" -> onOpenScheduler?.invoke()
                    "automation" -> subPage = SettingsSubPage.AUTOMATION
                    "torrent_settings", "torrent_disable", "torrent_trackers",
                    "torrent_encryption", "torrent_ip_filter", "torrent_peer_info",
                    -> subPage = SettingsSubPage.TORRENT
                    "qs_tiles" -> onOpenTileSettings?.invoke()
                    "sdk_access" -> subPage = SettingsSubPage.SDK_ACCESS
                    "one_time_messages" -> subPage = SettingsSubPage.ONE_TIME_MESSAGES
                    "feedback" -> showFeedbackDialog = true
                    "battery_optimization", "changelog" -> subPage = SettingsSubPage.HELP_CHANGELOG
                }
            },
            onDismiss = { showSearchSheet = false },
        )
    }

    if (showFeedbackDialog) {
        FeedbackDialog(
            onDismiss = { showFeedbackDialog = false },
            onAttachDiagnostics = { DiagnosticsLogger.formatForShare() },
        )
    }

    editingIntSetting?.let { dlg ->
        var valueText by remember(dlg) { mutableStateOf(dlg.initial.toString()) }
        AlertDialog(
            onDismissRequest = { editingIntSetting = null },
            title = { Text(dlg.title) },
            text = {
                OutlinedTextField(
                    value = valueText,
                    onValueChange = { valueText = it.filter(Char::isDigit) },
                    label = { Text(dlg.label) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = valueText.toIntOrNull() ?: dlg.initial
                        dlg.onSave(parsed)
                        editingIntSetting = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingIntSetting = null }) { Text("Cancel") }
            },
        )
    }

    if (showFolderPicker) {
        val startDir = remember {
            android.os.Environment.getExternalStoragePublicDirectory(
                android.os.Environment.DIRECTORY_DOWNLOADS,
            )
        }
        FolderPickerSheet(
            initialDir = startDir,
            onSelectDir = { dir ->
                onUpdateSettings { it.copy(defaultSafTreeUri = android.net.Uri.fromFile(dir).toString()) }
            },
            onOpenSystemPicker = onPickDefaultFolder,
            onDismiss = { showFolderPicker = false },
        )
    }
}

private data class IntSettingDialog(
    val title: String,
    val label: String,
    val initial: Int,
    val onSave: (Int) -> Unit,
)

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(
            start = AriaBoostSpacing.Lg,
            end = AriaBoostSpacing.Lg,
            top = AriaBoostSpacing.Lg,
            bottom = AriaBoostSpacing.Xs,
        ),
    )
}

@Composable
fun LicensesDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val licenseText = remember {
        runCatching {
            val gpl = context.assets.open("licenses/aria2_GPLv2.txt").bufferedReader().use { it.readText() }
            val openssl = context.assets.open("licenses/aria2_OpenSSL.txt").bufferedReader().use { it.readText() }
            val authors = context.assets.open("licenses/aria2_AUTHORS.txt").bufferedReader().use { it.readText() }
            "aria2 1.37.0 (prebuilt arm64-v8a binary)\n\n" +
                "Note: Upstream 1.37.0 prebuilt ELF uses 4 KB LOAD alignment (0x1000). " +
                "Recompile with 16 KB alignment (-Wl,-z,max-page-size=16384) before publishing to Play.\n\n" +
                "--- AUTHORS ---\n$authors\n\n--- OPENSSL EXCEPTION ---\n$openssl\n\n--- GPLv2 ---\n$gpl"
        }.getOrDefault("aria2 is licensed under GPLv2 with an OpenSSL linking exception.")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Open source licenses") },
        text = {
            Column(
                modifier = Modifier
                    .height(360.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = licenseText,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        },
    )
}
