package com.ariaboost.app.feature.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.R as UiR
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.BrowserDarkMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    state: BrowserUiState,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onBack: () -> Unit = {},
    onForward: () -> Unit = {},
    onReload: () -> Unit = {},
    onExitBrowser: () -> Unit = {},
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onFindInPage: () -> Unit,
    onShare: () -> Unit,
    onCopyUrl: () -> Unit,
    onPrintPage: () -> Unit,
    onSavePdf: () -> Unit,
    onViewSource: () -> Unit,
    onViewAllSources: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onCycleDarkMode: () -> Unit,
    onToggleBlockImages: () -> Unit,
    onToggleJavaScript: () -> Unit,
    onToggleHandMode: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onOpenTextSize: () -> Unit,
    onOpenRenderingMode: () -> Unit,
    onOpenEncoding: () -> Unit,
    onOpenWebWorkers: () -> Unit,
    onOpenUrlStack: () -> Unit,
    onOpenPreviewCurrent: () -> Unit,
    onOpenUrlToAppMapping: () -> Unit,
    onOpenShortcutStripSettings: () -> Unit,
    onOpenBrowserSettings: () -> Unit,
    onOpenInExternalApp: () -> Unit,
    onReturnToDownloads: () -> Unit,
    isCurrentPageBookmarked: Boolean = false,
    onToggleBookmarkCurrent: () -> Unit = {},
    onBookmarkAllTabs: () -> Unit = {},
    onOpenBookmarks: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenArchive: () -> Unit = {},
    onSavePageOffline: () -> Unit = {},
    onOpenReaderMode: () -> Unit = {},
    onAddCurrentToShortcuts: () -> Unit = {},
    isSiteAddonsPaused: Boolean = false,
    onTogglePauseSiteAddons: () -> Unit = {},
    onOpenAdblockSources: () -> Unit = {},
    onOpenHostsSources: () -> Unit = {},
    onOpenManualFilters: () -> Unit = {},
    onOpenWhitelist: () -> Unit = {},
    onOpenHideElementFilters: () -> Unit = {},
    onLaunchElementPicker: () -> Unit = {},
    onOpenPageResources: () -> Unit = {},
    onFixCloudflareIssue: () -> Unit = {},
    onOpenUserscripts: () -> Unit = {},
    userScriptMenuCommands: List<com.ariaboost.app.component.userscript.UserScriptMenuCommand> = emptyList(),
    onRunUserScriptCommand: (String) -> Unit = {},
) {
    val maxHeight = (LocalConfiguration.current.screenHeightDp * (settings.browserMenuHeightPercent.coerceIn(30, 95) / 100f)).dp
    val active = state.activeTab

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            // 6-icon quick action bar matching 1DM+ browser_menu_header.xml
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { onDismiss(); onBack() }) {
                    Icon(painterResource(UiR.drawable.ic_arrow_back), contentDescription = "Back")
                }
                IconButton(onClick = { onDismiss(); onForward() }) {
                    Icon(painterResource(UiR.drawable.ic_arrow_up), contentDescription = "Forward")
                }
                IconButton(onClick = { onDismiss(); onToggleBookmarkCurrent() }) {
                    Icon(
                        painterResource(if (isCurrentPageBookmarked) UiR.drawable.ic_check else UiR.drawable.ic_add),
                        contentDescription = if (isCurrentPageBookmarked) "Remove bookmark" else "Add bookmark",
                        tint = if (isCurrentPageBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(onClick = { onDismiss(); onReload() }) {
                    Icon(painterResource(UiR.drawable.ic_retry), contentDescription = "Reload")
                }
                IconButton(onClick = { onDismiss(); onOpenBrowserSettings() }) {
                    Icon(painterResource(UiR.drawable.ic_settings), contentDescription = "Browser settings")
                }
                IconButton(onClick = { onDismiss(); onOpenShortcutStripSettings() }) {
                    Icon(painterResource(UiR.drawable.ic_category), contentDescription = "Customize shortcut strip")
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))

            // 1. Navigation & session (matches 1DM+ menu top order)
            MenuActionRow("New tab") { onDismiss(); onNewTab() }
            MenuActionRow("Switch to Incognito") { onDismiss(); onNewIncognitoTab() }
            MenuActionRow("Return to AriaBoost") { onDismiss(); onReturnToDownloads() }
            MenuActionRow("Exit browser") { onDismiss(); onExitBrowser() }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))

            // 2. Site controls, adblock & userscripts
            MenuToggleRow(
                label = "Pause site add-ons (this domain)",
                checked = isSiteAddonsPaused,
                onToggle = { onDismiss(); onTogglePauseSiteAddons() },
            )
            MenuActionRow("Page resources inspector") { onDismiss(); onOpenPageResources() }
            MenuActionRow("Adblock sources & lists") { onDismiss(); onOpenAdblockSources() }
            MenuActionRow("Hosts sources") { onDismiss(); onOpenHostsSources() }
            MenuActionRow("Manual filters") { onDismiss(); onOpenManualFilters() }
            MenuActionRow("Website & hosts whitelist") { onDismiss(); onOpenWhitelist() }
            MenuActionRow("Hide element filters") { onDismiss(); onOpenHideElementFilters() }
            MenuActionRow("Element picker") { onDismiss(); onLaunchElementPicker() }
            MenuActionRow("Fix Cloudflare issue") { onDismiss(); onFixCloudflareIssue() }
            MenuActionRow("Userscripts") { onDismiss(); onOpenUserscripts() }
            if (userScriptMenuCommands.isNotEmpty()) {
                userScriptMenuCommands.groupBy { it.scriptName }.forEach { (scriptName, cmds) ->
                    Text(
                        scriptName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp, start = 4.dp),
                    )
                    cmds.forEach { cmd ->
                        MenuActionRow("  ${cmd.title}") { onDismiss(); onRunUserScriptCommand(cmd.id) }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))

            // 3. Page tools (matches 1DM+ mid-menu order)
            MenuActionRow("Open in external app") { onDismiss(); onOpenInExternalApp() }
            MenuActionRow("Scan QR code") { onDismiss(); onOpenQrScanner() }
            MenuActionRow("History") { onDismiss(); onOpenHistory() }
            MenuActionRow("View page source") { onDismiss(); onViewSource() }
            MenuActionRow("View all page sources") { onDismiss(); onViewAllSources() }
            MenuActionRow("Save as PDF") { onDismiss(); onSavePdf() }
            MenuActionRow("Print page") { onDismiss(); onPrintPage() }
            MenuActionRow("Save page offline") { onDismiss(); onSavePageOffline() }
            MenuActionRow("Saved pages (Archive)") { onDismiss(); onOpenArchive() }
            MenuActionRow("Find in page") { onDismiss(); onFindInPage() }
            MenuActionRow("Copy link") { onDismiss(); onCopyUrl() }
            MenuActionRow("Share link") { onDismiss(); onShare() }
            MenuActionRow("Open current page in preview sheet") { onDismiss(); onOpenPreviewCurrent() }
            MenuActionRow("URL stack (back/forward history)") { onDismiss(); onOpenUrlStack() }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))

            // 4. Bookmarks, shortcuts & reader
            MenuActionRow("Bookmarks") { onDismiss(); onOpenBookmarks() }
            MenuActionRow(if (isCurrentPageBookmarked) "Remove bookmark" else "Add bookmark") {
                onDismiss(); onToggleBookmarkCurrent()
            }
            MenuActionRow("Add to shortcuts") { onDismiss(); onAddCurrentToShortcuts() }
            MenuActionRow("Bookmark all tabs") { onDismiss(); onBookmarkAllTabs() }
            MenuActionRow("Reader mode") { onDismiss(); onOpenReaderMode() }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))

            // 5. Display & browser toggles
            MenuActionRow(
                label = "Dark mode: ${settings.browserDarkMode.label}",
                onClick = { onDismiss(); onCycleDarkMode() },
            )
            MenuToggleRow(
                label = "Request desktop site",
                checked = active?.isDesktopMode == true,
                onToggle = { onDismiss(); onToggleDesktopMode() },
            )
            MenuToggleRow(
                label = "Enable JavaScript",
                checked = settings.browserJavaScriptEnabled,
                onToggle = onToggleJavaScript,
            )
            MenuToggleRow(
                label = "Block images",
                checked = settings.browserBlockImages,
                onToggle = onToggleBlockImages,
            )
            MenuToggleRow(
                label = "Hand mode (${settings.browserHandModeHeightPercent}%)",
                checked = state.isHandModeActive,
                onToggle = { onDismiss(); onToggleHandMode() },
            )
            MenuToggleRow(
                label = "Fullscreen mode",
                checked = settings.browserFullscreen,
                onToggle = { onDismiss(); onToggleFullscreen() },
            )
            MenuActionRow("Text size (${settings.browserTextSizePercent}%)") { onDismiss(); onOpenTextSize() }
            MenuActionRow("Rendering mode (${settings.browserRenderingMode.label})") { onDismiss(); onOpenRenderingMode() }
            MenuActionRow("Text encoding (${settings.browserTextEncoding})") { onDismiss(); onOpenEncoding() }
            if (state.webWorkers.isNotEmpty()) {
                MenuActionRow("Web Workers warning (${state.webWorkers.sumOf { it.workerCount }})") {
                    onDismiss(); onOpenWebWorkers()
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, modifier = Modifier.padding(vertical = 4.dp))

            // 6. Settings & configuration
            MenuActionRow("Domain-to-app mapping") { onDismiss(); onOpenUrlToAppMapping() }
            MenuActionRow("Customize shortcut menu strip") { onDismiss(); onOpenShortcutStripSettings() }
            MenuActionRow("Settings") { onDismiss(); onOpenBrowserSettings() }
        }
    }
}

@Composable
private fun MenuActionRow(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun MenuToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 6.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}
