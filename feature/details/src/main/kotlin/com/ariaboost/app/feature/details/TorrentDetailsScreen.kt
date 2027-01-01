package com.ariaboost.app.feature.details

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostMonoFamily
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.LocalReducedMotion
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.common.ui.SpeedGraph
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.DownloadStatus
import com.ariaboost.app.component.downloads.DownloadTask
import com.ariaboost.app.component.engine.Aria2File
import com.ariaboost.app.component.engine.Aria2Peer
import com.ariaboost.app.component.engine.TorrentMetadataHelper
import com.ariaboost.app.component.engine.TorrentStatusSnapshot
import com.ariaboost.app.component.engine.TrackerManager
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TorrentDetailsScreen(
    task: DownloadTask,
    files: List<Aria2File>,
    peers: List<Aria2Peer>,
    trackers: List<String>,
    snapshot: TorrentStatusSnapshot?,
    speedSamples: List<Long>,
    showPeerInfo: Boolean,
    defaultFolderView: Boolean,
    sequentialDefault: Boolean,
    firstLastPiecesDefault: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onUpdateSpeedLimit: (Int) -> Unit,
    onApplyTorrentFiles: (Set<Int>) -> Unit,
    onUpdateTrackers: (String) -> Unit,
    onForceReannounce: () -> Unit,
    onForceRecheck: () -> Unit,
    onRemove: (deleteFiles: Boolean) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val tabs = listOf("Status", "Files", "Trackers", "Peers", "Details")
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var sortMode by rememberSaveable { mutableStateOf(TorrentFileSortMode.DEFAULT) }
    var menuOpen by remember { mutableStateOf(false) }
    var editTrackersOpen by remember { mutableStateOf(false) }
    var confirmDeleteOpen by remember { mutableStateOf(false) }
    var alsoDeleteFiles by remember { mutableStateOf(false) }
    var speedLimitDialogOpen by remember { mutableStateOf(false) }
    val reducedMotion = LocalReducedMotion.current

    val infoHash = snapshot?.infoHash?.takeIf { it.isNotBlank() } ?: task.infoHash
    val magnetLink = remember(infoHash, task.url, task.fileName, trackers) {
        when {
            task.url.startsWith("magnet:", ignoreCase = true) -> task.url
            !infoHash.isNullOrBlank() -> TorrentMetadataHelper.buildMagnetUri(infoHash, task.fileName, trackers)
            else -> ""
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(task.fileName, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                        Icon(painterResource(DesignR.drawable.ic_retry), contentDescription = "Refresh torrent details")
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(painterResource(DesignR.drawable.ic_more_vert), contentDescription = "More actions")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (task.status == DownloadStatus.ACTIVE || task.status == DownloadStatus.QUEUED) {
                                DropdownMenuItem(
                                    text = { Text("Pause") },
                                    onClick = { menuOpen = false; onPause() },
                                )
                            } else {
                                DropdownMenuItem(
                                    text = { Text("Resume") },
                                    onClick = { menuOpen = false; onResume() },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Force reannounce") },
                                onClick = { menuOpen = false; onForceReannounce() },
                            )
                            DropdownMenuItem(
                                text = { Text("Force recheck") },
                                onClick = { menuOpen = false; onForceRecheck() },
                            )
                            DropdownMenuItem(
                                text = { Text("Edit trackers") },
                                onClick = { menuOpen = false; editTrackersOpen = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Speed limit") },
                                onClick = { menuOpen = false; speedLimitDialogOpen = true },
                            )
                            if (!infoHash.isNullOrBlank()) {
                                DropdownMenuItem(
                                    text = { Text("Copy hash") },
                                    onClick = {
                                        menuOpen = false
                                        copyToClipboard(context, "Torrent hash", infoHash)
                                    },
                                )
                            }
                            if (magnetLink.isNotBlank()) {
                                DropdownMenuItem(
                                    text = { Text("Copy magnet link") },
                                    onClick = {
                                        menuOpen = false
                                        copyToClipboard(context, "Magnet link", magnetLink)
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Remove torrent") },
                                onClick = { menuOpen = false; confirmDeleteOpen = true },
                            )
                        }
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
            PrimaryScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = AriaBoostSpacing.Sm) {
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
                0 -> TorrentStatusTab(
                    task = task,
                    snapshot = snapshot,
                    speedSamples = speedSamples,
                    reducedMotion = reducedMotion,
                    onPause = onPause,
                    onResume = onResume,
                    onRetry = onRetry,
                    onOpenSpeedLimit = { speedLimitDialogOpen = true },
                )
                1 -> TorrentFilesTab(
                    files = files,
                    defaultFolderView = defaultFolderView,
                    sequentialDefault = sequentialDefault,
                    firstLastPiecesDefault = firstLastPiecesDefault,
                    sortMode = sortMode,
                    onChangeSortMode = { sortMode = it },
                    onApplySelection = onApplyTorrentFiles,
                )
                2 -> TorrentTrackersTab(
                    trackers = trackers,
                    onEditTrackers = { editTrackersOpen = true },
                    onForceReannounce = onForceReannounce,
                )
                3 -> TorrentPeersTab(
                    peers = peers,
                    showPeerInfo = showPeerInfo,
                )
                4 -> TorrentInfoDetailsTab(
                    task = task,
                    files = files,
                    snapshot = snapshot,
                    infoHash = infoHash,
                    magnetLink = magnetLink,
                    onCopy = { label, value -> copyToClipboard(context, label, value) },
                )
            }
        }
    }

    if (editTrackersOpen) {
        var trackerText by remember(trackers) { mutableStateOf(TrackerManager.formatTrackers(trackers)) }
        AlertDialog(
            onDismissRequest = { editTrackersOpen = false },
            title = { Text("Edit trackers") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                    Text(
                        "One tracker URL per line (udp, http, https, ws, wss). Invalid lines are skipped.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = trackerText,
                        onValueChange = { trackerText = it },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        editTrackersOpen = false
                        onUpdateTrackers(trackerText)
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editTrackersOpen = false }) { Text("Cancel") }
            },
        )
    }

    if (speedLimitDialogOpen) {
        var limitText by remember(task.maxSpeedBytesPerSec) {
            mutableStateOf(if (task.maxSpeedBytesPerSec > 0L) (task.maxSpeedBytesPerSec / 1024L).toString() else "")
        }
        AlertDialog(
            onDismissRequest = { speedLimitDialogOpen = false },
            title = { Text("Torrent speed limit") },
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
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { speedLimitDialogOpen = false }) { Text("Cancel") }
            },
        )
    }

    if (confirmDeleteOpen) {
        AlertDialog(
            onDismissRequest = { confirmDeleteOpen = false },
            title = { Text("Remove torrent?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                    Text("Remove \"${task.fileName}\" from your queue.")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoDeleteFiles, onCheckedChange = { alsoDeleteFiles = it })
                        Spacer(Modifier.width(AriaBoostSpacing.Sm))
                        Text("Also delete downloaded files from storage")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteOpen = false
                        onRemove(alsoDeleteFiles)
                    },
                ) { Text(if (alsoDeleteFiles) "Delete files" else "Remove") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteOpen = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TorrentStatusTab(
    task: DownloadTask,
    snapshot: TorrentStatusSnapshot?,
    speedSamples: List<Long>,
    reducedMotion: Boolean,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onOpenSpeedLimit: () -> Unit,
) {
    val numericStyle = MaterialTheme.typography.bodyMedium.merge(TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum"))
    val downloaded = snapshot?.downloadedBytes ?: task.completedBytes
    val uploaded = snapshot?.uploadedBytes ?: task.uploadedBytes
    val shareRatio = if (downloaded > 0L) uploaded.toDouble() / downloaded.toDouble() else 0.0
    val peersCount = snapshot?.activeConnections ?: task.activeConnections
    val seedersCount = snapshot?.seeders ?: task.seeders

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
                        style = MaterialTheme.typography.titleMediumEmphasized.merge(TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum")),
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
                    "${DownloadUtils.formatBytes(downloaded)} of ${if (task.totalBytes > 0L) DownloadUtils.formatBytes(task.totalBytes) else "Unknown"}",
                    style = numericStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                    when (task.status) {
                        DownloadStatus.ACTIVE, DownloadStatus.QUEUED -> Button(onClick = onPause) { Text("Pause") }
                        DownloadStatus.PAUSED -> Button(onClick = onResume) { Text("Resume") }
                        DownloadStatus.ERROR -> Button(onClick = onRetry) { Text("Retry") }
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
                Text("Download speed", style = MaterialTheme.typography.titleSmallEmphasized)
                SpeedGraph(samples = speedSamples)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Down: ${DownloadUtils.formatSpeed(task.downloadSpeed)}", style = numericStyle)
                    Text("Up: ${DownloadUtils.formatSpeed(task.uploadSpeed)}", style = numericStyle)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
            TorrentDetailRow("Downloaded", DownloadUtils.formatBytes(downloaded))
            TorrentDetailRow("Uploaded", DownloadUtils.formatBytes(uploaded))
            TorrentDetailRow("Share ratio", "%.2f".format(shareRatio))
            TorrentDetailRow("ETA", DownloadUtils.formatEta(task.remainingBytes, task.downloadSpeed))
            TorrentDetailRow("Peers", peersCount.toString())
            TorrentDetailRow("Seeders", seedersCount.toString())
            if (snapshot != null && snapshot.numPieces > 0) {
                TorrentDetailRow(
                    "Pieces",
                    "${snapshot.numPieces} (${DownloadUtils.formatBytes(snapshot.pieceLengthBytes)} each)",
                )
            }
            if (snapshot != null && snapshot.verifiedBytes > 0L) {
                TorrentDetailRow("Verified", DownloadUtils.formatBytes(snapshot.verifiedBytes))
            }
        }
    }
}

@Composable
private fun TorrentTrackersTab(
    trackers: List<String>,
    onEditTrackers: () -> Unit,
    onForceReannounce: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${trackers.size} trackers", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                TextButton(onClick = onForceReannounce) { Text("Reannounce") }
                Button(onClick = onEditTrackers) { Text("Edit") }
            }
        }
        if (trackers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(AriaBoostSpacing.Xl),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "No trackers reported yet. Add trackers with Edit or wait for DHT/PeX.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
            ) {
                items(trackers, key = { it }) { tracker ->
                    ListItem(
                        supportingContent = { Text("Configured", style = MaterialTheme.typography.labelSmall) },
                    ) {
                        Text(tracker, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun TorrentPeersTab(
    peers: List<Aria2Peer>,
    showPeerInfo: Boolean,
) {
    if (!showPeerInfo) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(AriaBoostSpacing.Xl),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "Peer list is disabled in Torrent Settings to reduce memory and CPU usage on low-end devices.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    if (peers.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(AriaBoostSpacing.Xl),
            contentAlignment = Alignment.Center,
        ) {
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
                        style = MaterialTheme.typography.bodySmall.merge(TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum")),
                    )
                },
                trailingContent = {
                    if (peer.isSeeder) {
                        Text(
                            "Seeder",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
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
private fun TorrentInfoDetailsTab(
    task: DownloadTask,
    files: List<Aria2File>,
    snapshot: TorrentStatusSnapshot?,
    infoHash: String?,
    magnetLink: String,
    onCopy: (label: String, value: String) -> Unit,
) {
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    val addedLabel = remember(task.createdAt) { dateFormat.format(Date(task.createdAt)) }
    val completedLabel = remember(task.completedAt) {
        task.completedAt?.let { dateFormat.format(Date(it)) } ?: "Not completed"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AriaBoostSpacing.Lg),
        verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
    ) {
        TorrentDetailRow("Name", task.fileName)
        if (!infoHash.isNullOrBlank()) {
            TorrentDetailRow("Info hash", infoHash)
        }
        if (magnetLink.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                if (!infoHash.isNullOrBlank()) {
                    OutlinedButton(onClick = { onCopy("Torrent hash", infoHash) }) {
                        Text("Copy hash")
                    }
                }
                OutlinedButton(onClick = { onCopy("Magnet link", magnetLink) }) {
                    Text("Copy magnet")
                }
            }
        }
        if (!snapshot?.comment.isNullOrBlank()) {
            TorrentDetailRow("Comment", snapshot!!.comment!!)
        }
        TorrentDetailRow("Date added", addedLabel)
        TorrentDetailRow("Date completed", completedLabel)
        TorrentDetailRow("Files", files.size.toString())
        TorrentDetailRow(
            "Total size",
            if (task.totalBytes > 0L) DownloadUtils.formatBytes(task.totalBytes) else "Unknown",
        )
        TorrentDetailRow("Storage path", task.safTreeUri ?: task.saveDir)
        TorrentDetailRow(
            "Speed limit",
            if (task.maxSpeedBytesPerSec > 0L) "${task.maxSpeedBytesPerSec / 1024L} KB/s" else "Unlimited",
        )
    }
}

@Composable
private fun TorrentDetailRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.merge(TextStyle(fontFamily = AriaBoostMonoFamily, fontFeatureSettings = "tnum")),
        )
        Spacer(Modifier.height(AriaBoostSpacing.Xs))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}
