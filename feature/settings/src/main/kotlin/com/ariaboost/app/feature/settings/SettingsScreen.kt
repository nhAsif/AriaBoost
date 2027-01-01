package com.ariaboost.app.feature.settings

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostCornerRadius
import com.ariaboost.app.common.ui.AriaBoostMonoFamily
import com.ariaboost.app.common.ui.AriaBoostMonoStyle
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.component.engine.EngineState
import com.ariaboost.app.component.sdk.SdkAppRecord
import com.ariaboost.app.component.sdk.SdkPermission
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.ThemeMode
import com.ariaboost.app.component.system.DiagnosticsLogger
import com.ariaboost.app.component.system.LogcatCaptureHelper
import kotlinx.coroutines.launch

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
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // M3 Expressive Top Bar matching ariaboost_settings.html
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .statusBarsPadding()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SettingsCircleButton(
                        iconRes = DesignR.drawable.ic_arrow_back,
                        contentDescription = "Back to Downloads",
                        onClick = onBack,
                    )
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                SettingsCircleButton(
                    iconRes = DesignR.drawable.ic_search,
                    contentDescription = "Search settings",
                    onClick = { showSearchSheet = true },
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AriaBoostSpacing.Lg)
                    .padding(top = AriaBoostSpacing.Sm, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Download Engine Quick Controls Card
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = AriaBoostCornerRadius.Xl,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AriaBoostSpacing.Lg),
                        verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Lg),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Download engine",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                val engineStatus = when (engineState) {
                                    is EngineState.Running -> "aria2 ${engineState.version} · $folderLabel ($freeSpaceLabel free)"
                                    is EngineState.Starting -> "Starting aria2 · $folderLabel"
                                    is EngineState.Error -> engineState.message
                                    EngineState.Stopped -> "$folderLabel ($freeSpaceLabel free)"
                                }
                                Text(
                                    text = engineStatus,
                                    style = AriaBoostMonoStyle.Sm,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                painter = painterResource(DesignR.drawable.ic_speed),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md)) {
                            SettingsMetricRow(
                                label = "Concurrent downloads",
                                value = "${settings.maxConcurrentDownloads}",
                                fraction = (settings.maxConcurrentDownloads / 16f).coerceIn(0.08f, 1f),
                                onClick = {
                                    editingIntSetting = IntSettingDialog(
                                        title = "Simultaneous downloads",
                                        label = "Count (1 to 16)",
                                        initial = settings.maxConcurrentDownloads,
                                    ) { v -> onUpdateSettings { it.copy(maxConcurrentDownloads = v.coerceIn(1, 16)) } }
                                },
                            )
                            SettingsMetricRow(
                                label = "Parallel parts per file",
                                value = "${settings.defaultConnections}",
                                fraction = (settings.defaultConnections / 16f).coerceIn(0.08f, 1f),
                                onClick = {
                                    editingIntSetting = IntSettingDialog(
                                        title = "Default connections per task",
                                        label = "Count (1 to 16)",
                                        initial = settings.defaultConnections,
                                    ) { v -> onUpdateSettings { it.copy(defaultConnections = v.coerceIn(1, 16)) } }
                                },
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onUpdateSettings { it.copy(wifiOnly = !it.wifiOnly) } },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Smart download & Wi-Fi only",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Switch(
                                checked = settings.wifiOnly,
                                onCheckedChange = { checked -> onUpdateSettings { it.copy(wifiOnly = checked) } },
                            )
                        }
                    }
                }

                // Transfers & Automation Group
                SettingsGroupSection(title = "Transfers & automation") {
                    SettingsNavCard(
                        iconRes = DesignR.drawable.ic_tune,
                        title = "General settings",
                        subtitle = "DL limit: ${if (settings.globalDownloadLimitKbps == 0) "Unlimited" else "${settings.globalDownloadLimitKbps} KB/s"} · Metered pause ${if (settings.pauseOnMetered) "on" else "off"}",
                        onClick = {
                            editingIntSetting = IntSettingDialog(
                                title = "Global download speed limit",
                                label = "KB/s (0 for unlimited)",
                                initial = settings.globalDownloadLimitKbps,
                            ) { v -> onUpdateSettings { it.copy(globalDownloadLimitKbps = v.coerceAtLeast(0)) } }
                        },
                    )
                    SettingsNavCard(
                        iconRes = DesignR.drawable.ic_folder,
                        title = "Default download folder",
                        subtitle = "$folderLabel ($freeSpaceLabel free)",
                        onClick = { showFolderPicker = true },
                    )
                    SettingsNavCard(
                        iconRes = DesignR.drawable.ic_battery_saver,
                        title = "Automation & battery",
                        subtitle = "Auto-move, scheduler & completion rules",
                        onClick = { subPage = SettingsSubPage.AUTOMATION },
                    )
                    if (onOpenScheduler != null) {
                        SettingsNavCard(
                            iconRes = DesignR.drawable.ic_schedule,
                            title = "Download scheduler",
                            subtitle = "Schedule start/stop windows and recurrence",
                            onClick = onOpenScheduler,
                        )
                    }
                    SettingsNavCard(
                        iconRes = DesignR.drawable.ic_vpn_key,
                        title = "Credentials & limits",
                        subtitle = "Domain part caps, website limits & HTTP auth",
                        onClick = { subPage = SettingsSubPage.SAVED_CREDENTIALS },
                    )
                }

                // Torrents & Privacy Browser Group
                SettingsGroupSection(title = "Torrents & privacy browser") {
                    SettingsNavCard(
                        iconRes = DesignR.drawable.ic_hub,
                        title = "Torrent & seeding",
                        subtitle = if (settings.torrentDisabled) "Disabled" else "Sequential, trackers, ratio ${"%.1f".format(settings.seedRatio)}",
                        onClick = { subPage = SettingsSubPage.TORRENT },
                    )
                    SettingsNavCard(
                        iconRes = DesignR.drawable.ic_shield,
                        title = "Notifications & overlay",
                        subtitle = "Combined mode, lock screen & floating box",
                        onClick = { subPage = SettingsSubPage.NOTIFICATIONS },
                    )
                    if (viewModel != null) {
                        SettingsNavCard(
                            iconRes = DesignR.drawable.ic_dns,
                            title = "Domain part limits",
                            subtitle = "Cap parallel connections per host",
                            onClick = { subPage = SettingsSubPage.DOMAIN_PART_LIMITS },
                        )
                        SettingsNavCard(
                            iconRes = DesignR.drawable.ic_storage,
                            title = "Website download limits",
                            subtitle = "Cap simultaneous downloads per domain",
                            onClick = { subPage = SettingsSubPage.WEBSITE_LIMITS },
                        )
                    }
                }

                // Appearance & Data Group
                SettingsGroupSection(title = "Appearance & data") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = AriaBoostCornerRadius.Lg,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(AriaBoostSpacing.Lg),
                            verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, AriaBoostCornerRadius.Md),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        painter = painterResource(DesignR.drawable.ic_palette),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Theme & dynamic color",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (settings.dynamicColor) "Material You wallpaper" else "AriaBoost Expressive",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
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
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onUpdateSettings { it.copy(dynamicColor = !it.dynamicColor) } },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Use wallpaper colors",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Switch(
                                        checked = settings.dynamicColor,
                                        onCheckedChange = { checked -> onUpdateSettings { it.copy(dynamicColor = checked) } },
                                    )
                                }
                            }
                        }
                    }
                    SettingsNavCard(
                        iconRes = DesignR.drawable.ic_info,
                        title = "Open source licenses",
                        subtitle = "aria2 GPLv2 with OpenSSL linking exception",
                        onClick = onOpenLicenses,
                    )
                }

                // System, SDK & Diagnostics Group
                SettingsGroupSection(title = "System & diagnostics") {
                    if (onOpenTileSettings != null) {
                        SettingsNavCard(
                            iconRes = DesignR.drawable.ic_bolt,
                            title = "Quick Settings tiles",
                            subtitle = "Assign actions to AriaBoost Tiles 1–4",
                            onClick = onOpenTileSettings,
                        )
                    }
                    SettingsNavCard(
                        iconRes = DesignR.drawable.ic_hub,
                        title = "External Downloader SDK",
                        subtitle = if (settings.phase12.sdkAllowOtherApps) {
                            "Enabled · ${sdkApps.count { it.enabled }} app(s) allowed"
                        } else {
                            "Disabled · third-party apps blocked"
                        },
                        onClick = { subPage = SettingsSubPage.SDK_ACCESS },
                    )
                    SettingsNavCard(
                        iconRes = DesignR.drawable.ic_info,
                        title = "Submit feedback / report issue",
                        subtitle = "Share redacted diagnostics or logcat",
                        onClick = { showFeedbackDialog = true },
                    )
                    SettingsNavCard(
                        iconRes = DesignR.drawable.ic_verified,
                        title = "Help, FAQs & changelog",
                        subtitle = "Battery guide, cache cleanup & updates",
                        onClick = { subPage = SettingsSubPage.HELP_CHANGELOG },
                    )
                }
            }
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
            onAttachDiagnostics = {
                scope.launch { LogcatCaptureHelper.captureToFile(context) }
                DiagnosticsLogger.formatForShare()
            },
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

@Composable
private fun SettingsCircleButton(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = AriaBoostCornerRadius.Full,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SettingsMetricRow(
    label: String,
    value: String,
    fraction: Float,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AriaBoostCornerRadius.Default)
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = value,
                style = AriaBoostMonoStyle.Md,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, AriaBoostCornerRadius.Full),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0f, 1f))
                    .height(8.dp)
                    .background(MaterialTheme.colorScheme.primary, AriaBoostCornerRadius.Full),
            )
        }
    }
}

@Composable
private fun SettingsGroupSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            content()
        }
    }
}

@Composable
private fun SettingsNavCard(
    iconRes: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = AriaBoostCornerRadius.Lg,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, AriaBoostCornerRadius.Md),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                painter = painterResource(DesignR.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private data class IntSettingDialog(
    val title: String,
    val label: String,
    val initial: Int,
    val onSave: (Int) -> Unit,
)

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
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = AriaBoostMonoFamily),
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Close") }
        },
    )
}
