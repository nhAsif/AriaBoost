package com.ariaboost.app.feature.browser

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostCornerRadius
import com.ariaboost.app.common.ui.AriaBoostMonoStyle
import com.ariaboost.app.common.ui.AriaBoostSpacing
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
    var searchExpanded by remember { mutableStateOf(state.tabSearchQuery.isNotEmpty()) }

    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(310.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
        shadowElevation = 8.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // M3 Expressive Tabs Header matching ariaboost_browser_tabs.html
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        painterResource(UiR.drawable.ic_view_list),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    val label = if (state.isIncognito) {
                        "Incognito (${state.tabs.size})"
                    } else if (settings.browserShowTabNumberAndTotal && state.tabs.isNotEmpty()) {
                        "Tabs ${state.activeTabIndex + 1}/${state.tabs.size}"
                    } else {
                        "Tabs"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    onClick = { searchExpanded = !searchExpanded },
                    shape = AriaBoostCornerRadius.Full,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painterResource(if (searchExpanded) UiR.drawable.ic_close else UiR.drawable.ic_search),
                            contentDescription = "Search open tabs",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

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
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f).padding(start = 6.dp),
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

            AnimatedVisibility(visible = searchExpanded) {
                OutlinedTextField(
                    value = state.tabSearchQuery,
                    onValueChange = onSearchChange,
                    singleLine = true,
                    shape = AriaBoostCornerRadius.Md,
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedBorderColor = Color.Transparent,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                    ),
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
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            // Tab List
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                reverseLayout = reverseForBottom,
                contentPadding = PaddingValues(AriaBoostSpacing.Md),
                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                itemsIndexed(displayedTabs, key = { _, tab -> tab.id }) { index, tab ->
                    val realIndex = state.tabs.indexOfFirst { it.id == tab.id }
                    val displayNumber = if (realIndex >= 0) realIndex + 1 else index + 1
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
                        number = displayNumber,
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

            // Bottom Browser Controls Bar matching ariaboost_browser_tabs.html
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(bottomEnd = 28.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onCloseAll) {
                            Icon(
                                painterResource(UiR.drawable.ic_delete_sweep),
                                contentDescription = "Close all tabs",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onReloadAll) {
                            Icon(
                                painterResource(UiR.drawable.ic_retry),
                                contentDescription = "Reload all tabs",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = onCopyAllLinks) {
                            Icon(
                                painterResource(UiR.drawable.ic_link),
                                contentDescription = "Copy all tab links",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(onClick = onNewIncognitoTab) {
                            Icon(
                                painterResource(UiR.drawable.ic_browser),
                                contentDescription = "New incognito tab",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Surface(
                            onClick = onNewTab,
                            shape = AriaBoostCornerRadius.Full,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    painterResource(UiR.drawable.ic_add),
                                    contentDescription = "New tab",
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TabDrawerRow(
    tab: TabUiModel,
    number: Int,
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
        isActive -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(AriaBoostCornerRadius.Xl)
            .background(bgColor)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (inSelectionMode) {
            Checkbox(checked = isSelected, onCheckedChange = { onClick() })
        } else {
            Text(
                text = "$number.",
                style = AriaBoostMonoStyle.Sm,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = AriaBoostCornerRadius.Default,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(UiR.drawable.ic_browser),
                    contentDescription = null,
                    tint = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tab.title.ifBlank { tab.url.ifBlank { "Homepage" } },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = buildString {
                        if (tab.isLazy) append("[Lazy] ")
                        if (tab.isMuted) append("[Muted] ")
                        append(tab.url.removePrefix("https://").removePrefix("http://").ifBlank { "about:blank" })
                    },
                    style = AriaBoostMonoStyle.Sm,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (showLoadTime && tab.loadTimeMs != null) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${tab.loadTimeMs}ms",
                        style = AriaBoostMonoStyle.Sm,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
            Icon(
                painter = painterResource(UiR.drawable.ic_close),
                contentDescription = "Close tab",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
