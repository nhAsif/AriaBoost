package com.ariaboost.app.feature.details

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostMonoFamily
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.engine.Aria2File

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TorrentFilesTab(
    files: List<Aria2File>,
    defaultFolderView: Boolean,
    sequentialDefault: Boolean,
    firstLastPiecesDefault: Boolean,
    sortMode: TorrentFileSortMode,
    onChangeSortMode: (TorrentFileSortMode) -> Unit,
    onApplySelection: (Set<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (files.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(AriaBoostSpacing.Xl),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "File list appears once torrent metadata finishes loading.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val initialSelected = remember(files) {
        files.filter { it.isSelected }.map { it.indexInt }.toSet()
    }
    var selected by remember(files) { mutableStateOf(initialSelected) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var folderView by rememberSaveable { mutableStateOf(defaultFolderView) }
    var sequential by rememberSaveable { mutableStateOf(sequentialDefault) }
    var firstLast by rememberSaveable { mutableStateOf(firstLastPiecesDefault) }
    var sortMenuOpen by remember { mutableStateOf(false) }

    val allFolders = remember(files) { TorrentTreeBuilder.collectAllFolderPaths(files) }
    var expandedFolders by remember(files) { mutableStateOf(allFolders) }

    val filtered = remember(files, searchQuery) {
        TorrentTreeBuilder.filterFiles(files, searchQuery)
    }
    val sortedFlat = remember(filtered, sortMode) {
        TorrentTreeBuilder.sortFiles(filtered, sortMode)
    }
    val treeEntries = remember(filtered, expandedFolders, sortMode) {
        TorrentTreeBuilder.buildVisibleEntries(filtered, expandedFolders, sortMode)
    }

    val selectedBytes = remember(files, selected) {
        files.filter { it.indexInt in selected }.sumOf { it.lengthBytes }
    }
    val allSelected = files.isNotEmpty() && selected.size == files.size
    val hasPendingChanges = selected != initialSelected

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
            verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search files") },
                leadingIcon = {
                    Icon(painterResource(DesignR.drawable.ic_search), contentDescription = null)
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(painterResource(DesignR.drawable.ic_close), contentDescription = "Clear search")
                        }
                    }
                } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilterChip(
                    selected = folderView,
                    onClick = { folderView = !folderView },
                    label = { Text("Folders") },
                    leadingIcon = {
                        Icon(
                            painterResource(if (folderView) DesignR.drawable.ic_folder else DesignR.drawable.ic_file),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                )
                FilterChip(
                    selected = allSelected,
                    onClick = {
                        selected = if (allSelected) emptySet() else files.map { it.indexInt }.toSet()
                    },
                    label = { Text(if (allSelected) "Deselect all" else "Select all") },
                )
                Spacer(Modifier.weight(1f))
                Box {
                    IconButton(onClick = { sortMenuOpen = true }) {
                        Icon(painterResource(DesignR.drawable.ic_sort), contentDescription = "Sort files")
                    }
                    DropdownMenu(
                        expanded = sortMenuOpen,
                        onDismissRequest = { sortMenuOpen = false },
                    ) {
                        TorrentFileSortMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(if (mode == sortMode) "${mode.label} (active)" else mode.label) },
                                onClick = {
                                    sortMenuOpen = false
                                    onChangeSortMode(mode)
                                },
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "${selected.size} of ${files.size} selected (${DownloadUtils.formatBytes(selectedBytes)})",
                        style = MaterialTheme.typography.labelLarge.merge(TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum")),
                    )
                    Text(
                        "Updates apply live without pausing the torrent.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs)) {
                    if (hasPendingChanges) {
                        TextButton(onClick = { selected = initialSelected }) {
                            Text("Reset")
                        }
                    }
                    Button(
                        onClick = { onApplySelection(selected) },
                        enabled = selected.isNotEmpty(),
                    ) {
                        Text("Apply")
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(AriaBoostSpacing.Xl),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "No files match \"$searchQuery\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                if (folderView) {
                    itemsIndexed(treeEntries, key = { _, e -> e.key }) { index, entry ->
                        when (entry) {
                            is TorrentTreeEntry.Folder -> {
                                val folderPath = entry.key.removePrefix("d:")
                                val allInFolderSelected = entry.fileIndices.isNotEmpty() &&
                                    entry.fileIndices.all { it in selected }
                                val progress = if (entry.totalBytes > 0L) {
                                    (entry.completedBytes.toDouble() / entry.totalBytes.toDouble())
                                        .toFloat().coerceIn(0f, 1f)
                                } else 0f
                                SegmentedListItem(
                                    selected = allInFolderSelected,
                                    onClick = {
                                        expandedFolders = if (entry.expanded) {
                                            expandedFolders - folderPath
                                        } else {
                                            expandedFolders + folderPath
                                        }
                                    },
                                    shapes = ListItemDefaults.segmentedShapes(index = index, count = treeEntries.size),
                                    leadingContent = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (entry.depth > 0) {
                                                Spacer(Modifier.width((entry.depth * 14).dp))
                                            }
                                            Checkbox(
                                                checked = allInFolderSelected,
                                                onCheckedChange = { checked ->
                                                    selected = if (checked) {
                                                        selected + entry.fileIndices
                                                    } else {
                                                        selected - entry.fileIndices
                                                    }
                                                },
                                            )
                                            Icon(
                                                painterResource(DesignR.drawable.ic_folder),
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    },
                                    trailingContent = {
                                        Icon(
                                            painterResource(
                                                if (entry.expanded) DesignR.drawable.ic_arrow_up else DesignR.drawable.ic_arrow_down,
                                            ),
                                            contentDescription = if (entry.expanded) "Collapse folder" else "Expand folder",
                                        )
                                    },
                                    supportingContent = {
                                        Text(
                                            "${entry.fileIndices.size} files (${DownloadUtils.formatBytes(entry.completedBytes)} / ${DownloadUtils.formatBytes(entry.totalBytes)})  ${(progress * 100f).toInt()}%",
                                            style = MaterialTheme.typography.labelSmall.merge(TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum")),
                                        )
                                    },
                                ) {
                                    Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            is TorrentTreeEntry.FileLeaf -> {
                                val file = entry.file
                                val checked = file.indexInt in selected
                                val progress = TorrentTreeBuilder.fileProgress(file)
                                SegmentedListItem(
                                    selected = checked,
                                    onClick = {
                                        selected = if (checked) selected - file.indexInt else selected + file.indexInt
                                    },
                                    shapes = ListItemDefaults.segmentedShapes(index = index, count = treeEntries.size),
                                    leadingContent = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (entry.depth > 0) {
                                                Spacer(Modifier.width((entry.depth * 14).dp))
                                            }
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = { next ->
                                                    selected = if (next) selected + file.indexInt else selected - file.indexInt
                                                },
                                            )
                                        }
                                    },
                                    supportingContent = {
                                        Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs)) {
                                            Text(
                                                "${DownloadUtils.formatBytes(file.completedBytes)} / ${DownloadUtils.formatBytes(file.lengthBytes)}",
                                                style = MaterialTheme.typography.labelSmall.merge(TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum")),
                                            )
                                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                                        }
                                    },
                                ) {
                                    Text(entry.name, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                } else {
                    itemsIndexed(sortedFlat, key = { _, f -> f.index }) { index, file ->
                        val checked = file.indexInt in selected
                        val progress = TorrentTreeBuilder.fileProgress(file)
                        SegmentedListItem(
                            selected = checked,
                            onClick = {
                                selected = if (checked) selected - file.indexInt else selected + file.indexInt
                            },
                            shapes = ListItemDefaults.segmentedShapes(index = index, count = sortedFlat.size),
                            leadingContent = {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { next ->
                                        selected = if (next) selected + file.indexInt else selected - file.indexInt
                                    },
                                )
                            },
                            supportingContent = {
                                Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs)) {
                                    Text(
                                        "${DownloadUtils.formatBytes(file.completedBytes)} / ${DownloadUtils.formatBytes(file.lengthBytes)}",
                                        style = MaterialTheme.typography.labelSmall.merge(TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum")),
                                    )
                                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                                }
                            },
                        ) {
                            Text(
                                TorrentTreeBuilder.displayName(file),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Sequential", style = MaterialTheme.typography.labelMedium)
                Switch(checked = sequential, onCheckedChange = { sequential = it })
            }
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("First & last", style = MaterialTheme.typography.labelMedium)
                Switch(checked = firstLast, onCheckedChange = { firstLast = it })
            }
        }
        Text(
            "Piece-order hints apply when supported by backend; aria2c does not guarantee strict first/last piece order.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
        )
    }
}
