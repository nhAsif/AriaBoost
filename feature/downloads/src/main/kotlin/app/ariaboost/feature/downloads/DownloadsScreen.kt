package app.ariaboost.feature.downloads

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.ariaboost.component.downloads.DownloadCategory
import app.ariaboost.component.downloads.DownloadErrorAction
import app.ariaboost.component.downloads.DownloadKind
import app.ariaboost.component.downloads.DownloadStatus
import app.ariaboost.component.downloads.DownloadTask
import app.ariaboost.common.utils.DownloadUtils
import app.ariaboost.component.downloads.DownloadClassifiers
import app.ariaboost.component.downloads.FilterTab
import app.ariaboost.component.downloads.SortOrder
import app.ariaboost.component.downloads.recommendedErrorAction
import app.ariaboost.common.ui.AriaBoostSpacing
import app.ariaboost.common.ui.LocalReducedMotion
import app.ariaboost.common.ui.R as DesignR
import app.ariaboost.component.engine.Aria2GlobalStat
import app.ariaboost.component.engine.EngineState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DownloadsScreen(
    tasks: List<DownloadTask>,
    totalTaskCount: Int,
    hasLoaded: Boolean,
    uiState: DownloadsUiState,
    engineState: EngineState,
    globalStat: Aria2GlobalStat,
    onFilterChange: (FilterTab) -> Unit,
    onCategoryChange: (DownloadCategory) -> Unit,
    onSortChange: (SortOrder) -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onTaskClick: (DownloadTask) -> Unit,
    onTaskLongClick: (DownloadTask) -> Unit,
    onPause: (DownloadTask) -> Unit,
    onResume: (DownloadTask) -> Unit,
    onErrorAction: (DownloadTask, DownloadErrorAction) -> Unit,
    onSwipeRemove: (DownloadTask) -> Unit,
    onOpenAddUrl: () -> Unit,
    onOpenAddMagnet: () -> Unit,
    onPickTorrentFile: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryEngine: () -> Unit,
    onPauseSelected: () -> Unit,
    onResumeSelected: () -> Unit,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    onClearSelection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var fabExpanded by rememberSaveable { mutableStateOf(false) }
    val selectionMode = uiState.selectedIds.isNotEmpty()
    val reducedMotion = LocalReducedMotion.current

    val subtitleText = when {
        globalStat.downloadSpeedBytesPerSec > 0L || globalStat.uploadSpeedBytesPerSec > 0L ->
            "Down ${DownloadUtils.formatSpeed(globalStat.downloadSpeedBytesPerSec)}  Up ${DownloadUtils.formatSpeed(globalStat.uploadSpeedBytesPerSec)}"
        engineState is EngineState.Error -> "Engine stopped"
        totalTaskCount == 0 -> "Ready"
        else -> "${globalStat.activeCount} active, $totalTaskCount total"
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            MediumFlexibleTopAppBar(
                title = {
                    Text(
                        if (selectionMode) "${uiState.selectedIds.size} selected" else "AriaBoost",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                subtitle = {
                    Text(
                        subtitleText,
                        style = MaterialTheme.typography.labelLarge.merge(
                            TextStyle(fontFeatureSettings = "tnum"),
                        ),
                        maxLines = 1,
                    )
                },
                actions = {
                    IconButton(onClick = { onSearchActiveChange(!uiState.searchActive) }) {
                        Icon(
                            painterResource(if (uiState.searchActive) DesignR.drawable.ic_close else DesignR.drawable.ic_search),
                            contentDescription = if (uiState.searchActive) "Close search" else "Search downloads",
                        )
                    }
                    Box {
                        IconButton(onClick = { sortMenuExpanded = true }) {
                            Icon(painterResource(DesignR.drawable.ic_sort), contentDescription = "Sort downloads")
                        }
                        DropdownMenu(expanded = sortMenuExpanded, onDismissRequest = { sortMenuExpanded = false }) {
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.label) },
                                    trailingIcon = if (uiState.sortOrder == order) {
                                        { Icon(painterResource(DesignR.drawable.ic_check), contentDescription = null) }
                                    } else {
                                        null
                                    },
                                    onClick = {
                                        onSortChange(order)
                                        sortMenuExpanded = false
                                    },
                                )
                            }
                        }
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(painterResource(DesignR.drawable.ic_settings), contentDescription = "Settings")
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            if (!selectionMode) {
                FloatingActionButtonMenu(
                    expanded = fabExpanded,
                    button = {
                        ToggleFloatingActionButton(
                            checked = fabExpanded,
                            onCheckedChange = { fabExpanded = it },
                        ) {
                            val iconRes by remember {
                                derivedStateOf {
                                    if (checkedProgress > 0.5f) DesignR.drawable.ic_close else DesignR.drawable.ic_add
                                }
                            }
                            with(ToggleFloatingActionButtonDefaults) {
                                Icon(
                                    painterResource(iconRes),
                                    contentDescription = if (fabExpanded) "Close add menu" else "Add download",
                                    modifier = Modifier.animateIcon({ checkedProgress }),
                                )
                            }
                        }
                    },
                ) {
                    FloatingActionButtonMenuItem(
                        onClick = {
                            fabExpanded = false
                            onOpenAddUrl()
                        },
                        icon = { Icon(painterResource(DesignR.drawable.ic_link), contentDescription = null) },
                        text = { Text("URL") },
                    )
                    FloatingActionButtonMenuItem(
                        onClick = {
                            fabExpanded = false
                            onPickTorrentFile()
                        },
                        icon = { Icon(painterResource(DesignR.drawable.ic_file), contentDescription = null) },
                        text = { Text("Torrent or metalink") },
                    )
                    FloatingActionButtonMenuItem(
                        onClick = {
                            fabExpanded = false
                            onOpenAddMagnet()
                        },
                        icon = { Icon(painterResource(DesignR.drawable.ic_magnet), contentDescription = null) },
                        text = { Text("Magnet link") },
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(visible = uiState.searchActive, enter = fadeIn(), exit = fadeOut()) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
                        placeholder = { Text("Search filename or URL") },
                        singleLine = true,
                        leadingIcon = { Icon(painterResource(DesignR.drawable.ic_search), contentDescription = null) },
                        trailingIcon = if (uiState.searchQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(painterResource(DesignR.drawable.ic_close), contentDescription = "Clear search")
                                }
                            }
                        } else {
                            null
                        },
                    )
                }

                if (engineState is EngineState.Error) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
                    ) {
                        Row(
                            modifier = Modifier.padding(AriaBoostSpacing.Md),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                painterResource(DesignR.drawable.ic_error),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Spacer(Modifier.width(AriaBoostSpacing.Md))
                            Text(
                                text = engineState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = onRetryEngine) {
                                Text("Retry")
                            }
                        }
                    }
                }

                // Connected filter button group (replaces deprecated segmented buttons).
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm)
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                ) {
                    val tabs = FilterTab.entries
                    tabs.forEachIndexed { index, tab ->
                        ToggleButton(
                            checked = uiState.filterTab == tab,
                            onCheckedChange = { onFilterChange(tab) },
                            modifier = Modifier
                                .weight(1f)
                                .semantics { role = Role.RadioButton },
                            shapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                tabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            },
                        ) {
                            Text(tab.label, maxLines = 1)
                        }
                    }
                }

                // Category filter chips.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
                    horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                ) {
                    DownloadCategory.entries.forEach { category ->
                        FilterChip(
                            selected = uiState.selectedCategory == category,
                            onClick = { onCategoryChange(category) },
                            label = { Text(category.label) },
                            shapes = FilterChipDefaults.shapes(),
                        )
                    }
                }

                Spacer(Modifier.height(AriaBoostSpacing.Xs))

                when {
                    !hasLoaded -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                LoadingIndicator()
                                Spacer(Modifier.height(AriaBoostSpacing.Md))
                                Text("Loading downloads", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                    totalTaskCount == 0 -> {
                        EmptyDownloadsState(
                            title = "No downloads yet",
                            body = "Add an HTTP, FTP, SFTP, magnet, torrent, or metalink source to begin.",
                            actionLabel = "Add a download",
                            onAction = onOpenAddUrl,
                        )
                    }
                    tasks.isEmpty() -> {
                        EmptyDownloadsState(
                            title = "No matching downloads",
                            body = "No items match the current filter or search.",
                            actionLabel = "Clear filters",
                            onAction = onClearFilters,
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = AriaBoostSpacing.Lg,
                                end = AriaBoostSpacing.Lg,
                                top = AriaBoostSpacing.Xs,
                                bottom = if (selectionMode) 112.dp else 96.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                        ) {
                            itemsIndexed(tasks, key = { _, item -> item.id }) { index, task ->
                                val dismissState = rememberSwipeToDismissBoxState()
                                SwipeToDismissBox(
                                    state = dismissState,
                                    enableDismissFromStartToEnd = false,
                                    backgroundContent = {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    color = MaterialTheme.colorScheme.errorContainer,
                                                    shape = MaterialTheme.shapes.large,
                                                )
                                                .padding(horizontal = AriaBoostSpacing.Xl),
                                            contentAlignment = Alignment.CenterEnd,
                                        ) {
                                            Icon(
                                                painterResource(DesignR.drawable.ic_delete),
                                                contentDescription = "Remove download",
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                            )
                                        }
                                    },
                                    onDismiss = { value ->
                                        if (value == SwipeToDismissBoxValue.EndToStart) {
                                            onSwipeRemove(task)
                                        }
                                    },
                                ) {
                                    DownloadListRow(
                                        task = task,
                                        selected = task.id in uiState.selectedIds,
                                        selectionMode = selectionMode,
                                        isActiveDetail = task.id == uiState.activeDetailId,
                                        index = index,
                                        count = tasks.size,
                                        reducedMotion = reducedMotion,
                                        onClick = { onTaskClick(task) },
                                        onLongClick = { onTaskLongClick(task) },
                                        onPause = { onPause(task) },
                                        onResume = { onResume(task) },
                                        onErrorAction = { action -> onErrorAction(task, action) },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (selectionMode) {
                HorizontalFloatingToolbar(
                    expanded = true,
                    colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = AriaBoostSpacing.Lg),
                ) {
                    IconButton(onClick = onClearSelection) {
                        Icon(painterResource(DesignR.drawable.ic_close), contentDescription = "Clear selection")
                    }
                    IconButton(onClick = onSelectAll) {
                        Icon(painterResource(DesignR.drawable.ic_select_all), contentDescription = "Select all")
                    }
                    IconButton(onClick = onPauseSelected) {
                        Icon(painterResource(DesignR.drawable.ic_pause), contentDescription = "Pause selected")
                    }
                    IconButton(onClick = onResumeSelected) {
                        Icon(painterResource(DesignR.drawable.ic_play), contentDescription = "Resume selected")
                    }
                    IconButton(onClick = onDeleteSelected) {
                        Icon(painterResource(DesignR.drawable.ic_delete), contentDescription = "Remove selected")
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyDownloadsState(
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(AriaBoostSpacing.Xl),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painterResource(DesignR.drawable.ic_download),
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(AriaBoostSpacing.Lg))
            Text(title, style = MaterialTheme.typography.titleLargeEmphasized)
            Spacer(Modifier.height(AriaBoostSpacing.Sm))
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(AriaBoostSpacing.Xl))
            Button(
                onClick = onAction,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(actionLabel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DownloadListRow(
    task: DownloadTask,
    selected: Boolean,
    selectionMode: Boolean,
    isActiveDetail: Boolean,
    index: Int,
    count: Int,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onErrorAction: (DownloadErrorAction) -> Unit,
) {
    val iconRes = when (task.kind) {
        DownloadKind.MAGNET -> DesignR.drawable.ic_magnet
        DownloadKind.TORRENT, DownloadKind.METALINK -> DesignR.drawable.ic_file
        DownloadKind.URI -> DesignR.drawable.ic_download
    }
    val numericStyle = MaterialTheme.typography.labelMedium.merge(
        TextStyle(fontFeatureSettings = "tnum"),
    )
    val errorAction = if (task.status == DownloadStatus.ERROR) recommendedErrorAction(task.errorCode) else null

    SegmentedListItem(
        selected = selected || isActiveDetail,
        onClick = onClick,
        onLongClick = onLongClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        leadingContent = {
            if (selectionMode) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onClick() },
                )
            } else {
                Icon(
                    painterResource(if (task.status == DownloadStatus.ERROR) DesignR.drawable.ic_error else iconRes),
                    contentDescription = null,
                    tint = if (task.status == DownloadStatus.ERROR) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        },
        trailingContent = {
            if (!selectionMode) {
                when (task.status) {
                    DownloadStatus.ACTIVE, DownloadStatus.QUEUED -> {
                        FilledTonalIconButton(onClick = onPause) {
                            Icon(painterResource(DesignR.drawable.ic_pause), contentDescription = "Pause ${task.fileName}")
                        }
                    }
                    DownloadStatus.PAUSED -> {
                        FilledTonalIconButton(onClick = onResume) {
                            Icon(painterResource(DesignR.drawable.ic_play), contentDescription = "Resume ${task.fileName}")
                        }
                    }
                    DownloadStatus.ERROR -> {
                        val label = when (errorAction) {
                            DownloadErrorAction.FreeSpace -> "Free space"
                            DownloadErrorAction.EditUrl -> "Change URL"
                            else -> "Retry"
                        }
                        FilledTonalButton(onClick = { onErrorAction(errorAction ?: DownloadErrorAction.Retry) }) {
                            Text(label)
                        }
                    }
                    DownloadStatus.COMPLETE -> {
                        Icon(
                            painterResource(DesignR.drawable.ic_check),
                            contentDescription = "Complete",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    DownloadStatus.COPYING -> Unit
                }
            }
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs)) {
                val meta = when (task.status) {
                    DownloadStatus.ACTIVE -> buildString {
                        append("Downloading  ")
                        append(DownloadUtils.formatSpeed(task.downloadSpeed))
                        if (task.totalBytes > 0L) {
                            append("  ")
                            append(DownloadUtils.formatEta(task.remainingBytes, task.downloadSpeed))
                        }
                    }
                    DownloadStatus.QUEUED -> "Queued"
                    DownloadStatus.COPYING -> "Copying to selected folder"
                    DownloadStatus.PAUSED -> "Paused  ${DownloadUtils.formatBytes(task.completedBytes)}" +
                        if (task.totalBytes > 0L) " / ${DownloadUtils.formatBytes(task.totalBytes)}" else ""
                    DownloadStatus.COMPLETE -> "${DownloadUtils.formatBytes(task.totalBytes.coerceAtLeast(task.completedBytes))}  Complete"
                    DownloadStatus.ERROR -> task.errorMessage ?: "Download failed"
                }
                Text(
                    text = meta,
                    style = numericStyle,
                    color = if (task.status == DownloadStatus.ERROR) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (task.status == DownloadStatus.ACTIVE) {
                    if (task.totalBytes > 0L) {
                        if (reducedMotion) {
                            LinearProgressIndicator(
                                progress = { task.progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            LinearWavyProgressIndicator(
                                progress = { task.progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        if (reducedMotion) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        } else {
                            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                } else if (task.status == DownloadStatus.PAUSED && task.totalBytes > 0L) {
                    LinearProgressIndicator(
                        progress = { task.progress },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    ) {
        Text(
            text = task.fileName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
