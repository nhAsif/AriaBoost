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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.BrowserDarkMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    state: BrowserUiState,
    settings: AppSettings,
    onDismiss: () -> Unit,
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
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Browser Menu", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { onDismiss(); onReturnToDownloads() }) {
                    Text("AriaBoost")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                TextButton(onClick = { onDismiss(); onNewTab() }) { Text("New tab") }
                TextButton(onClick = { onDismiss(); onNewIncognitoTab() }) { Text("Incognito") }
                TextButton(onClick = { onDismiss(); onShare() }) { Text("Share") }
                TextButton(onClick = { onDismiss(); onCopyUrl() }) { Text("Copy") }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            MenuToggleRow(
                label = "Desktop site (this tab)",
                checked = active?.isDesktopMode == true,
                onToggle = { onDismiss(); onToggleDesktopMode() },
            )
            MenuActionRow(
                label = "Dark mode: ${settings.browserDarkMode.label}",
                onClick = { onDismiss(); onCycleDarkMode() },
            )
            MenuToggleRow(
                label = "Block images",
                checked = settings.browserBlockImages,
                onToggle = onToggleBlockImages,
            )
            MenuToggleRow(
                label = "Enable JavaScript",
                checked = settings.browserJavaScriptEnabled,
                onToggle = onToggleJavaScript,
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

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            MenuActionRow("Find in page") { onDismiss(); onFindInPage() }
            MenuActionRow(if (isCurrentPageBookmarked) "Remove bookmark" else "Bookmark this page") {
                onDismiss(); onToggleBookmarkCurrent()
            }
            MenuActionRow("Bookmark all tabs") { onDismiss(); onBookmarkAllTabs() }
            MenuActionRow("Bookmarks") { onDismiss(); onOpenBookmarks() }
            MenuActionRow("History") { onDismiss(); onOpenHistory() }
            MenuActionRow("Saved pages (Archive)") { onDismiss(); onOpenArchive() }
            MenuActionRow("Save page offline") { onDismiss(); onSavePageOffline() }
            MenuActionRow("Reader mode") { onDismiss(); onOpenReaderMode() }
            MenuActionRow("Add to start page shortcuts") { onDismiss(); onAddCurrentToShortcuts() }
            MenuActionRow("URL stack (back/forward history)") { onDismiss(); onOpenUrlStack() }
            MenuActionRow("Open current page in preview sheet") { onDismiss(); onOpenPreviewCurrent() }
            MenuActionRow("Open in external app") { onDismiss(); onOpenInExternalApp() }
            MenuActionRow("Print page") { onDismiss(); onPrintPage() }
            MenuActionRow("Save as PDF") { onDismiss(); onSavePdf() }
            MenuActionRow("View page source") { onDismiss(); onViewSource() }
            MenuActionRow("View all page sources") { onDismiss(); onViewAllSources() }
            MenuActionRow("Scan QR code") { onDismiss(); onOpenQrScanner() }
            MenuActionRow("Text size (${settings.browserTextSizePercent}%)") { onDismiss(); onOpenTextSize() }
            MenuActionRow("Rendering mode (${settings.browserRenderingMode.label})") { onDismiss(); onOpenRenderingMode() }
            MenuActionRow("Text encoding (${settings.browserTextEncoding})") { onDismiss(); onOpenEncoding() }
            if (state.webWorkers.isNotEmpty()) {
                MenuActionRow("Web Workers warning (${state.webWorkers.sumOf { it.workerCount }})") {
                    onDismiss(); onOpenWebWorkers()
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            MenuToggleRow(
                label = "Pause site add-ons (this domain)",
                checked = isSiteAddonsPaused,
                onToggle = { onDismiss(); onTogglePauseSiteAddons() },
            )
            MenuActionRow("Adblock sources & lists") { onDismiss(); onOpenAdblockSources() }
            MenuActionRow("Hosts sources") { onDismiss(); onOpenHostsSources() }
            MenuActionRow("Manual filters") { onDismiss(); onOpenManualFilters() }
            MenuActionRow("Website & hosts whitelist") { onDismiss(); onOpenWhitelist() }
            MenuActionRow("Hide element filters") { onDismiss(); onOpenHideElementFilters() }
            MenuActionRow("Element picker") { onDismiss(); onLaunchElementPicker() }
            MenuActionRow("Page resources inspector") { onDismiss(); onOpenPageResources() }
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

            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            MenuActionRow("Domain-to-app mapping") { onDismiss(); onOpenUrlToAppMapping() }
            MenuActionRow("Customize shortcut menu strip") { onDismiss(); onOpenShortcutStripSettings() }
            MenuActionRow("Browser settings") { onDismiss(); onOpenBrowserSettings() }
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
