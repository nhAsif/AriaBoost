package com.ariaboost.app.feature.downloads

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.ModalWideNavigationRail
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.ariaboost.app.common.ui.AriaBoostCornerRadius
import com.ariaboost.app.common.ui.AriaBoostMonoStyle
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.DockedQueueProgressBar
import com.ariaboost.app.common.ui.LocalAriaBoostColors
import com.ariaboost.app.common.ui.LocalReducedMotion
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.common.ui.SegmentedPartsProgressBar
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
    val railState = rememberWideNavigationRailState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var bulkMenuExpanded by remember { mutableStateOf(false) }
    var overflowSubmenu by remember { mutableStateOf<String?>(null) }
    var importDialogOpen by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var isRefreshing by remember { mutableStateOf(false) }
    var fabExpanded by rememberSaveable { mutableStateOf(false) }
    var expandedRowIds by remember { mutableStateOf(setOf<String>()) }
    var drawerTypesExpanded by remember { mutableStateOf(true) }
    var drawerDownloadExpanded by remember { mutableStateOf(true) }
    var drawerOptionsExpanded by remember { mutableStateOf(true) }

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
            FilterTab.SCHEDULED to allTasks.count { it.isScheduled },
        )
    }
    val primaryActiveTask = remember(allTasks) {
        allTasks.firstOrNull { it.status == DownloadStatus.ACTIVE }
    }

    val subtitleText = when {
        globalStat.downloadSpeedBytesPerSec > 0L ->
            "${DownloadUtils.formatSpeed(globalStat.downloadSpeedBytesPerSec, useBits)} ↓ · ${globalStat.activeCount} active"
        engineState is EngineState.Error -> "Engine stopped"
        totalTaskCount == 0 -> "Ready"
        else -> "${globalStat.activeCount} active · $totalTaskCount total"
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.surface,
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
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                // M3 Expressive Top Header (AriaBoost brand bolt + live mono speed + circular tonal icons)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .statusBarsPadding()
                        .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Md),
                    verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .clip(AriaBoostCornerRadius.Md)
                                .clickable { scope.launch { railState.expand() } }
                                .padding(end = AriaBoostSpacing.Sm),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = AriaBoostCornerRadius.Md,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(DesignR.drawable.ic_bolt),
                                    contentDescription = "Open quick controls drawer",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = if (selectionMode) "${uiState.selectedIds.size} selected" else "AriaBoost",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = subtitleText,
                                    style = AriaBoostMonoStyle.Sm,
                                    color = if (engineState is EngineState.Error) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HeaderCircleIconButton(
                                iconRes = if (uiState.searchActive) DesignR.drawable.ic_close else DesignR.drawable.ic_search,
                                contentDescription = if (uiState.searchActive) "Close search" else "Search downloads",
                                onClick = { onSearchActiveChange(!uiState.searchActive) },
                            )
                            Box {
                                HeaderCircleIconButton(
                                    iconRes = DesignR.drawable.ic_sort,
                                    contentDescription = "Sort queue",
                                    onClick = { sortMenuExpanded = true },
                                )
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
                            HeaderCircleIconButton(
                                iconRes = DesignR.drawable.ic_hub,
                                contentDescription = "Add torrent or magnet",
                                onClick = onOpenAddMagnet,
                            )
                            Box {
                                HeaderCircleIconButton(
                                    iconRes = DesignR.drawable.ic_more_vert,
                                    contentDescription = "More queue actions",
                                    onClick = {
                                        overflowSubmenu = null
                                        bulkMenuExpanded = true
                                    },
                                )
                                OverflowQueueMenu(
                                    expanded = bulkMenuExpanded,
                                    overflowSubmenu = overflowSubmenu,
                                    onChangeSubmenu = { overflowSubmenu = it },
                                    onDismiss = {
                                        bulkMenuExpanded = false
                                        overflowSubmenu = null
                                    },
                                    onStartAll = onStartAll,
                                    onPauseAll = onPauseAll,
                                    onSelectAll = onSelectAll,
                                    onRemoveAll = { onRemoveAll(false) },
                                    onRemoveAllFinished = { onRemoveAllFinished(false) },
                                    onRemoveLeftoverPartFiles = onRemoveLeftoverPartFiles,
                                    onOpenImport = { importDialogOpen = true },
                                    onOpenBatchDownload = onOpenBatchDownload,
                                    onExportLinks = onExportLinks,
                                    onExportJson = onExportJson,
                                    onShowStorageInfo = { onShowStorageInfo(true) },
                                    onOpenGrabber = onOpenGrabber,
                                    onOpenBrowser = onOpenBrowser,
                                    onOpenSettings = onOpenSettings,
                                )
                            }
                        }
                    }

                    // Expandable Search Input
                    AnimatedVisibility(visible = uiState.searchActive, enter = fadeIn(), exit = fadeOut()) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchQueryChange,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Search filename or URL") },
                            singleLine = true,
                            shape = AriaBoostCornerRadius.Md,
                            colors = OutlinedTextFieldDefaults.colors(
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedBorderColor = Color.Transparent,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                            ),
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

                    // Segmented Status Tabs Pill Track
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = AriaBoostCornerRadius.Full,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp)
                                .selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            visibleTabs.forEach { tab ->
                                val selected = uiState.filterTab == tab
                                val count = tabCounts[tab] ?: 0
                                val shortLabel = when (tab) {
                                    FilterTab.ALL -> "All"
                                    FilterTab.DOWNLOADING -> "Active"
                                    FilterTab.FINISHED -> "Done"
                                    FilterTab.ERROR -> "Error"
                                    FilterTab.SCHEDULED -> "Sched"
                                }
                                val label = if (settings.showTabCounts) "$shortLabel ($count)" else shortLabel
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(AriaBoostCornerRadius.Full)
                                        .background(
                                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        )
                                        .semantics { role = Role.Tab }
                                        .clickable { onFilterChange(tab) }
                                        .padding(vertical = 8.dp, horizontal = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    // File Type Filter Chips Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                    ) {
                        val chipCategories = listOf(
                            DownloadCategory.ALL,
                            DownloadCategory.APPS,
                            DownloadCategory.TORRENTS,
                            DownloadCategory.VIDEO,
                            DownloadCategory.AUDIO,
                            DownloadCategory.ARCHIVES,
                            DownloadCategory.DOCUMENTS,
                            DownloadCategory.IMAGES,
                            DownloadCategory.SUBTITLES,
                            DownloadCategory.OTHER,
                        )
                        chipCategories.forEach { category ->
                            val selected = uiState.selectedCategory == category
                            val count = if (category == DownloadCategory.ALL) {
                                allTasks.size
                            } else {
                                allTasks.count { it.category == category }
                            }
                            val displayName = when (category) {
                                DownloadCategory.ALL -> "Everything"
                                DownloadCategory.APPS -> "Programs"
                                else -> category.label
                            }
                            val chipLabel = if (settings.showTabCounts && count > 0) "$displayName ($count)" else displayName
                            Surface(
                                color = if (selected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                },
                                shape = AriaBoostCornerRadius.Full,
                                modifier = Modifier
                                    .clip(AriaBoostCornerRadius.Full)
                                    .clickable { onCategoryChange(category) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (selected) {
                                        Icon(
                                            painterResource(DesignR.drawable.ic_check),
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                if (engineState is EngineState.Error) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = AriaBoostCornerRadius.Xl,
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
                            EmptyDownloadsCard(
                                iconRes = DesignR.drawable.ic_download,
                                title = "No downloads yet",
                                body = "Add an HTTP, FTP, SFTP, magnet, torrent, or metalink source to begin.",
                                actionLabel = "Add a download",
                                onAction = onOpenAddUrl,
                            )
                        }
                        tasks.isEmpty() && uiState.filterTab == FilterTab.ERROR -> {
                            EmptyDownloadsCard(
                                iconRes = DesignR.drawable.ic_verified,
                                title = "No failed downloads",
                                body = "All queued transfers are running or completed cleanly.",
                                actionLabel = null,
                                onAction = null,
                            )
                        }
                        tasks.isEmpty() -> {
                            EmptyDownloadsCard(
                                iconRes = DesignR.drawable.ic_download,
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
                                    top = AriaBoostSpacing.Sm,
                                    bottom = if (selectionMode) 128.dp else 108.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md),
                            ) {
                                itemsIndexed(tasks, key = { _, item -> item.id }) { _, task ->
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
                                                        shape = AriaBoostCornerRadius.Xl,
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
                                        ExpressiveDownloadCard(
                                            task = task,
                                            selected = task.id in uiState.selectedIds,
                                            selectionMode = selectionMode,
                                            isActiveDetail = task.id == uiState.activeDetailId,
                                            expandedName = task.id in expandedRowIds,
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
                                            onOpenFile = { openFileSafely(context, File(task.saveDir, task.fileName)) },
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
        }

        // Scrim & Expressive Quick Add Speed Dial
        if (!selectionMode) {
            AnimatedVisibility(
                visible = fabExpanded,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { fabExpanded = false },
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = AriaBoostSpacing.Lg, bottom = if (settings.bottomDockedProgressBar && primaryActiveTask != null) 88.dp else 24.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val extColors = LocalAriaBoostColors.current
                AnimatedVisibility(
                    visible = fabExpanded,
                    enter = fadeIn() + scaleIn(initialScale = 0.85f),
                    exit = fadeOut() + scaleOut(targetScale = 0.85f),
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SpeedDialItem(
                            label = "Import from text file",
                            iconRes = DesignR.drawable.ic_file,
                            containerColor = extColors.successContainer,
                            contentColor = extColors.onSuccessContainer,
                            onClick = {
                                fabExpanded = false
                                importDialogOpen = true
                            },
                        )
                        SpeedDialItem(
                            label = "From clipboard",
                            iconRes = DesignR.drawable.ic_paste,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = {
                                fabExpanded = false
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                val clip = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim().orEmpty()
                                if (clip.isNotEmpty()) {
                                    onImportText(clip)
                                } else {
                                    onOpenAddUrl()
                                }
                            },
                        )
                        SpeedDialItem(
                            label = "Add link",
                            iconRes = DesignR.drawable.ic_link,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = {
                                fabExpanded = false
                                onOpenAddUrl()
                            },
                        )
                        SpeedDialItem(
                            label = "Torrent or magnet",
                            iconRes = DesignR.drawable.ic_hub,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = {
                                fabExpanded = false
                                onOpenAddMagnet()
                            },
                        )
                    }
                }

                // Expressive Squircle FAB matching DownloadsHub & QuickAddSpeedDial
                Surface(
                    onClick = { fabExpanded = !fabExpanded },
                    shape = AriaBoostCornerRadius.Lg,
                    color = if (fabExpanded) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    contentColor = if (fabExpanded) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    },
                    shadowElevation = 6.dp,
                ) {
                    if (fabExpanded) {
                        Box(
                            modifier = Modifier.size(56.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(DesignR.drawable.ic_close),
                                contentDescription = "Close add menu",
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                        ) {
                            Icon(
                                painter = painterResource(DesignR.drawable.ic_add),
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = "Add download",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }

        // Selection Floating Toolbar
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

        // M3 Expressive Quick Controls Drawer matching ariaboost_quick_controls_drawer.html
        ModalWideNavigationRail(
            state = railState,
            hideOnCollapse = true,
            colors = androidx.compose.material3.WideNavigationRailDefaults.colors(
                modalContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            header = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .clip(AriaBoostCornerRadius.Full)
                            .clickable {
                                scope.launch { railState.collapse() }
                                onOpenSettings()
                            }
                            .padding(end = 8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh, AriaBoostCornerRadius.Full),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painterResource(DesignR.drawable.ic_settings),
                                contentDescription = "Settings",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Text(
                            text = "Settings",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(AriaBoostCornerRadius.Full)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .clickable {
                                scope.launch { railState.collapse() }
                                onShowStorageInfo(true)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            painterResource(DesignR.drawable.ic_dns),
                            contentDescription = "Storage info",
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            },
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = AriaBoostSpacing.Md, vertical = AriaBoostSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                // TYPES section
                DrawerSectionHeader(
                    title = "TYPES",
                    expanded = drawerTypesExpanded,
                    onToggle = { drawerTypesExpanded = !drawerTypesExpanded },
                )
                AnimatedVisibility(visible = drawerTypesExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val drawerCategoryOrder = listOf(
                            DownloadCategory.ALL,
                            DownloadCategory.TORRENTS,
                            DownloadCategory.ARCHIVES,
                            DownloadCategory.DOCUMENTS,
                            DownloadCategory.AUDIO,
                            DownloadCategory.VIDEO,
                            DownloadCategory.SUBTITLES,
                            DownloadCategory.IMAGES,
                            DownloadCategory.APPS,
                            DownloadCategory.OTHER,
                        )
                        drawerCategoryOrder.forEach { cat ->
                            val count = if (cat == DownloadCategory.ALL) allTasks.size else allTasks.count { it.category == cat }
                            val selected = uiState.selectedCategory == cat
                            val labelText = when (cat) {
                                DownloadCategory.ALL -> "Everything"
                                DownloadCategory.ARCHIVES -> "Compressed"
                                DownloadCategory.AUDIO -> "Music"
                                DownloadCategory.IMAGES -> "Photos"
                                DownloadCategory.APPS -> "Programs"
                                DownloadCategory.OTHER -> "Others"
                                else -> cat.label
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(AriaBoostCornerRadius.Full)
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                    )
                                    .clickable {
                                        onCategoryChange(cat)
                                        scope.launch { railState.collapse() }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Icon(
                                        painterResource(categoryIconRes(cat)),
                                        contentDescription = null,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = labelText,
                                        style = if (selected) MaterialTheme.typography.labelLarge else MaterialTheme.typography.bodyMedium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                                if (count > 0) {
                                    Text(
                                        text = "$count",
                                        style = AriaBoostMonoStyle.Sm,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                // DOWNLOAD quick status section
                DrawerSectionHeader(
                    title = "DOWNLOAD",
                    expanded = drawerDownloadExpanded,
                    onToggle = { drawerDownloadExpanded = !drawerDownloadExpanded },
                )
                AnimatedVisibility(visible = drawerDownloadExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md)) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = AriaBoostCornerRadius.Lg,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(AriaBoostSpacing.Md)) {
                                Text(
                                    text = "Download location",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = defaultDownloadDir.absolutePath,
                                    style = AriaBoostMonoStyle.Sm,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        DrawerMetricBar(
                            label = "Number of downloads",
                            valueText = "${settings.maxConcurrentDownloads}",
                            fraction = (settings.maxConcurrentDownloads / 16f).coerceIn(0.08f, 1f),
                        )
                        DrawerMetricBar(
                            label = "Number of parts",
                            valueText = "${settings.defaultConnections}",
                            fraction = (settings.defaultConnections / 32f).coerceIn(0.08f, 1f),
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                // Quick tools / OPTIONS
                DrawerSectionHeader(
                    title = "OPTIONS",
                    expanded = drawerOptionsExpanded,
                    onToggle = { drawerOptionsExpanded = !drawerOptionsExpanded },
                )
                AnimatedVisibility(visible = drawerOptionsExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        DrawerToolRow(
                            label = "Browser",
                            iconRes = DesignR.drawable.ic_browser,
                            onClick = {
                                scope.launch { railState.collapse() }
                                onOpenBrowser()
                            },
                        )
                        DrawerToolRow(
                            label = "Link grabber",
                            iconRes = DesignR.drawable.ic_bolt,
                            onClick = {
                                scope.launch { railState.collapse() }
                                onOpenGrabber()
                            },
                        )
                        DrawerToolRow(
                            label = "Batch download",
                            iconRes = DesignR.drawable.ic_download,
                            onClick = {
                                scope.launch { railState.collapse() }
                                onOpenBatchDownload()
                            },
                        )
                        DrawerToolRow(
                            label = "Settings",
                            iconRes = DesignR.drawable.ic_settings,
                            onClick = {
                                scope.launch { railState.collapse() }
                                onOpenSettings()
                            },
                        )
                    }
                }

                Spacer(Modifier.height(AriaBoostSpacing.Lg))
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

@Composable
private fun HeaderCircleIconButton(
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
private fun SpeedDialItem(
    label: String,
    iconRes: Int,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md),
        modifier = Modifier
            .clip(AriaBoostCornerRadius.Full)
            .clickable(onClick = onClick),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shape = AriaBoostCornerRadius.Full,
            shadowElevation = 4.dp,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        Surface(
            color = containerColor,
            contentColor = contentColor,
            shape = AriaBoostCornerRadius.Lg,
            shadowElevation = 4.dp,
            modifier = Modifier.size(48.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun DrawerSectionHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AriaBoostCornerRadius.Full)
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Icon(
            painterResource(if (expanded) DesignR.drawable.ic_expand_less else DesignR.drawable.ic_arrow_down),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun DrawerMetricBar(
    label: String,
    valueText: String,
    fraction: Float,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = valueText,
                style = AriaBoostMonoStyle.Sm,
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
private fun DrawerToolRow(
    label: String,
    iconRes: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AriaBoostCornerRadius.Full)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OverflowQueueMenu(
    expanded: Boolean,
    overflowSubmenu: String?,
    onChangeSubmenu: (String?) -> Unit,
    onDismiss: () -> Unit,
    onStartAll: () -> Unit,
    onPauseAll: () -> Unit,
    onSelectAll: () -> Unit,
    onRemoveAll: () -> Unit,
    onRemoveAllFinished: () -> Unit,
    onRemoveLeftoverPartFiles: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenBatchDownload: () -> Unit,
    onExportLinks: () -> Unit,
    onExportJson: () -> Unit,
    onShowStorageInfo: () -> Unit,
    onOpenGrabber: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        when (overflowSubmenu) {
            "action" -> {
                DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
                    DropdownMenuItem(
                        text = { Text("Action") },
                        leadingIcon = {
                            Icon(
                                painterResource(DesignR.drawable.ic_arrow_back),
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        onClick = { onChangeSubmenu(null) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    listOf(
                        QueueMenuEntry("Start all", DesignR.drawable.ic_play) { onStartAll() },
                        QueueMenuEntry("Pause all", DesignR.drawable.ic_pause) { onPauseAll() },
                        QueueMenuEntry("Select all", DesignR.drawable.ic_select_all) { onSelectAll() },
                        QueueMenuEntry("Remove all", DesignR.drawable.ic_delete, destructive = true) { onRemoveAll() },
                        QueueMenuEntry("Remove all finished", DesignR.drawable.ic_delete_sweep) { onRemoveAllFinished() },
                        QueueMenuEntry("Remove leftover part files", DesignR.drawable.ic_cleaning) { onRemoveLeftoverPartFiles() },
                        QueueMenuEntry("Import downloads", DesignR.drawable.ic_import) { onOpenImport() },
                    ).forEach { entry ->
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
                                    tint = if (entry.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            onClick = {
                                onDismiss()
                                entry.onClick()
                            },
                        )
                    }
                }
            }
            "other" -> {
                DropdownMenuGroup(shapes = MenuDefaults.groupShapes()) {
                    DropdownMenuItem(
                        text = { Text("Other tools") },
                        leadingIcon = {
                            Icon(
                                painterResource(DesignR.drawable.ic_arrow_back),
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        onClick = { onChangeSubmenu(null) },
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    listOf(
                        QueueMenuEntry("Batch download", DesignR.drawable.ic_download) { onOpenBatchDownload() },
                        QueueMenuEntry("Export links", DesignR.drawable.ic_link) { onExportLinks() },
                        QueueMenuEntry("Export JSON backup", DesignR.drawable.ic_export) { onExportJson() },
                        QueueMenuEntry("Storage info", DesignR.drawable.ic_storage) { onShowStorageInfo() },
                    ).forEach { entry ->
                        DropdownMenuItem(
                            text = { Text(entry.label) },
                            leadingIcon = {
                                Icon(
                                    painterResource(entry.iconRes),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            },
                            onClick = {
                                onDismiss()
                                entry.onClick()
                            },
                        )
                    }
                }
            }
            else -> {
                val menuGroups = listOf(
                    listOf(
                        QueueMenuEntry("Action", DesignR.drawable.ic_play) { onChangeSubmenu("action") },
                        QueueMenuEntry("Other tools", DesignR.drawable.ic_category) { onChangeSubmenu("other") },
                    ),
                    listOf(
                        QueueMenuEntry("Browser", DesignR.drawable.ic_browser) {
                            onDismiss()
                            onOpenBrowser()
                        },
                        QueueMenuEntry("Grabber", DesignR.drawable.ic_bolt) {
                            onDismiss()
                            onOpenGrabber()
                        },
                        QueueMenuEntry("Storage info", DesignR.drawable.ic_storage) {
                            onDismiss()
                            onShowStorageInfo()
                        },
                    ),
                    listOf(
                        QueueMenuEntry("Settings", DesignR.drawable.ic_settings) {
                            onDismiss()
                            onOpenSettings()
                        },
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
                            DropdownMenuItem(
                                text = { Text(entry.label) },
                                leadingIcon = {
                                    Icon(
                                        painterResource(entry.iconRes),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                trailingIcon = if (entry.label == "Action" || entry.label == "Other tools") {
                                    {
                                        Icon(
                                            painterResource(DesignR.drawable.ic_chevron_right),
                                            contentDescription = "Open submenu",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else {
                                    null
                                },
                                onClick = entry.onClick,
                            )
                        }
                    }
                }
            }
        }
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
    DownloadCategory.TORRENTS -> DesignR.drawable.ic_hub
    DownloadCategory.SUBTITLES -> DesignR.drawable.ic_subtitles
    DownloadCategory.OTHER -> DesignR.drawable.ic_more_horiz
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
private fun EmptyDownloadsCard(
    iconRes: Int,
    title: String,
    body: String,
    actionLabel: String?,
    onAction: (() -> Unit)?,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(AriaBoostSpacing.Lg),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = AriaBoostCornerRadius.Xl,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = AriaBoostSpacing.Lg),
        ) {
            Column(
                modifier = Modifier.padding(AriaBoostSpacing.Xl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                Icon(
                    painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(34.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (actionLabel != null && onAction != null) {
                    Spacer(Modifier.height(AriaBoostSpacing.Xs))
                    Button(
                        onClick = onAction,
                        shape = AriaBoostCornerRadius.Full,
                    ) {
                        Text(actionLabel)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExpressiveDownloadCard(
    task: DownloadTask,
    selected: Boolean,
    selectionMode: Boolean,
    isActiveDetail: Boolean,
    expandedName: Boolean,
    count: Int,
    settings: AppSettings,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onIconClick: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpenFile: () -> Unit,
    onErrorAction: (DownloadErrorAction) -> Unit,
    onRowAction: (RowAction) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val extColors = LocalAriaBoostColors.current
    val useBits = settings.speedUnitBitsPerSecond
    val isApk = task.fileName.endsWith(".apk", ignoreCase = true)

    val cardBg = when {
        selected || isActiveDetail -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }

    val leadingBg = when (task.status) {
        DownloadStatus.COMPLETE -> extColors.successContainer
        DownloadStatus.ERROR -> MaterialTheme.colorScheme.errorContainer
        DownloadStatus.ACTIVE, DownloadStatus.QUEUED, DownloadStatus.COPYING -> MaterialTheme.colorScheme.primaryContainer
        DownloadStatus.PAUSED -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val leadingTint = when (task.status) {
        DownloadStatus.COMPLETE -> extColors.onSuccessContainer
        DownloadStatus.ERROR -> MaterialTheme.colorScheme.onErrorContainer
        DownloadStatus.ACTIVE, DownloadStatus.QUEUED, DownloadStatus.COPYING -> MaterialTheme.colorScheme.onPrimaryContainer
        DownloadStatus.PAUSED -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val leadingIcon = when {
        task.status == DownloadStatus.COMPLETE -> DesignR.drawable.ic_check_circle
        task.status == DownloadStatus.ERROR -> DesignR.drawable.ic_error
        task.kind == DownloadKind.MAGNET -> DesignR.drawable.ic_hub
        task.kind == DownloadKind.TORRENT || task.kind == DownloadKind.METALINK -> DesignR.drawable.ic_file
        task.category == DownloadCategory.APPS -> DesignR.drawable.ic_apk
        task.category == DownloadCategory.VIDEO -> DesignR.drawable.ic_video
        task.category == DownloadCategory.AUDIO -> DesignR.drawable.ic_audio
        task.category == DownloadCategory.IMAGES -> DesignR.drawable.ic_image
        task.category == DownloadCategory.ARCHIVES -> DesignR.drawable.ic_archive
        else -> DesignR.drawable.ic_download
    }
    val errorAction = if (task.status == DownloadStatus.ERROR) recommendedErrorAction(task.errorCode) else null

    Surface(
        color = cardBg,
        shape = AriaBoostCornerRadius.Xl,
        modifier = Modifier
            .fillMaxWidth()
            .clip(AriaBoostCornerRadius.Xl)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AriaBoostSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md),
        ) {
            // Card Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md),
                ) {
                    if (selectionMode) {
                        Checkbox(
                            checked = selected,
                            onCheckedChange = { onClick() },
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(AriaBoostCornerRadius.Md)
                                .background(leadingBg)
                                .clickable(onClick = onIconClick),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(leadingIcon),
                                contentDescription = if (settings.rowIconAction == RowIconAction.EXPAND_FILENAME) "Toggle filename" else "Select download",
                                tint = leadingTint,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = task.fileName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (expandedName || settings.showFullFilenameInBar) 4 else 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                        ) {
                            val sizeLabel = if (task.totalBytes > 0L) {
                                DownloadUtils.formatBytes(task.totalBytes)
                            } else {
                                DownloadUtils.formatBytes(task.completedBytes)
                            }
                            Text(
                                text = sizeLabel,
                                style = AriaBoostMonoStyle.Sm,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            when (task.status) {
                                DownloadStatus.ACTIVE, DownloadStatus.PAUSED -> {
                                    if (task.totalBytes > 0L) {
                                        Surface(
                                            color = extColors.successContainer,
                                            shape = AriaBoostCornerRadius.Full,
                                        ) {
                                            Text(
                                                text = "Resumable",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = extColors.onSuccessContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                DownloadStatus.COMPLETE -> {
                                    val dur = if (task.totalActiveTimeMs > 0L) {
                                        "Completed in ${DownloadUtils.formatDuration(task.totalActiveTimeMs)}"
                                    } else {
                                        "Completed"
                                    }
                                    Text(
                                        text = dur,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                }
                                DownloadStatus.ERROR -> {
                                    Text(
                                        text = task.errorMessage ?: "Failed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                DownloadStatus.QUEUED -> {
                                    Text(
                                        text = "Queued",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                DownloadStatus.COPYING -> {
                                    Text(
                                        text = "Copying to folder",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.width(AriaBoostSpacing.Sm))

                if (!selectionMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        when (task.status) {
                            DownloadStatus.ACTIVE, DownloadStatus.QUEUED -> {
                                Surface(
                                    onClick = onPause,
                                    shape = AriaBoostCornerRadius.Full,
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painterResource(DesignR.drawable.ic_pause),
                                            contentDescription = "Pause ${task.fileName}",
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                            DownloadStatus.PAUSED -> {
                                Surface(
                                    onClick = onResume,
                                    shape = AriaBoostCornerRadius.Full,
                                    color = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painterResource(DesignR.drawable.ic_play),
                                            contentDescription = "Resume ${task.fileName}",
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                            DownloadStatus.ERROR -> {
                                val label = when (errorAction) {
                                    DownloadErrorAction.FreeSpace -> "Free space"
                                    DownloadErrorAction.EditUrl -> "Change URL"
                                    else -> "Retry"
                                }
                                FilledTonalButton(
                                    onClick = { onErrorAction(errorAction ?: DownloadErrorAction.Retry) },
                                    shape = AriaBoostCornerRadius.Full,
                                ) {
                                    Text(label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                            DownloadStatus.COMPLETE -> {
                                Box {
                                    Surface(
                                        onClick = { menuExpanded = true },
                                        shape = AriaBoostCornerRadius.Full,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                painterResource(DesignR.drawable.ic_more_vert),
                                                contentDescription = "More actions for ${task.fileName}",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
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
                            DownloadStatus.COPYING -> Unit
                        }
                        if (task.status != DownloadStatus.COMPLETE) {
                            Box {
                                Surface(
                                    onClick = { menuExpanded = true },
                                    shape = AriaBoostCornerRadius.Full,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(36.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painterResource(DesignR.drawable.ic_more_vert),
                                            contentDescription = "More actions for ${task.fileName}",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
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
                }
            }

            // Segmented 8-Part Pill Progress Track for active/paused transfers
            if (task.status == DownloadStatus.ACTIVE || (task.status == DownloadStatus.PAUSED && task.totalBytes > 0L)) {
                val partCount = task.connections.coerceIn(4, 8)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SegmentedPartsProgressBar(
                        progress = task.progress,
                        segmentCount = partCount,
                        barHeight = 10.dp,
                        gap = 4.dp,
                        indeterminate = task.status == DownloadStatus.ACTIVE && task.totalBytes <= 0L && !reducedMotion,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val pct = (task.progress * 100f).toInt().coerceIn(0, 100)
                        val activeParts = task.activeConnections.coerceAtLeast(if (task.status == DownloadStatus.ACTIVE) partCount else 0)
                        Text(
                            text = if (task.totalBytes > 0L) "$pct% · $activeParts parts" else "$activeParts parts",
                            style = AriaBoostMonoStyle.Sm,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val rightMeta = if (task.status == DownloadStatus.ACTIVE) {
                            val speed = DownloadUtils.formatSpeed(task.downloadSpeed, useBits)
                            val eta = if (task.totalBytes > 0L && task.downloadSpeed > 0L) {
                                " · ${DownloadUtils.formatEta(task.remainingBytes, task.downloadSpeed)} left"
                            } else {
                                ""
                            }
                            "$speed$eta"
                        } else {
                            "Paused · ${DownloadUtils.formatBytes(task.completedBytes)}"
                        }
                        Text(
                            text = rightMeta,
                            style = AriaBoostMonoStyle.Sm,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Completed Footer Row (100% · Category + Install APK / Open pill button)
            if (task.status == DownloadStatus.COMPLETE) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val catName = when (task.category) {
                        DownloadCategory.APPS -> "Programs"
                        else -> task.category.label
                    }
                    Text(
                        text = "100% · $catName",
                        style = AriaBoostMonoStyle.Sm,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        onClick = onOpenFile,
                        shape = AriaBoostCornerRadius.Full,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                painter = painterResource(
                                    if (isApk) DesignR.drawable.ic_install_mobile else DesignR.drawable.ic_file,
                                ),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = if (isApk) "Install APK" else "Open",
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}
