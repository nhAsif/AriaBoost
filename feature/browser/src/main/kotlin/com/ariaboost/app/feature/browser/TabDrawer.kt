package com.ariaboost.app.feature.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.R as UiR
import com.ariaboost.app.component.browser.TabUiModel
import com.ariaboost.app.component.settings.AppSettings

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TabDrawerContent(
    state: BrowserUiState,
    settings: AppSettings,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCloneTab: (String) -> Unit,
    onToggleMute: (String) -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onMoveTab: (fromIndex: Int, toIndex: Int) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleSelection: (String) -> Unit,
    onRangeSelectTo: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onCloseSelected: () -> Unit,
    onReloadSelected: () -> Unit,
    onReloadAll: () -> Unit,
    onLoadAllLazy: () -> Unit,
    onCopyAllLinks: () -> Unit,
    onCloseAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reverseForBottom = settings.browserBottomAddressBar && settings.browserReverseTabDrawerBottomBar
    val inSelection = state.selectedTabIds.isNotEmpty()
    val displayedTabs = if (reverseForBottom) state.filteredTabs.reversed() else state.filteredTabs

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(300.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val label = if (state.isIncognito) {
                    "Incognito tabs (${state.tabs.size})"
                } else if (settings.browserShowTabNumberAndTotal && state.tabs.isNotEmpty()) {
                    "Tabs ${state.activeTabIndex + 1}/${state.tabs.size}"
                } else {
                    "Tabs (${state.tabs.size})"
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onNewTab) {
                    Icon(painterResource(UiR.drawable.ic_add), contentDescription = "New tab")
                }
            }

            if (inSelection) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${state.selectedTabIds.size} selected",
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                    IconButton(onClick = onSelectAll) {
                        Icon(painterResource(UiR.drawable.ic_select_all), contentDescription = "Select all")
                    }
                    IconButton(onClick = onReloadSelected) {
                        Icon(painterResource(UiR.drawable.ic_retry), contentDescription = "Reload selected")
                    }
                    IconButton(onClick = onCloseSelected) {
                        Icon(painterResource(UiR.drawable.ic_delete), contentDescription = "Close selected")
                    }
                    IconButton(onClick = onClearSelection) {
                        Icon(painterResource(UiR.drawable.ic_close), contentDescription = "Clear selection")
                    }
                }
            }

            // Search
            OutlinedTextField(
                value = state.tabSearchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                placeholder = { Text("Search tabs...") },
                leadingIcon = { Icon(painterResource(UiR.drawable.ic_search), contentDescription = null) },
                trailingIcon = if (state.tabSearchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(painterResource(UiR.drawable.ic_close), contentDescription = "Clear")
                        }
                    }
                } else null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )

            // Tab list
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                reverseLayout = reverseForBottom,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(displayedTabs, key = { _, tab -> tab.id }) { _, tab ->
                    val realIndex = state.tabs.indexOfFirst { it.id == tab.id }
                    val isSelected = tab.id in state.selectedTabIds
                    val isActive = tab.id == state.activeTabId
                    var dragAccum by remember { mutableFloatStateOf(0f) }

                    val dragModifier = if (settings.browserTabReorderingEnabled && state.tabSearchQuery.isBlank() && !inSelection) {
                        Modifier.pointerInput(tab.id, realIndex, state.tabs.size) {
                            detectDragGesturesAfterLongPress(
                                onDragEnd = { dragAccum = 0f },
                                onDragCancel = { dragAccum = 0f },
                                onDrag = { _, dragAmount ->
                                    dragAccum += if (reverseForBottom) -dragAmount.y else dragAmount.y
                                    val threshold = 64f
                                    if (dragAccum > threshold && realIndex < state.tabs.lastIndex) {
                                        onMoveTab(realIndex, realIndex + 1)
                                        dragAccum = 0f
                                    } else if (dragAccum < -threshold && realIndex > 0) {
                                        onMoveTab(realIndex, realIndex - 1)
                                        dragAccum = 0f
                                    }
                                },
                            )
                        }
                    } else {
                        Modifier
                    }

                    TabDrawerRow(
                        tab = tab,
                        isActive = isActive,
                        isSelected = isSelected,
                        inSelectionMode = inSelection,
                        showLoadTime = settings.browserShowPageLoadedTime,
                        onClick = {
                            if (inSelection) onToggleSelection(tab.id) else onSelectTab(tab.id)
                        },
                        onLongClick = {
                            if (inSelection) onRangeSelectTo(tab.id) else onToggleSelection(tab.id)
                        },
                        onClose = { onCloseTab(tab.id) },
                        onClone = { onCloneTab(tab.id) },
                        onToggleMute = { onToggleMute(tab.id) },
                        modifier = dragModifier,
                    )
                }
            }

            HorizontalDivider()

            // Quick bulk actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onNewIncognitoTab) { Text("Incognito") }
                TextButton(onClick = onLoadAllLazy) { Text("Load lazy") }
                TextButton(onClick = onReloadAll) { Text("Reload all") }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCopyAllLinks) { Text("Copy links") }
                TextButton(onClick = onCloseAll) {
                    Text("Close all", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabDrawerRow(
    tab: TabUiModel,
    isActive: Boolean,
    isSelected: Boolean,
    inSelectionMode: Boolean,
    showLoadTime: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onClose: () -> Unit,
    onClone: () -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        isActive -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (inSelectionMode) {
            Checkbox(checked = isSelected, onCheckedChange = { onClick() })
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tab.title.ifBlank { tab.url.ifBlank { "New tab" } },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = buildString {
                        if (tab.isLazy) append("[Lazy] ")
                        if (tab.isMuted) append("[Muted] ")
                        append(tab.url.removePrefix("https://").removePrefix("http://"))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (showLoadTime && tab.loadTimeMs != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${tab.loadTimeMs}ms",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        IconButton(onClick = onToggleMute, modifier = Modifier.size(32.dp)) {
            Icon(
                painter = painterResource(if (tab.isMuted) UiR.drawable.ic_error else UiR.drawable.ic_audio),
                contentDescription = if (tab.isMuted) "Unmute tab" else "Mute tab",
                modifier = Modifier.size(16.dp),
            )
        }
        IconButton(onClick = onClone, modifier = Modifier.size(32.dp)) {
            Icon(
                painter = painterResource(UiR.drawable.ic_add),
                contentDescription = "Clone tab",
                modifier = Modifier.size(16.dp),
            )
        }
        IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
            Icon(
                painter = painterResource(UiR.drawable.ic_close),
                contentDescription = "Close tab",
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
