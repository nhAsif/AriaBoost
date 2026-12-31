package com.ariaboost.app.feature.downloads

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalWideNavigationRail
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.DockedQueueProgressBar
import com.ariaboost.app.common.ui.LocalReducedMotion
import com.ariaboost.app.common.ui.MultipartProgressBar
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.DownloadCategory
import com.ariaboost.app.component.downloads.DownloadErrorAction
import com.ariaboost.app.component.downloads.DownloadKind
import com.ariaboost.app.component.downloads.DownloadStatus
import com.ariaboost.app.component.downloads.DownloadTask
import com.ariaboost.app.component.downloads.FilterTab
import com.ariaboost.app.component.downloads.SortOrder
import com.ariaboost.app.component.downloads.TimeFilter
import com.ariaboost.app.component.downloads.recommendedErrorAction
import com.ariaboost.app.component.engine.Aria2GlobalStat
import com.ariaboost.app.component.engine.EngineState
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.RowIconAction
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DownloadsScreen(
    tasks: List<DownloadTask>,
    allTasks: List<DownloadTask> = tasks,
    totalTaskCount: Int,
    hasLoaded: Boolean,
    uiState: DownloadsUiState,
    engineState: EngineState,
    globalStat: Aria2GlobalStat,
    settings: AppSettings = AppSettings(),
    defaultDownloadDir: File = File("/sdcard/Download/AriaBoost"),
    onFilterChange: (FilterTab) -> Unit,
    onCategoryChange: (DownloadCategory) -> Unit,
    onTimeFilterChange: (TimeFilter) -> Unit = {},
    onSortChange: (SortOrder) -> Unit,
    onSearchActiveChange: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onClearFilters: () -> Unit,
    onRefresh: () -> Unit = {},
    onTaskClick: (DownloadTask) -> Unit,
    onTaskLongClick: (DownloadTask) -> Unit,
    onPause: (DownloadTask) -> Unit,
    onResume: (DownloadTask) -> Unit,
    onForceStart: (DownloadTask) -> Unit = {},
    onErrorAction: (DownloadTask, DownloadErrorAction) -> Unit,
    onSwipeRemove: (DownloadTask) -> Unit,
    onOpenAddUrl: () -> Unit,
    onOpenAddMagnet: () -> Unit,
    onPickTorrentFile: () -> Unit,
    onOpenBatchDownload: () -> Unit = {},
    onOpenGrabber: () -> Unit = {},
    onOpenBrowser: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onRetryEngine: () -> Unit,
    onPauseSelected: () -> Unit,
    onResumeSelected: () -> Unit,
    onSelectAll: () -> Unit,
    onDeleteSelected: () -> Unit,
    onClearSelection: () -> Unit,
    onStartAll: () -> Unit = {},
    onPauseAll: () -> Unit = {},
    onRemoveAll: (Boolean) -> Unit = {},
    onRemoveAllFinished: (Boolean) -> Unit = {},
    onRemoveLeftoverPartFiles: () -> Unit = {},
    onExportLinks: () -> Unit = {},
    onExportJson: () -> Unit = {},
    onExportSingle: (DownloadTask) -> Unit = {},
    onImportText: (String) -> Unit = {},
    onShowStorageInfo: (Boolean) -> Unit = {},
    onShowProperties: (DownloadTask?) -> Unit = {},
    onShowRename: (DownloadTask?) -> Unit = {},
    onRenameConfirm: (DownloadTask, String) -> Unit = { _, _ -> },
    onShowUpdateReferer: (DownloadTask?) -> Unit = {},
    onUpdateRefererConfirm: (DownloadTask, String) -> Unit = { _, _ -> },
    onShowRemoveConfirm: (DownloadTask?) -> Unit = {},
    onRemoveConfirm: (DownloadTask, Boolean) -> Unit = { _, _ -> },
    onEditSettings: (DownloadTask) -> Unit = {},
    onRedownload: (DownloadTask) -> Unit = {},
    onRedownloadWithOptions: (DownloadTask) -> Unit = {},
    onMoveTask: (DownloadTask, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val railState = rememberWideNavigationRailState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var bulkMenuExpanded by remember { mutableStateOf(false) }
    var importDialogOpen by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var isRefreshing by remember { mutableStateOf(false) }
    var fabExpanded by rememberSaveable { mutableStateOf(false) }
    var expandedRowIds by remember { mutableStateOf(setOf<String>()) }
    val selectionMode = uiState.selectedIds.isNotEmpty()
    val reducedMotion = LocalReducedMotion.current
    val useBits = settings.speedUnitBitsPerSecond

    val visibleTabs = remember(settings.visibleTabsCsv) {
        val allowed = settings.visibleTabNames()
        FilterTab.entries.filter { it.name in allowed }.ifEmpty { listOf(FilterTab.ALL) }
    }
    val tabCounts = remember(allTasks) {
        mapOf(
            FilterTab.ALL to allTasks.size,
            FilterTab.DOWNLOADING to allTasks.count { it.isInProgress || it.status == DownloadStatus.PAUSED },
            FilterTab.FINISHED to allTasks.count { it.status == DownloadStatus.COMPLETE },
            FilterTab.ERROR to allTasks.count { it.status == DownloadStatus.ERROR },
            FilterTab.SCHEDULED to 0,
        )
    }
    val primaryActiveTask = remember(allTasks) {
        allTasks.firstOrNull { it.status == DownloadStatus.ACTIVE }
    }

    val subtitleText = when {
        globalStat.downloadSpeedBytesPerSec > 0L || globalStat.uploadSpeedBytesPerSec > 0L ->
            "Down ${DownloadUtils.formatSpeed(globalStat.downloadSpeedBytesPerSec, useBits)}  Up ${DownloadUtils.formatSpeed(globalStat.uploadSpeedBytesPerSec, useBits)}"
        engineState is EngineState.Error -> "Engine stopped"
        totalTaskCount == 0 -> "Ready"
        else -> "${globalStat.activeCount} active, $totalTaskCount total"
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                MediumFlexibleTopAppBar(
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { railState.expand() } }) {
                            Icon(painterResource(DesignR.drawable.ic_menu), contentDescription = "Open filters menu")
                        }
                    },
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
                        IconButton(onClick = onOpenBrowser) {
                            Icon(painterResource(DesignR.drawable.ic_browser), contentDescription = "Open browser")
                        }
                        Box {
                            IconButton(onClick = { sortMenuExpanded = true }) {
                                Icon(painterResource(DesignR.drawable.ic_sort), contentDescription = "Sort downloads")
                            }
                            DropdownMenuPopup(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false },
                            ) {
                                val sortEntries = SortOrder.entries
                                DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
                                    sortEntries.forEachIndexed { index, order ->
                                        SelectableDropdownMenuItem(
                                            selected = uiState.sortOrder == order,
                                            onClick = {
                                                onSortChange(order)
                                                sortMenuExpanded = false
                                            },
                                            text = { Text(order.label) },
                                            leadingIcon = {
                                                Icon(
                                                    painterResource(
                                                        if (uiState.sortOrder == order) DesignR.drawable.ic_check else DesignR.drawable.ic_sort,
                                                    ),
                                                    contentDescription = null,
                                                )
                                            },
                                            shapes = MenuDefaults.itemShape(index, sortEntries.size),
                                        )
                                    }
                                }
                            }
                        }
                        Box {
                            IconButton(onClick = { bulkMenuExpanded = true }) {
                                Icon(painterResource(DesignR.drawable.ic_more_vert), contentDescription = "More queue actions")
                            }
                            DropdownMenuPopup(
                                expanded = bulkMenuExpanded,
                                onDismissRequest = { bulkMenuExpanded = false },
                            ) {
                                val menuGroups = listOf(
                                    listOf(
                                        QueueMenuEntry("Start all", DesignR.drawable.ic_play) { onStartAll() },
                                        QueueMenuEntry("Pause all", DesignR.drawable.ic_pause) { onPauseAll() },
                                        QueueMenuEntry("Select all", DesignR.drawable.ic_select_all) { onSelectAll() },
                                    ),
                                    listOf(
                                        QueueMenuEntry("Batch download", DesignR.drawable.ic_download) { onOpenBatchDownload() },
                                        QueueMenuEntry("Link grabber", DesignR.drawable.ic_link) { onOpenGrabber() },
                                    ),
                                    listOf(
                                        QueueMenuEntry("Import downloads", DesignR.drawable.ic_import) { importDialogOpen = true },
                                        QueueMenuEntry("Export links", DesignR.drawable.ic_link) { onExportLinks() },
                                        QueueMenuEntry("Export JSON backup", DesignR.drawable.ic_export) { onExportJson() },
                                    ),
                                    listOf(
                                        QueueMenuEntry("Storage info", DesignR.drawable.ic_storage) { onShowStorageInfo(true) },
                                        QueueMenuEntry("Remove leftover part files", DesignR.drawable.ic_cleaning) { onRemoveLeftoverPartFiles() },
                                        QueueMenuEntry("Remove all finished", DesignR.drawable.ic_delete_sweep) { onRemoveAllFinished(false) },
                                        QueueMenuEntry("Remove all", DesignR.drawable.ic_delete, destructive = true) { onRemoveAll(false) },
                                    ),
                                    listOf(
                                        QueueMenuEntry("Settings", DesignR.drawable.ic_settings) { onOpenSettings() },
                                    ),
                                )
                                menuGroups.forEachIndexed { groupIndex, items ->
                                    if (groupIndex > 0) {
                                        Spacer(Modifier.height(AriaBoostSpacing.Xs))
                                    }
                                    DropdownMenuGroup(
                                        shapes = MenuDefaults.groupShape(groupIndex, menuGroups.size),
                                    ) {
                                        items.forEach { entry ->
                                            val tint = if (entry.destructive) {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                            DropdownMenuItem(
                                                text = { Text(entry.label, color = tint) },
                                                leadingIcon = {
                                                    Icon(
                                                        painterResource(entry.iconRes),
                                                        contentDescription = null,
                                                        tint = if (entry.destructive) {
                                                            MaterialTheme.colorScheme.error
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                    )
                                                },
                                                onClick = {
                                                    bulkMenuExpanded = false
                                                    entry.onClick()
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    scrollBehavior = scrollBehavior,
                )
            },
            bottomBar = {
                if (settings.bottomDockedProgressBar && primaryActiveTask != null) {
                    val summary = DownloadUtils.formatProgressText(
                        template = settings.progressTextTemplate,
                        completedBytes = primaryActiveTask.completedBytes,
                        totalBytes = primaryActiveTask.totalBytes,
                        speedBytesPerSec = primaryActiveTask.downloadSpeed,
                        activeTimeMs = primaryActiveTask.totalActiveTimeMs,
                        useBitsPerSecond = useBits,
                        includeActiveTimeInEta = settings.showActiveTimeInEta,
                    )
                    DockedQueueProgressBar(
                        progress = primaryActiveTask.progress,
                        summaryText = summary,
                        fileName = if (settings.showFullFilenameInBar) primaryActiveTask.fileName else null,
                        showChunks = settings.showProgressChunks,
                        indeterminate = primaryActiveTask.totalBytes <= 0L,
                        barHeight = settings.progressBarHeightDp.dp,
                        onClick = { onTaskClick(primaryActiveTask) },
                    )
                }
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm)
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    ) {
                        visibleTabs.forEachIndexed { index, tab ->
                            val count = tabCounts[tab] ?: 0
                            val label = if (settings.showTabCounts) "${tab.label} ($count)" else tab.label
                            ToggleButton(
                                checked = uiState.filterTab == tab,
                                onCheckedChange = { onFilterChange(tab) },
                                modifier = Modifier.semantics { role = Role.RadioButton },
                                shapes = when {
                                    visibleTabs.size == 1 -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                    index == 0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    index == visibleTabs.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                },
                            ) {
                                Text(label, maxLines = 1)
                            }
                        }
                    }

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

                    val listContent: @Composable () -> Unit = {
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
                                                expandedName = task.id in expandedRowIds,
                                                index = index,
                                                count = tasks.size,
                                                settings = settings,
                                                reducedMotion = reducedMotion,
                                                onClick = { onTaskClick(task) },
                                                onLongClick = { onTaskLongClick(task) },
                                                onIconClick = {
                                                    if (settings.rowIconAction == RowIconAction.EXPAND_FILENAME) {
                                                        expandedRowIds = if (task.id in expandedRowIds) expandedRowIds - task.id else expandedRowIds + task.id
                                                    } else {
                                                        onTaskLongClick(task)
                                                    }
                                                },
                                                onPause = { onPause(task) },
                                                onResume = { onResume(task) },
                                                onErrorAction = { action -> onErrorAction(task, action) },
                                                onRowAction = { action ->
                                                    when (action) {
                                                        RowAction.Open -> openFileSafely(context, File(task.saveDir, task.fileName))
                                                        RowAction.Share -> shareText(context, task.fileName, task.url)
                                                        RowAction.OpenFolder -> openFolderSafely(context, File(task.saveDir))
                                                        RowAction.Resume -> onResume(task)
                                                        RowAction.Pause -> onPause(task)
                                                        RowAction.ForceStart -> onForceStart(task)
                                                        RowAction.UpdateLink -> onErrorAction(task, DownloadErrorAction.EditUrl)
                                                        RowAction.UpdateReferer -> onShowUpdateReferer(task)
                                                        RowAction.EditSettings -> onEditSettings(task)
                                                        RowAction.Redownload -> onRedownload(task)
                                                        RowAction.RedownloadWithOptions -> onRedownloadWithOptions(task)
                                                        RowAction.CopyLink -> copyToClipboard(context, "Download link", task.url)
                                                        RowAction.CopyLinkAndName -> copyToClipboard(context, "Download link", "${task.fileName}\n${task.url}")
                                                        RowAction.ExportDownload -> onExportSingle(task)
                                                        RowAction.RenameFile -> onShowRename(task)
                                                        RowAction.Properties -> onShowProperties(task)
                                                        RowAction.MoveUp -> onMoveTask(task, -1)
                                                        RowAction.MoveDown -> onMoveTask(task, 1)
                                                        RowAction.Remove -> onShowRemoveConfirm(task)
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (settings.pullToRefreshEnabled) {
                        PullToRefreshBox(
                            isRefreshing = isRefreshing,
                            onRefresh = {
                                isRefreshing = true
                                onRefresh()
                                isRefreshing = false
                            },
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            listContent()
                        }
                    } else {
                        Box(modifier = Modifier.fillMaxSize()) {
                            listContent()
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

        ModalWideNavigationRail(
            state = railState,
            hideOnCollapse = true,
            header = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AriaBoostSpacing.Lg),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Filters",
                        style = MaterialTheme.typography.titleLargeEmphasized,
                    )
                    IconButton(onClick = { scope.launch { railState.collapse() } }) {
                        Icon(painterResource(DesignR.drawable.ic_close), contentDescription = "Close filters menu")
                    }
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = AriaBoostSpacing.Lg),
            ) {
                Text(
                    text = "File type",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = AriaBoostSpacing.Xl, vertical = AriaBoostSpacing.Sm),
                )
                DownloadCategory.entries.forEach { cat ->
                    val count = if (cat == DownloadCategory.ALL) allTasks.size else allTasks.count { it.category == cat }
                    val labelText = if (settings.showTabCounts && count > 0) "${cat.label} ($count)" else cat.label
                    WideNavigationRailItem(
                        railExpanded = true,
                        selected = uiState.selectedCategory == cat,
                        onClick = {
                            onCategoryChange(cat)
                            scope.launch { railState.collapse() }
                        },
                        icon = { Icon(painterResource(categoryIconRes(cat)), contentDescription = null) },
                        label = { Text(labelText, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm, horizontal = AriaBoostSpacing.Lg),
                )
                Text(
                    text = "Time",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = AriaBoostSpacing.Xl, vertical = AriaBoostSpacing.Sm),
                )
                TimeFilter.entries.forEach { tf ->
                    WideNavigationRailItem(
                        railExpanded = true,
                        selected = uiState.selectedTimeFilter == tf,
                        onClick = {
                            onTimeFilterChange(tf)
                            scope.launch { railState.collapse() }
                        },
                        icon = { Icon(painterResource(timeFilterIconRes(tf)), contentDescription = null) },
                        label = { Text(tf.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant,
                    modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm, horizontal = AriaBoostSpacing.Lg),
                )
                WideNavigationRailItem(
                    railExpanded = true,
                    selected = false,
                    onClick = {
                        scope.launch { railState.collapse() }
                        onOpenSettings()
                    },
                    icon = { Icon(painterResource(DesignR.drawable.ic_settings), contentDescription = null) },
                    label = { Text("Settings") },
                )
            }
        }
    }

    if (uiState.showStorageInfoDialog) {
        StorageInfoDialog(downloadDir = defaultDownloadDir, onDismiss = { onShowStorageInfo(false) })
    }

    uiState.propertiesTask?.let { task ->
        DownloadPropertiesDialog(task = task, useBitsPerSecond = useBits, onDismiss = { onShowProperties(null) })
    }

    uiState.renameTask?.let { task ->
        var nameInput by remember(task.id) { mutableStateOf(task.fileName) }
        AlertDialog(
            onDismissRequest = { onShowRename(null) },
            title = { Text("Rename file") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("New filename") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = { onRenameConfirm(task, nameInput); onShowRename(null) }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { onShowRename(null) }) { Text("Cancel") }
            },
        )
    }

    uiState.updateRefererTask?.let { task ->
        var refererInput by remember(task.id) { mutableStateOf(task.referer) }
        AlertDialog(
            onDismissRequest = { onShowUpdateReferer(null) },
            title = { Text("Update referer") },
            text = {
                OutlinedTextField(
                    value = refererInput,
                    onValueChange = { refererInput = it },
                    label = { Text("Referer URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = { onUpdateRefererConfirm(task, refererInput); onShowUpdateReferer(null) }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { onShowUpdateReferer(null) }) { Text("Cancel") }
            },
        )
    }

    uiState.removeConfirmTask?.let { task ->
        var deleteFiles by remember(task.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { onShowRemoveConfirm(null) },
            title = { Text("Remove download?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                    Text(task.fileName, style = MaterialTheme.typography.bodyMedium)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { deleteFiles = !deleteFiles },
                    ) {
                        Checkbox(checked = deleteFiles, onCheckedChange = { deleteFiles = it })
                        Text("Also delete file from storage")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onRemoveConfirm(task, deleteFiles); onShowRemoveConfirm(null) }) { Text("Remove") }
            },
            dismissButton = {
                TextButton(onClick = { onShowRemoveConfirm(null) }) { Text("Cancel") }
            },
        )
    }

    if (importDialogOpen) {
        AlertDialog(
            onDismissRequest = { importDialogOpen = false },
            title = { Text("Import downloads") },
            text = {
                OutlinedTextField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = { Text("Paste JSON, .1dm text, or URLs") },
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val raw = importText
                    importText = ""
                    importDialogOpen = false
                    onImportText(raw)
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { importDialogOpen = false }) { Text("Cancel") }
            },
        )
    }
}

private data class QueueMenuEntry(
    val label: String,
    val iconRes: Int,
    val destructive: Boolean = false,
    val onClick: () -> Unit,
)

private fun categoryIconRes(category: DownloadCategory): Int = when (category) {
    DownloadCategory.ALL -> DesignR.drawable.ic_category
    DownloadCategory.VIDEO -> DesignR.drawable.ic_video
    DownloadCategory.AUDIO -> DesignR.drawable.ic_audio
    DownloadCategory.IMAGES -> DesignR.drawable.ic_image
    DownloadCategory.DOCUMENTS -> DesignR.drawable.ic_file
    DownloadCategory.ARCHIVES -> DesignR.drawable.ic_archive
    DownloadCategory.APPS -> DesignR.drawable.ic_apk
    DownloadCategory.TORRENTS -> DesignR.drawable.ic_magnet
    DownloadCategory.SUBTITLES -> DesignR.drawable.ic_subtitles
    DownloadCategory.OTHER -> DesignR.drawable.ic_more_horiz
}

private fun timeFilterIconRes(filter: TimeFilter): Int = when (filter) {
    TimeFilter.ALL -> DesignR.drawable.ic_schedule
    TimeFilter.TODAY -> DesignR.drawable.ic_today
    TimeFilter.YESTERDAY -> DesignR.drawable.ic_history
    TimeFilter.THIS_WEEK -> DesignR.drawable.ic_calendar_week
    TimeFilter.THIS_MONTH -> DesignR.drawable.ic_calendar_month
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun shareText(context: Context, title: String, text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, title)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(send, title)) }
}

private fun openFileSafely(context: Context, file: File) {
    if (!file.exists()) return
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(file.toUri(), "*/*")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    runCatching { context.startActivity(intent) }
}

private fun openFolderSafely(context: Context, dir: File) {
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(dir.toUri(), "resource/folder")
    }
    runCatching { context.startActivity(intent) }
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
    expandedName: Boolean,
    index: Int,
    count: Int,
    settings: AppSettings,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onIconClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onErrorAction: (DownloadErrorAction) -> Unit,
    onRowAction: (RowAction) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val useBits = settings.speedUnitBitsPerSecond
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
        colors = ListItemDefaults.segmentedColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        leadingContent = {
            if (selectionMode) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onClick() },
                )
            } else {
                IconButton(onClick = onIconClick) {
                    Icon(
                        painterResource(if (task.status == DownloadStatus.ERROR) DesignR.drawable.ic_error else iconRes),
                        contentDescription = if (settings.rowIconAction == RowIconAction.EXPAND_FILENAME) "Toggle filename" else "Select download",
                        tint = if (task.status == DownloadStatus.ERROR) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        },
        trailingContent = {
            if (!selectionMode) {
                Row(verticalAlignment = Alignment.CenterVertically) {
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
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(painterResource(DesignR.drawable.ic_more_vert), contentDescription = "More actions for ${task.fileName}")
                        }
                        DownloadRowMenu(
                            task = task,
                            expanded = menuExpanded,
                            showMoveActions = count > 1,
                            onDismiss = { menuExpanded = false },
                            onAction = onRowAction,
                        )
                    }
                }
            }
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs)) {
                val meta = when (task.status) {
                    DownloadStatus.ACTIVE -> DownloadUtils.formatProgressText(
                        template = settings.progressTextTemplate,
                        completedBytes = task.completedBytes,
                        totalBytes = task.totalBytes,
                        speedBytesPerSec = task.downloadSpeed,
                        activeTimeMs = task.totalActiveTimeMs,
                        useBitsPerSecond = useBits,
                        includeActiveTimeInEta = settings.showActiveTimeInEta,
                    )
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
                if (task.status == DownloadStatus.ACTIVE || (task.status == DownloadStatus.PAUSED && task.totalBytes > 0L)) {
                    MultipartProgressBar(
                        progress = task.progress,
                        showChunks = settings.showProgressChunks,
                        barHeight = settings.progressBarHeightDp.dp,
                        indeterminate = task.status == DownloadStatus.ACTIVE && task.totalBytes <= 0L && !reducedMotion,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
    ) {
        Text(
            text = task.fileName,
            maxLines = if (expandedName || settings.showFullFilenameInBar) 4 else 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
