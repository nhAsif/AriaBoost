package com.ariaboost.app.feature.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.R as UiR
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.BackButtonEmptyStackAction
import com.ariaboost.app.component.settings.BackButtonLongPressAction
import com.ariaboost.app.component.settings.BrowserDarkMode
import com.ariaboost.app.component.settings.UrlBoxDisplayMode

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserSettingsScreen(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onToggleNormalLauncher: (Boolean) -> Unit = {},
    onToggleIncognitoLauncher: (Boolean) -> Unit = {},
    onToggleBrowserUrlHandler: (Boolean) -> Unit = {},
    onOpenShortcutStrip: () -> Unit = {},
    onOpenUrlToAppMapping: () -> Unit = {},
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Browser settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(UiR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            SectionHeader("Address Bar & Navigation")
            ToggleSetting("Bottom address bar", settings.browserBottomAddressBar) { v ->
                onUpdateSettings { it.copy(browserBottomAddressBar = v) }
            }
            ToggleSetting("Reverse tab drawer for bottom bar", settings.browserReverseTabDrawerBottomBar) { v ->
                onUpdateSettings { it.copy(browserReverseTabDrawerBottomBar = v) }
            }
            ToggleSetting("Don't select URL on click", settings.browserDontSelectUrlOnClick) { v ->
                onUpdateSettings { it.copy(browserDontSelectUrlOnClick = v) }
            }
            ToggleSetting("Swipe address bar to switch tabs", settings.browserAddressBarSwipeSwitchTabs) { v ->
                onUpdateSettings { it.copy(browserAddressBarSwipeSwitchTabs = v) }
            }
            CycleSetting(
                title = "URL box display mode",
                value = settings.browserUrlBoxDisplayMode.label,
            ) {
                val entries = UrlBoxDisplayMode.entries
                val next = entries[(entries.indexOf(settings.browserUrlBoxDisplayMode) + 1) % entries.size]
                onUpdateSettings { it.copy(browserUrlBoxDisplayMode = next) }
            }
            CycleSetting(
                title = "Back button action (empty stack)",
                value = settings.browserBackButtonAction.label,
            ) {
                val entries = BackButtonEmptyStackAction.entries
                val next = entries[(entries.indexOf(settings.browserBackButtonAction) + 1) % entries.size]
                onUpdateSettings { it.copy(browserBackButtonAction = next) }
            }
            CycleSetting(
                title = "Back button long-press",
                value = settings.browserBackButtonLongPressAction.label,
            ) {
                val entries = BackButtonLongPressAction.entries
                val next = entries[(entries.indexOf(settings.browserBackButtonLongPressAction) + 1) % entries.size]
                onUpdateSettings { it.copy(browserBackButtonLongPressAction = next) }
            }
            NavSetting("Customize shortcut menu strip", onOpenShortcutStrip)

            SectionHeader("Display & Accessibility")
            CycleSetting(
                title = "Dark mode in browser",
                value = settings.browserDarkMode.label,
            ) {
                val entries = BrowserDarkMode.entries
                val next = entries[(entries.indexOf(settings.browserDarkMode) + 1) % entries.size]
                onUpdateSettings { it.copy(browserDarkMode = next) }
            }
            ToggleSetting("Fullscreen mode", settings.browserFullscreen) { v ->
                onUpdateSettings { it.copy(browserFullscreen = v) }
            }
            ToggleSetting("Fullscreen edge swipe reveal", settings.browserFullscreenEdgeSwipe) { v ->
                onUpdateSettings { it.copy(browserFullscreenEdgeSwipe = v) }
            }
            ToggleSetting("Show current tab index & total", settings.browserShowTabNumberAndTotal) { v ->
                onUpdateSettings { it.copy(browserShowTabNumberAndTotal = v) }
            }
            ToggleSetting("Show page loaded time", settings.browserShowPageLoadedTime) { v ->
                onUpdateSettings { it.copy(browserShowPageLoadedTime = v) }
            }
            ToggleSetting("Swap tab & bookmark drawers", settings.browserSwapDrawers) { v ->
                onUpdateSettings { it.copy(browserSwapDrawers = v) }
            }
            ToggleSetting("Floating download button", settings.browserShowDownloadFab) { v ->
                onUpdateSettings { it.copy(browserShowDownloadFab = v) }
            }
            ToggleSetting("Floating switch-to-home button", settings.browserShowSwitchHomeFab) { v ->
                onUpdateSettings { it.copy(browserShowSwitchHomeFab = v) }
            }
            ToggleSetting("Switch-to-home button on left", settings.browserSwitchHomeFabLeft) { v ->
                onUpdateSettings { it.copy(browserSwitchHomeFabLeft = v) }
            }
            ToggleSetting("Disable drawer swipe gesture", settings.browserDisableSwipeOpenDrawer) { v ->
                onUpdateSettings { it.copy(browserDisableSwipeOpenDrawer = v) }
            }

            SectionHeader("Tabs & Behavior")
            ToggleSetting("Restore tabs lazily on start", settings.browserRestoreTabsOnStart) { v ->
                onUpdateSettings { it.copy(browserRestoreTabsOnStart = v) }
            }
            ToggleSetting("Enable tab drag reordering", settings.browserTabReorderingEnabled) { v ->
                onUpdateSettings { it.copy(browserTabReorderingEnabled = v) }
            }
            ToggleSetting("Show undo snackbar on tab close", settings.browserShowTabClosedUndo) { v ->
                onUpdateSettings { it.copy(browserShowTabClosedUndo = v) }
            }
            ToggleSetting("Ask before opening new tabs", settings.browserAskNewTabsOpen) { v ->
                onUpdateSettings { it.copy(browserAskNewTabsOpen = v) }
            }
            ToggleSetting("Open new tabs in background", settings.browserOpenNewTabsBackground) { v ->
                onUpdateSettings { it.copy(browserOpenNewTabsBackground = v) }
            }
            ToggleSetting("Close tab after download capture", settings.browserCloseTabAfterDownloadCapture) { v ->
                onUpdateSettings { it.copy(browserCloseTabAfterDownloadCapture = v) }
            }
            ToggleSetting("Skip download editor (website downloads)", settings.browserSkipEditorWebsiteDownload) { v ->
                onUpdateSettings { it.copy(browserSkipEditorWebsiteDownload = v) }
            }
            ToggleSetting("Force text selection / copy / paste", settings.browserForceSelectionCopyPaste) { v ->
                onUpdateSettings { it.copy(browserForceSelectionCopyPaste = v) }
            }
            ToggleSetting("Allow cookies", settings.browserAllowCookies) { v ->
                onUpdateSettings { it.copy(browserAllowCookies = v) }
            }
            ToggleSetting("Enable Web Worker warning", settings.browserWebWorkerWarningEnabled) { v ->
                onUpdateSettings { it.copy(browserWebWorkerWarningEnabled = v) }
            }
            ToggleSetting("Enable WebView debugging", settings.browserWebViewDebuggingEnabled) { v ->
                onUpdateSettings { it.copy(browserWebViewDebuggingEnabled = v) }
            }
            NavSetting("Domain-to-app mapping", onOpenUrlToAppMapping)

            SectionHeader("Launcher Shortcuts & URL Handler")
            ToggleSetting("Normal Browser app drawer icon", settings.browserLauncherNormalEnabled) { v ->
                onUpdateSettings { it.copy(browserLauncherNormalEnabled = v) }
                onToggleNormalLauncher(v)
            }
            ToggleSetting("Incognito Browser app drawer icon", settings.browserLauncherIncognitoEnabled) { v ->
                onUpdateSettings { it.copy(browserLauncherIncognitoEnabled = v) }
                onToggleIncognitoLauncher(v)
            }
            ToggleSetting("Handle http/https links in Browser", settings.browserUrlHandlerEnabled) { v ->
                onUpdateSettings { it.copy(browserUrlHandlerEnabled = v) }
                onToggleBrowserUrlHandler(v)
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun ToggleSetting(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
    HorizontalDivider()
}

@Composable
private fun CycleSetting(title: String, value: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider()
}

@Composable
private fun NavSetting(title: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(painterResource(UiR.drawable.ic_arrow_up), contentDescription = null)
    }
    HorizontalDivider()
}
