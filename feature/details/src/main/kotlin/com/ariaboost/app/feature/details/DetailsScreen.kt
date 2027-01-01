package com.ariaboost.app.feature.details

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.component.downloads.DownloadKind
import com.ariaboost.app.component.downloads.DownloadStatus
import com.ariaboost.app.component.downloads.DownloadTask
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.DownloadClassifiers
import com.ariaboost.app.common.ui.AriaBoostMonoFamily
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.LocalReducedMotion
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.common.ui.SpeedGraph
import com.ariaboost.app.component.engine.Aria2File
import com.ariaboost.app.component.engine.Aria2Peer
import com.ariaboost.app.component.engine.TorrentStatusSnapshot

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DetailsScreen(
    task: DownloadTask,
    files: List<Aria2File>,
    peers: List<Aria2Peer>,
    logs: List<String>,
    speedSamples: List<Long>,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onUpdateSpeedLimit: (Int) -> Unit,
    onApplyTorrentFiles: (Set<Int>) -> Unit,
    onRemove: (deleteFiles: Boolean) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    trackers: List<String> = emptyList(),
    torrentSnapshot: TorrentStatusSnapshot? = null,
    showPeerInfo: Boolean = false,
    defaultFolderView: Boolean = false,
    sequentialDefault: Boolean = false,
    firstLastPiecesDefault: Boolean = false,
    onUpdateTrackers: (String) -> Unit = {},
    onForceReannounce: () -> Unit = {},
    onForceRecheck: () -> Unit = {},
) {
    if (task.kind == DownloadKind.TORRENT || task.kind == DownloadKind.MAGNET) {
        TorrentDetailsScreen(
            task = task,
            files = files,
            peers = peers,
            trackers = trackers,
            snapshot = torrentSnapshot,
            speedSamples = speedSamples,
            showPeerInfo = showPeerInfo,
            defaultFolderView = defaultFolderView,
            sequentialDefault = sequentialDefault,
            firstLastPiecesDefault = firstLastPiecesDefault,
            showBackButton = showBackButton,
            onBack = onBack,
            onPause = onPause,
            onResume = onResume,
            onRetry = onRetry,
            onUpdateSpeedLimit = onUpdateSpeedLimit,
            onApplyTorrentFiles = onApplyTorrentFiles,
            onUpdateTrackers = onUpdateTrackers,
            onForceReannounce = onForceReannounce,
            onForceRecheck = onForceRecheck,
            onRemove = onRemove,
            onRefresh = onRefresh,
            modifier = modifier,
        )
        return
    }

    val tabs = listOf("Overview", "Files", "Peers", "Log")
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var confirmDeleteOpen by remember { mutableStateOf(false) }
    var alsoDeleteFiles by remember { mutableStateOf(false) }
    var speedLimitDialogOpen by remember { mutableStateOf(false) }
    val reducedMotion = LocalReducedMotion.current

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        task.fileName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(onClick = onBack) {
                            Icon(painterResource(DesignR.drawable.ic_arrow_back), contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(painterResource(DesignR.drawable.ic_retry), contentDescription = "Refresh details")
                    }
                    IconButton(onClick = { confirmDeleteOpen = true }) {
                        Icon(painterResource(DesignR.drawable.ic_delete), contentDescription = "Delete download")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = {
                            selectedTab = index
                            onRefresh()
                        },
                        text = { Text(title, maxLines = 1) },
                    )
                }
            }

            when (selectedTab) {
                0 -> OverviewTab(
                    task = task,
                    speedSamples = speedSamples,
                    reducedMotion = reducedMotion,
                    onPause = onPause,
                    onResume = onResume,
                    onRetry = onRetry,
                    onMoveUp = onMoveUp,
                    onMoveDown = onMoveDown,
                    onOpenSpeedLimit = { speedLimitDialogOpen = true },
                )
                1 -> FilesTab(
                    files = files,
                    isTorrent = task.kind == DownloadKind.TORRENT || task.kind == DownloadKind.MAGNET,
                    onApplySelection = onApplyTorrentFiles,
                )
                2 -> PeersTab(peers = peers)
                3 -> LogTab(logs = logs, onRefresh = onRefresh)
            }
        }
    }

    if (confirmDeleteOpen) {
        AlertDialog(
            onDismissRequest = { confirmDeleteOpen = false },
            title = { Text("Remove download?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                    Text("Remove \"${task.fileName}\" from your list.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = alsoDeleteFiles,
                            onCheckedChange = { alsoDeleteFiles = it },
                        )
                        Spacer(Modifier.width(AriaBoostSpacing.Sm))
                        Text("Also delete downloaded file from storage")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteOpen = false
                        onRemove(alsoDeleteFiles)
                    },
                ) {
                    Text(if (alsoDeleteFiles) "Delete file" else "Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteOpen = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (speedLimitDialogOpen) {
        var limitText by remember(task.maxSpeedBytesPerSec) {
            mutableStateOf(if (task.maxSpeedBytesPerSec > 0L) (task.maxSpeedBytesPerSec / 1024L).toString() else "")
        }
        AlertDialog(
            onDismissRequest = { speedLimitDialogOpen = false },
            title = { Text("Task speed limit") },
            text = {
                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it.filter(Char::isDigit) },
                    label = { Text("KB/s (0 or empty for unlimited)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        speedLimitDialogOpen = false
                        onUpdateSpeedLimit(limitText.toIntOrNull() ?: 0)
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { speedLimitDialogOpen = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OverviewTab(
    task: DownloadTask,
    speedSamples: List<Long>,
    reducedMotion: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onOpenSpeedLimit: () -> Unit,
) {
    val numericStyle = MaterialTheme.typography.bodyMedium.merge(
        TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum"),
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AriaBoostSpacing.Lg),
        verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Lg),
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(AriaBoostSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        task.status.name.lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleMediumEmphasized,
                    )
                    Text(
                        "${(task.progress * 100f).toInt()}%",
                        style = MaterialTheme.typography.titleMediumEmphasized.merge(
                            TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum"),
                        ),
                    )
                }

                if (task.status == DownloadStatus.ACTIVE && !reducedMotion) {
                    if (task.totalBytes > 0L) {
                        LinearWavyProgressIndicator(progress = { task.progress }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    LinearProgressIndicator(progress = { task.progress }, modifier = Modifier.fillMaxWidth())
                }

                Text(
                    "${DownloadUtils.formatBytes(task.completedBytes)} of ${if (task.totalBytes > 0L) DownloadUtils.formatBytes(task.totalBytes) else "Unknown"}",
                    style = numericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                    when (task.status) {
                        DownloadStatus.ACTIVE, DownloadStatus.QUEUED -> {
                            Button(onClick = onPause) { Text("Pause") }
                        }
                        DownloadStatus.PAUSED -> {
                            Button(onClick = onResume) { Text("Resume") }
                        }
                        DownloadStatus.ERROR -> {
                            Button(onClick = onRetry) { Text("Retry") }
                        }
                        else -> Unit
                    }
                    OutlinedButton(onClick = onOpenSpeedLimit) {
                        Text(
                            if (task.maxSpeedBytesPerSec > 0L) {
                                "Limit: ${task.maxSpeedBytesPerSec / 1024L} KB/s"
                            } else {
                                "Speed limit"
                            },
                        )
                    }
                }

                if (task.status == DownloadStatus.QUEUED || task.status == DownloadStatus.PAUSED) {
                    Row(horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                        FilledTonalButton(onClick = onMoveUp) { Text("Move up") }
                        FilledTonalButton(onClick = onMoveDown) { Text("Move down") }
                    }
                }
            }
        }

        if (!task.errorMessage.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    task.errorMessage!!,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(AriaBoostSpacing.Lg),
                )
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(AriaBoostSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                Text(
                    "Download speed (recent samples)",
                    style = MaterialTheme.typography.titleSmallEmphasized,
                )
                SpeedGraph(samples = speedSamples)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Now: ${DownloadUtils.formatSpeed(task.downloadSpeed)}", style = numericStyle)
                    Text("Peak: ${DownloadUtils.formatSpeed(speedSamples.maxOrNull() ?: task.downloadSpeed)}", style = numericStyle)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
            DetailRow("ETA", DownloadUtils.formatEta(task.remainingBytes, task.downloadSpeed))
            DetailRow("Connections", "${task.activeConnections} active / ${task.connections} max")
            if (task.kind == DownloadKind.TORRENT || task.kind == DownloadKind.MAGNET) {
                DetailRow("Seeders", task.seeders.toString())
                DetailRow("Uploaded", DownloadUtils.formatBytes(task.uploadedBytes))
                DetailRow("Upload speed", DownloadUtils.formatSpeed(task.uploadSpeed))
                task.infoHash?.let { DetailRow("Info hash", it) }
            }
            DetailRow("Category", task.category.label)
            DetailRow("Folder", task.safTreeUri ?: task.saveDir)
            if (task.url.isNotBlank()) {
                DetailRow("Source", task.url)
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.merge(
                TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum"),
            ),
        )
        Spacer(Modifier.height(AriaBoostSpacing.Xs))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FilesTab(
    files: List<Aria2File>,
    isTorrent: Boolean,
    onApplySelection: (Set<Int>) -> Unit,
) {
    if (files.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(AriaBoostSpacing.Xl), contentAlignment = Alignment.Center) {
            Text(
                if (isTorrent) {
                    "File list appears once metadata finishes loading."
                } else {
                    "No file breakdown available for this task."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    var selected by remember(files) {
        mutableStateOf(files.filter { it.isSelected }.map { it.indexInt }.toSet())
    }
    val selectedBytes = files.filter { it.indexInt in selected }.sumOf { it.lengthBytes }

    Column(modifier = Modifier.fillMaxSize()) {
        if (isTorrent) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${selected.size} of ${files.size} selected (${DownloadUtils.formatBytes(selectedBytes)})",
                    style = MaterialTheme.typography.labelLarge.merge(
                        TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum"),
                    ),
                )
                Button(
                    onClick = { onApplySelection(selected) },
                    enabled = selected.isNotEmpty(),
                ) {
                    Text("Apply")
                }
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(AriaBoostSpacing.Lg),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            itemsIndexed(files, key = { _, f -> f.index }) { index, file ->
                val checked = file.indexInt in selected
                val progress = if (file.lengthBytes > 0L) {
                    (file.completedBytes.toDouble() / file.lengthBytes.toDouble()).toFloat().coerceIn(0f, 1f)
                } else 0f
                SegmentedListItem(
                    selected = checked && isTorrent,
                    onClick = {
                        if (isTorrent) {
                            selected = if (checked) selected - file.indexInt else selected + file.indexInt
                        }
                    },
                    shapes = ListItemDefaults.segmentedShapes(index = index, count = files.size),
                    leadingContent = if (isTorrent) {
                        {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { next ->
                                    selected = if (next) selected + file.indexInt else selected - file.indexInt
                                },
                            )
                        }
                    } else null,
                    supportingContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs)) {
                            Text(
                                "${DownloadUtils.formatBytes(file.completedBytes)} / ${DownloadUtils.formatBytes(file.lengthBytes)}",
                                style = MaterialTheme.typography.labelSmall.merge(
                                    TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum"),
                                ),
                            )
                            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                        }
                    },
                ) {
                    Text(
                        file.path.substringAfterLast('/').ifBlank { "File #${file.index}" },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PeersTab(peers: List<Aria2Peer>) {
    if (peers.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(AriaBoostSpacing.Xl), contentAlignment = Alignment.Center) {
            Text(
                "No connected peers right now.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(AriaBoostSpacing.Lg),
    ) {
        items(peers, key = { "${it.ip}:${it.port}" }) { peer ->
            ListItem(
                supportingContent = {
                    Text(
                        "Down ${DownloadUtils.formatSpeed(peer.downloadSpeedBytesPerSec)}  Up ${DownloadUtils.formatSpeed(peer.uploadSpeedBytesPerSec)}",
                        style = MaterialTheme.typography.bodySmall.merge(
                            TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum"),
                        ),
                    )
                },
                trailingContent = {
                    if (peer.isSeeder) {
                        Text("Seeder", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                },
            ) {
                Text("${peer.ip}:${peer.port}")
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun LogTab(logs: List<String>, onRefresh: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Engine log (secrets redacted)", style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = onRefresh) { Text("Refresh") }
        }
        if (logs.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(AriaBoostSpacing.Xl), contentAlignment = Alignment.Center) {
                Text(
                    "No log entries yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LaunchedEffect(logs.size) { }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs),
            ) {
                items(logs) { line ->
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = AriaBoostMonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
