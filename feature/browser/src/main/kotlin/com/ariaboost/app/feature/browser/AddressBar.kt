package com.ariaboost.app.feature.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.R as UiR
import com.ariaboost.app.component.browser.BrowserShortcut
import com.ariaboost.app.component.browser.UrlFormatter
import com.ariaboost.app.component.settings.AppSettings

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrowserAddressBar(
    state: BrowserUiState,
    settings: AppSettings,
    isTablet: Boolean,
    onUrlInputChange: (String) -> Unit,
    onSubmitUrl: (String) -> Unit,
    onFocusChange: (Boolean, String?) -> Unit,
    onCycleTab: (Int) -> Unit,
    onBackClick: () -> Unit,
    onBackLongPress: () -> Unit,
    onForwardClick: () -> Unit,
    onForwardLongPress: () -> Unit,
    onReloadClick: () -> Unit,
    onHomeClick: () -> Unit,
    onDownloadsClick: () -> Unit = {},
    onTabsClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeTab = state.activeTab
    val spacing = settings.browserExtraAddressBarIconSpacingDp.dp
    val focusRequester = remember { FocusRequester() }
    var swipeAccum by remember { mutableFloatStateOf(0f) }

    val swipeModifier = if (settings.browserAddressBarSwipeSwitchTabs && !state.isAddressBarFocused) {
        Modifier.pointerInput(Unit) {
            detectHorizontalDragGestures(
                onDragEnd = { swipeAccum = 0f },
                onDragCancel = { swipeAccum = 0f },
                onHorizontalDrag = { _, dragAmount ->
                    swipeAccum += dragAmount
                    if (swipeAccum > 90f) {
                        onCycleTab(-1)
                        swipeAccum = 0f
                    } else if (swipeAccum < -90f) {
                        onCycleTab(1)
                        swipeAccum = 0f
                    }
                },
            )
        }
    } else {
        Modifier
    }

    val barColor = if (state.isIncognito) {
        MaterialTheme.colorScheme.surfaceContainerHighest
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }

    Surface(
        modifier = modifier.fillMaxWidth().then(swipeModifier),
        color = barColor,
        tonalElevation = 2.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            if (!settings.browserBottomAddressBar && activeTab?.isLoading == true) {
                LinearProgressIndicator(
                    progress = { (activeTab.progress.coerceIn(0, 100)) / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing),
            ) {
                if (isTablet && !state.isAddressBarFocused) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .combinedClickable(onClick = onBackClick, onLongClick = onBackLongPress),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(UiR.drawable.ic_arrow_back),
                            contentDescription = "Back",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .combinedClickable(onClick = onForwardClick, onLongClick = onForwardLongPress),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(UiR.drawable.ic_arrow_up),
                            contentDescription = "Forward",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onReloadClick, modifier = Modifier.size(36.dp)) {
                        Icon(
                            painterResource(UiR.drawable.ic_retry),
                            contentDescription = "Reload",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else if (!state.isAddressBarFocused) {
                    // Tab count badge on the left (matches 1DM+ address bar placement)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onTabsClick),
                        contentAlignment = Alignment.Center,
                    ) {
                        val badgeText = if (settings.browserShowTabNumberAndTotal && state.tabs.isNotEmpty()) {
                            "${state.activeTabIndex + 1}/${state.tabs.size}"
                        } else {
                            state.tabs.size.coerceAtMost(99).toString()
                        }
                        Box(
                            modifier = Modifier
                                .border(
                                    width = 1.5.dp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    shape = RoundedCornerShape(6.dp),
                                )
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }

                // URL box
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable {
                            if (!state.isAddressBarFocused) {
                                onFocusChange(true, activeTab?.url.orEmpty())
                            }
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (state.isAddressBarFocused) {
                        val textFieldState = rememberTextFieldState(
                            initialText = state.urlInput,
                            initialSelection = if (settings.browserDontSelectUrlOnClick) {
                                TextRange(state.urlInput.length)
                            } else {
                                TextRange(0, state.urlInput.length)
                            },
                        )
                        val latestUrlInput by rememberUpdatedState(state.urlInput)
                        val latestOnUrlInputChange by rememberUpdatedState(onUrlInputChange)
                        LaunchedEffect(textFieldState) {
                            snapshotFlow { textFieldState.text.toString() }
                                .collect { text ->
                                    if (text != latestUrlInput) {
                                        latestOnUrlInputChange(text)
                                    }
                                }
                        }
                        LaunchedEffect(state.urlInput) {
                            if (textFieldState.text.toString() != state.urlInput) {
                                textFieldState.setTextAndPlaceCursorAtEnd(state.urlInput)
                            }
                        }
                        BasicTextField(
                            state = textFieldState,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            onKeyboardAction = { onSubmitUrl(textFieldState.text.toString()) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester),
                        )
                        LaunchedEffect(Unit) {
                            runCatching { focusRequester.requestFocus() }
                        }
                    } else {
                        val display = UrlFormatter.formatForDisplay(
                            url = activeTab?.url.orEmpty(),
                            title = activeTab?.title.orEmpty(),
                            mode = settings.browserUrlBoxDisplayMode,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.isIncognito) {
                                Text(
                                    text = "PRIV",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(end = 6.dp),
                                )
                            }
                            Text(
                                text = display.ifBlank { "Search or enter URL" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (display.isBlank()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (state.isAddressBarFocused) {
                    IconButton(onClick = { onUrlInputChange("") }, modifier = Modifier.size(36.dp)) {
                        Icon(painterResource(UiR.drawable.ic_close), contentDescription = "Clear", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onSubmitUrl(state.urlInput) }, modifier = Modifier.size(36.dp)) {
                        Icon(painterResource(UiR.drawable.ic_check), contentDescription = "Go", modifier = Modifier.size(20.dp))
                    }
                } else {
                    // Refresh, Downloads, and Overflow menu on the right (matches 1DM+ address bar)
                    IconButton(onClick = onReloadClick, modifier = Modifier.size(40.dp)) {
                        Icon(
                            painterResource(UiR.drawable.ic_retry),
                            contentDescription = "Reload page",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Box(contentAlignment = Alignment.Center) {
                        IconButton(onClick = onDownloadsClick, modifier = Modifier.size(40.dp)) {
                            Icon(
                                painterResource(UiR.drawable.ic_download),
                                contentDescription = "Return to downloads",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        if (state.capturedDownloadCount > 0) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(top = 4.dp, end = 4.dp),
                            ) {
                                Text(
                                    text = state.capturedDownloadCount.coerceAtMost(99).toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                            }
                        }
                    }
                    IconButton(onClick = onMenuClick, modifier = Modifier.size(40.dp)) {
                        Icon(
                            painterResource(UiR.drawable.ic_more_vert),
                            contentDescription = "Browser menu",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            if (settings.browserBottomAddressBar && activeTab?.isLoading == true) {
                LinearProgressIndicator(
                    progress = { (activeTab.progress.coerceIn(0, 100)) / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.dp),
                )
            }
        }
    }
}
