package com.ariaboost.app.feature.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.R as UiR
import com.ariaboost.app.component.browser.BrowserShortcut
import com.ariaboost.app.component.settings.AppSettings

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ShortcutMenuStrip(
    settings: AppSettings,
    tabCount: Int,
    capturedDownloadsCount: Int,
    onShortcutClick: (BrowserShortcut) -> Unit,
    onShortcutLongPress: (BrowserShortcut) -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = BrowserShortcut.parseCsv(settings.browserShortcutStripCsv)
    val spacing = settings.browserExtraAddressBarIconSpacingDp.dp

    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
    ) {
        if (settings.browserShortcutStripVertical) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp, horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp + spacing),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items.forEach { shortcut ->
                    ShortcutStripButton(
                        shortcut = shortcut,
                        showLabel = settings.browserShortcutStripShowLabels,
                        badge = badgeFor(shortcut, tabCount, capturedDownloadsCount),
                        onClick = { onShortcutClick(shortcut) },
                        onLongClick = { onShortcutLongPress(shortcut) },
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp + spacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { shortcut ->
                    ShortcutStripButton(
                        shortcut = shortcut,
                        showLabel = settings.browserShortcutStripShowLabels,
                        badge = badgeFor(shortcut, tabCount, capturedDownloadsCount),
                        onClick = { onShortcutClick(shortcut) },
                        onLongClick = { onShortcutLongPress(shortcut) },
                    )
                }
            }
        }
    }
}

private fun badgeFor(shortcut: BrowserShortcut, tabCount: Int, dlCount: Int): Int? = when (shortcut) {
    BrowserShortcut.TABS -> tabCount.takeIf { it > 0 }
    BrowserShortcut.DOWNLOADS -> dlCount.takeIf { it > 0 }
    else -> null
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShortcutStripButton(
    shortcut: BrowserShortcut,
    showLabel: Boolean,
    badge: Int?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box {
            Icon(
                painter = painterResource(iconForShortcut(shortcut)),
                contentDescription = shortcut.label,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                        .padding(horizontal = 3.dp),
                ) {
                    Text(
                        text = badge.coerceAtMost(99).toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
            }
        }
        if (showLabel) {
            Text(
                text = shortcut.shortLabel,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun iconForShortcut(shortcut: BrowserShortcut): Int = when (shortcut) {
    BrowserShortcut.BACK -> UiR.drawable.ic_arrow_back
    BrowserShortcut.FORWARD -> UiR.drawable.ic_arrow_up
    BrowserShortcut.RELOAD -> UiR.drawable.ic_retry
    BrowserShortcut.HOME -> UiR.drawable.ic_category
    BrowserShortcut.DOWNLOADS -> UiR.drawable.ic_download
    BrowserShortcut.TABS -> UiR.drawable.ic_menu
    BrowserShortcut.MENU -> UiR.drawable.ic_more_vert
    BrowserShortcut.NEW_TAB -> UiR.drawable.ic_add
    BrowserShortcut.INCOGNITO -> UiR.drawable.ic_settings
    BrowserShortcut.BOOKMARKS -> UiR.drawable.ic_history
    BrowserShortcut.FIND -> UiR.drawable.ic_search
    BrowserShortcut.DESKTOP -> UiR.drawable.ic_storage
    BrowserShortcut.DARK_MODE -> UiR.drawable.ic_info
    BrowserShortcut.SHARE -> UiR.drawable.ic_export
    BrowserShortcut.COPY_URL -> UiR.drawable.ic_link
    BrowserShortcut.QR_SCAN -> UiR.drawable.ic_image
    BrowserShortcut.HAND_MODE -> UiR.drawable.ic_arrow_down
    BrowserShortcut.FULLSCREEN -> UiR.drawable.ic_select_all
    BrowserShortcut.DNS -> UiR.drawable.ic_settings
    BrowserShortcut.USERSCRIPTS -> UiR.drawable.ic_file
    BrowserShortcut.TRANSLATE -> UiR.drawable.ic_subtitles
    BrowserShortcut.MUTE -> UiR.drawable.ic_audio
    BrowserShortcut.SAVE_PDF -> UiR.drawable.ic_file
    BrowserShortcut.PRINT -> UiR.drawable.ic_export
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortcutMenuStripSettingsScreen(
    settings: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onBack: () -> Unit,
) {
    val activeList = BrowserShortcut.parseCsv(settings.browserShortcutStripCsv)
    val inactive = BrowserShortcut.entries.filter { it !in activeList }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Shortcut menu strip") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(UiR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Vertical strip mode", modifier = Modifier.weight(1f))
                    Switch(
                        checked = settings.browserShortcutStripVertical,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(browserShortcutStripVertical = v) } },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Show labels", modifier = Modifier.weight(1f))
                    Switch(
                        checked = settings.browserShortcutStripShowLabels,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(browserShortcutStripShowLabels = v) } },
                    )
                }
                HorizontalDivider()
                Text(
                    "Active shortcuts (use arrows to reorder)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            itemsIndexed(activeList, key = { _, it -> "active_${it.name}" }) { index, shortcut ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = true,
                        onCheckedChange = {
                            if (activeList.size > 1) {
                                val next = activeList.toMutableList().apply { removeAt(index) }
                                onUpdateSettings { it.copy(browserShortcutStripCsv = BrowserShortcut.toCsv(next)) }
                            }
                        },
                    )
                    Text(shortcut.label, modifier = Modifier.weight(1f))
                    IconButton(
                        enabled = index > 0,
                        onClick = {
                            val next = activeList.toMutableList()
                            val item = next.removeAt(index)
                            next.add(index - 1, item)
                            onUpdateSettings { it.copy(browserShortcutStripCsv = BrowserShortcut.toCsv(next)) }
                        },
                    ) {
                        Icon(painterResource(UiR.drawable.ic_arrow_up), contentDescription = "Move up")
                    }
                    IconButton(
                        enabled = index < activeList.lastIndex,
                        onClick = {
                            val next = activeList.toMutableList()
                            val item = next.removeAt(index)
                            next.add(index + 1, item)
                            onUpdateSettings { it.copy(browserShortcutStripCsv = BrowserShortcut.toCsv(next)) }
                        },
                    ) {
                        Icon(painterResource(UiR.drawable.ic_arrow_down), contentDescription = "Move down")
                    }
                }
            }

            item {
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                Text(
                    "Available shortcuts",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            itemsIndexed(inactive, key = { _, it -> "inactive_${it.name}" }) { _, shortcut ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = false,
                        onCheckedChange = {
                            val next = activeList + shortcut
                            onUpdateSettings { it.copy(browserShortcutStripCsv = BrowserShortcut.toCsv(next)) }
                        },
                    )
                    Text(shortcut.label, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
