package com.ariaboost.app.feature.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.component.engine.IpFilterParser
import com.ariaboost.app.component.engine.TrackerManager
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.TorrentEncryptionLevel
import com.ariaboost.app.component.settings.TorrentEncryptionMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val HASH_PIECE_SIZE_OPTIONS = listOf(
    0 to "Off",
    262_144 to "256 KB",
    524_288 to "512 KB",
    1_048_576 to "1 MB",
    2_097_152 to "2 MB",
    4_194_304 to "4 MB",
    8_388_608 to "8 MB",
    16_777_216 to "16 MB",
)

private val MERGE_BUFFER_SIZE_OPTIONS = listOf(
    0 to "Off",
    65_536 to "64 KB",
    131_072 to "128 KB",
    262_144 to "256 KB",
    524_288 to "512 KB",
    1_048_576 to "1 MB",
    2_097_152 to "2 MB",
    4_194_304 to "4 MB",
)

private data class TorrentTextDialogState(
    val title: String,
    val label: String,
    val initial: String,
    val singleLine: Boolean = true,
    val isNumber: Boolean = false,
    val onConfirm: (String) -> Unit,
)

private data class TorrentChoiceDialogState(
    val title: String,
    val options: List<Pair<Int, String>>,
    val selectedValue: Int,
    val onSelect: (Int) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TorrentSettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    var textDialog by remember { mutableStateOf<TorrentTextDialogState?>(null) }
    var choiceDialog by remember { mutableStateOf<TorrentChoiceDialogState?>(null) }
    var fetchingTrackers by remember { mutableStateOf(false) }
    var trackerFetchStatus by remember { mutableStateOf<String?>(null) }
    var ipFilterStatus by remember { mutableStateOf<String?>(null) }

    val ipFilterLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val status = withContext(Dispatchers.IO) {
                runCatching {
                    val content = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        ?: error("Could not read selected file")
                    val result = IpFilterParser.parse(content)
                    if (result.rules.isEmpty()) {
                        "No valid .dat/.p2p rules found (${result.skippedLines} lines skipped)."
                    } else {
                        onUpdateSettings {
                            it.copy(
                                torrentIpFilterEnabled = true,
                                torrentIpFilterPath = uri.toString(),
                            )
                        }
                        "Loaded ${result.rules.size} rules (${result.skippedLines} skipped)."
                    }
                }.getOrElse { err ->
                    "Failed to parse IP filter: ${err.message ?: "unknown error"}"
                }
            }
            ipFilterStatus = status
            Toast.makeText(context, status, Toast.LENGTH_LONG).show()
        }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("BitTorrent settings") },
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(DesignR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(innerPadding)
                .padding(bottom = AriaBoostSpacing.Xxl),
        ) {
            TorrentSectionTitle("General")
            TorrentSwitchRow(
                title = "Disable BitTorrent support",
                summary = "Hide torrent actions and ignore magnet/.torrent links",
                checked = settings.torrentDisabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentDisabled = v) } },
            )
            ListItem(
                onClick = {
                    textDialog = TorrentTextDialogState(
                        title = "Torrent client name",
                        label = "Peer agent",
                        initial = settings.torrentClientName,
                    ) { v -> onUpdateSettings { it.copy(torrentClientName = v.trim()) } }
                },
                supportingContent = {
                    Text(settings.torrentClientName.ifBlank { "Engine default (aria2)" })
                },
            ) { Text("Client name") }
            TorrentSwitchRow(
                title = "Use random port",
                summary = "Uses aria2 port range 6881-6999",
                checked = settings.torrentRandomPort,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentRandomPort = v) } },
            )
            if (!settings.torrentRandomPort) {
                ListItem(
                    onClick = {
                        textDialog = TorrentTextDialogState(
                            title = "Listen port",
                            label = "Port (1024-65535)",
                            initial = settings.torrentListenPort.toString(),
                            isNumber = true,
                        ) { v ->
                            val port = v.toIntOrNull()?.coerceIn(1024, 65535) ?: 6881
                            onUpdateSettings { it.copy(torrentListenPort = port) }
                        }
                    },
                    supportingContent = { Text(settings.torrentListenPort.toString()) },
                ) { Text("Custom listen port") }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            TorrentSectionTitle("Discovery & Connectivity")
            TorrentSwitchRow(
                title = "DHT",
                summary = "Distributed Hash Table for trackerless peer discovery",
                checked = settings.torrentDhtEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentDhtEnabled = v) } },
            )
            TorrentSwitchRow(
                title = "LSD (Local Service Discovery)",
                summary = "Find peers on the same local Wi-Fi network",
                checked = settings.torrentLsdEnabled,
                onCheckedChange = { v ->
                    onUpdateSettings { it.copy(torrentLsdEnabled = v, allowLocalPeerDiscovery = v) }
                },
            )
            TorrentSwitchRow(
                title = "PeX (Peer Exchange)",
                summary = "Exchange peer lists with connected peers",
                checked = settings.torrentPexEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentPexEnabled = v) } },
            )
            TorrentSwitchRow(
                title = "uTP transport",
                summary = "Stored for compatibility; aria2c uses TCP peer transport",
                checked = settings.torrentUtpEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentUtpEnabled = v) } },
            )
            TorrentSwitchRow(
                title = "UPnP port mapping",
                summary = "Stored preference; router forwarding depends on network",
                checked = settings.torrentUpnpEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentUpnpEnabled = v) } },
            )
            TorrentSwitchRow(
                title = "NAT-PMP port mapping",
                summary = "Stored preference; router forwarding depends on network",
                checked = settings.torrentNatPmpEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentNatPmpEnabled = v) } },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            TorrentSectionTitle("Trackers")
            TorrentSwitchRow(
                title = "Always contact all trackers",
                summary = "Announce to all trackers in a torrent",
                checked = settings.torrentContactAllTrackers,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentContactAllTrackers = v) } },
            )
            ListItem(
                onClick = {
                    textDialog = TorrentTextDialogState(
                        title = "Default trackers",
                        label = "One URL per line",
                        initial = settings.torrentDefaultTrackers,
                        singleLine = false,
                    ) { v ->
                        val cleaned = TrackerManager.formatTrackers(TrackerManager.parseTrackerList(v))
                        onUpdateSettings { it.copy(torrentDefaultTrackers = cleaned) }
                    }
                },
                supportingContent = {
                    val count = remember(settings.torrentDefaultTrackers) {
                        TrackerManager.parseTrackerList(settings.torrentDefaultTrackers).size
                    }
                    Text(if (count == 0) "None configured" else "$count trackers saved")
                },
            ) { Text("Default trackers") }
            ListItem(
                onClick = {
                    textDialog = TorrentTextDialogState(
                        title = "Tracker list URL",
                        label = "https://.../trackers.txt",
                        initial = settings.torrentTrackerListUrl,
                    ) { v -> onUpdateSettings { it.copy(torrentTrackerListUrl = v.trim()) } }
                },
                supportingContent = {
                    Text(settings.torrentTrackerListUrl.ifBlank { "Set a plain-text tracker list URL" })
                },
            ) { Text("Tracker list URL") }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                OutlinedButton(
                    enabled = !fetchingTrackers && settings.torrentTrackerListUrl.isNotBlank(),
                    onClick = {
                        fetchingTrackers = true
                        trackerFetchStatus = null
                        scope.launch {
                            val result = TrackerManager.fetchTrackerList(settings.torrentTrackerListUrl)
                            fetchingTrackers = false
                            result.onSuccess { fetched ->
                                val existing = TrackerManager.parseTrackerList(settings.torrentDefaultTrackers)
                                val merged = TrackerManager.mergeTrackers(existing, fetched)
                                onUpdateSettings {
                                    it.copy(torrentDefaultTrackers = TrackerManager.formatTrackers(merged))
                                }
                                trackerFetchStatus = "Fetched ${fetched.size} valid trackers (${merged.size} total saved)."
                            }.onFailure { err ->
                                trackerFetchStatus = "Fetch failed: ${err.message ?: "unknown error"}"
                            }
                        }
                    },
                ) {
                    if (fetchingTrackers) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.padding(end = AriaBoostSpacing.Sm),
                        )
                    }
                    Text("Fetch trackers now")
                }
            }
            if (!trackerFetchStatus.isNullOrBlank()) {
                Text(
                    trackerFetchStatus!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
                )
            }
            TorrentSwitchRow(
                title = "Validate HTTPS tracker certificates",
                summary = "Require valid TLS certificates for HTTPS trackers",
                checked = settings.torrentValidateHttpsTrackers,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentValidateHttpsTrackers = v) } },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            TorrentSectionTitle("Behavior & UI")
            TorrentSwitchRow(
                title = "Fetch magnet metadata first",
                summary = "Resolve torrent files before downloading payload",
                checked = settings.torrentFetchMagnetMetadata,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentFetchMagnetMetadata = v) } },
            )
            TorrentSwitchRow(
                title = "Add trackers to duplicate torrents",
                summary = "Merge new trackers into existing task with same info-hash",
                checked = settings.torrentAddTrackersToDuplicate,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentAddTrackersToDuplicate = v) } },
            )
            TorrentSwitchRow(
                title = "Auto-save .torrent files",
                summary = "Keep a local copy of added .torrent metadata files",
                checked = settings.torrentAutoSaveTorrentFile,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentAutoSaveTorrentFile = v) } },
            )
            if (settings.torrentAutoSaveTorrentFile) {
                ListItem(
                    onClick = {
                        textDialog = TorrentTextDialogState(
                            title = ".torrent save folder",
                            label = "Directory path",
                            initial = settings.torrentAutoSaveTorrentDir.orEmpty(),
                        ) { v ->
                            onUpdateSettings {
                                it.copy(torrentAutoSaveTorrentDir = v.trim().ifBlank { null })
                            }
                        }
                    },
                    supportingContent = {
                        Text(settings.torrentAutoSaveTorrentDir ?: "Default (Downloads/AriaBoost/Torrents)")
                    },
                ) { Text("Save folder path") }
            }
            TorrentSwitchRow(
                title = "Folder view by default",
                summary = "Open torrent Files tab in folder tree mode",
                checked = settings.torrentDefaultFolderView,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentDefaultFolderView = v) } },
            )
            TorrentSwitchRow(
                title = "Show live peer info",
                summary = "Enable Peers tab (off by default for low-end stability)",
                checked = settings.torrentShowPeerInfo,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentShowPeerInfo = v) } },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            TorrentSectionTitle("Encryption & IP Filter")
            ListItem(
                onClick = {
                    choiceDialog = TorrentChoiceDialogState(
                        title = "Incoming encryption",
                        options = TorrentEncryptionMode.entries.map { it.code to it.label },
                        selectedValue = settings.torrentEncryptIncoming.code,
                    ) { code ->
                        onUpdateSettings {
                            it.copy(torrentEncryptIncoming = TorrentEncryptionMode.fromCode(code))
                        }
                    }
                },
                supportingContent = { Text(settings.torrentEncryptIncoming.label) },
            ) { Text("Incoming connections") }
            ListItem(
                onClick = {
                    choiceDialog = TorrentChoiceDialogState(
                        title = "Outgoing encryption",
                        options = TorrentEncryptionMode.entries.map { it.code to it.label },
                        selectedValue = settings.torrentEncryptOutgoing.code,
                    ) { code ->
                        onUpdateSettings {
                            it.copy(torrentEncryptOutgoing = TorrentEncryptionMode.fromCode(code))
                        }
                    }
                },
                supportingContent = { Text(settings.torrentEncryptOutgoing.label) },
            ) { Text("Outgoing connections") }
            ListItem(
                onClick = {
                    choiceDialog = TorrentChoiceDialogState(
                        title = "Encryption level",
                        options = TorrentEncryptionLevel.entries.map { it.code to it.label },
                        selectedValue = settings.torrentEncryptLevel.code,
                    ) { code ->
                        onUpdateSettings {
                            it.copy(torrentEncryptLevel = TorrentEncryptionLevel.fromCode(code))
                        }
                    }
                },
                supportingContent = { Text(settings.torrentEncryptLevel.label) },
            ) { Text("Encryption level") }
            TorrentSwitchRow(
                title = "Enable IP filtering",
                summary = "Validate .dat or .p2p blocklist files",
                checked = settings.torrentIpFilterEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentIpFilterEnabled = v) } },
            )
            ListItem(
                onClick = { ipFilterLauncher.launch(arrayOf("text/plain", "application/octet-stream", "*/*")) },
                supportingContent = {
                    Text(
                        ipFilterStatus
                            ?: settings.torrentIpFilterPath?.substringAfterLast('/')
                            ?: "Tap to import a .dat or .p2p file",
                    )
                },
            ) { Text("IP filter file") }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            TorrentSectionTitle("Download Strategy & Performance")
            TorrentSwitchRow(
                title = "Sequential download default",
                summary = "Prefer sequential order for media streaming",
                checked = settings.torrentSequentialDefault,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentSequentialDefault = v) } },
            )
            TorrentSwitchRow(
                title = "First and last pieces first",
                summary = "Prioritize header/footer pieces for quick previews",
                checked = settings.torrentFirstLastPiecesDefault,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentFirstLastPiecesDefault = v) } },
            )
            TorrentSwitchRow(
                title = "Seed finished torrents",
                summary = "May use battery and background data; Android Doze can pause seeding",
                checked = settings.torrentSeedFinished,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentSeedFinished = v) } },
            )
            ListItem(
                onClick = {
                    textDialog = TorrentTextDialogState(
                        title = "Max connections",
                        label = "Count (1-5000)",
                        initial = settings.torrentMaxConnections.toString(),
                        isNumber = true,
                    ) { v ->
                        val count = v.toIntOrNull()?.coerceIn(1, 5000) ?: 500
                        onUpdateSettings { it.copy(torrentMaxConnections = count) }
                    }
                },
                supportingContent = { Text(settings.torrentMaxConnections.toString()) },
            ) { Text("Maximum connections") }
            ListItem(
                onClick = {
                    textDialog = TorrentTextDialogState(
                        title = "Max peers per torrent",
                        label = "Count (1-5000)",
                        initial = settings.torrentMaxPeers.toString(),
                        isNumber = true,
                    ) { v ->
                        val count = v.toIntOrNull()?.coerceIn(1, 5000) ?: 500
                        onUpdateSettings { it.copy(torrentMaxPeers = count) }
                    }
                },
                supportingContent = { Text(settings.torrentMaxPeers.toString()) },
            ) { Text("Maximum peers") }
            TorrentSwitchRow(
                title = "Separate disk thread",
                summary = "Decouple disk writes from network loop where supported",
                checked = settings.torrentSeparateDiskThread,
                onCheckedChange = { v -> onUpdateSettings { it.copy(torrentSeparateDiskThread = v) } },
            )
            ListItem(
                onClick = {
                    choiceDialog = TorrentChoiceDialogState(
                        title = "Verify pieces from memory",
                        options = HASH_PIECE_SIZE_OPTIONS,
                        selectedValue = settings.torrentHashMemoryPieceSizeBytes,
                    ) { bytes ->
                        onUpdateSettings { it.copy(torrentHashMemoryPieceSizeBytes = bytes) }
                    }
                },
                supportingContent = {
                    Text(
                        HASH_PIECE_SIZE_OPTIONS.firstOrNull { it.first == settings.torrentHashMemoryPieceSizeBytes }?.second
                            ?: "${settings.torrentHashMemoryPieceSizeBytes} B",
                    )
                },
            ) { Text("Hash memory piece size") }
            ListItem(
                onClick = {
                    choiceDialog = TorrentChoiceDialogState(
                        title = "Merge disk write buffer",
                        options = MERGE_BUFFER_SIZE_OPTIONS,
                        selectedValue = settings.torrentMergeDiskWriteBufferBytes,
                    ) { bytes ->
                        onUpdateSettings { it.copy(torrentMergeDiskWriteBufferBytes = bytes) }
                    }
                },
                supportingContent = {
                    Text(
                        MERGE_BUFFER_SIZE_OPTIONS.firstOrNull { it.first == settings.torrentMergeDiskWriteBufferBytes }?.second
                            ?: "${settings.torrentMergeDiskWriteBufferBytes} B",
                    )
                },
            ) { Text("Disk write merge buffer") }
        }
    }

    textDialog?.let { dlg ->
        var draft by remember(dlg) { mutableStateOf(dlg.initial) }
        AlertDialog(
            onDismissRequest = { textDialog = null },
            title = { Text(dlg.title) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { next ->
                        draft = if (dlg.isNumber) next.filter(Char::isDigit) else next
                    },
                    label = { Text(dlg.label) },
                    singleLine = dlg.singleLine,
                    minLines = if (dlg.singleLine) 1 else 4,
                    maxLines = if (dlg.singleLine) 1 else 10,
                    keyboardOptions = if (dlg.isNumber) {
                        KeyboardOptions(keyboardType = KeyboardType.Number)
                    } else KeyboardOptions.Default,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        textDialog = null
                        dlg.onConfirm(draft)
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { textDialog = null }) { Text("Cancel") }
            },
        )
    }

    choiceDialog?.let { dlg ->
        AlertDialog(
            onDismissRequest = { choiceDialog = null },
            title = { Text(dlg.title) },
            text = {
                Column {
                    dlg.options.forEach { (value, label) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = AriaBoostSpacing.Xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = value == dlg.selectedValue,
                                onClick = {
                                    choiceDialog = null
                                    dlg.onSelect(value)
                                },
                            )
                            TextButton(
                                onClick = {
                                    choiceDialog = null
                                    dlg.onSelect(value)
                                },
                            ) { Text(label) }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { choiceDialog = null }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun TorrentSectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(
            start = AriaBoostSpacing.Lg,
            end = AriaBoostSpacing.Lg,
            top = AriaBoostSpacing.Md,
            bottom = AriaBoostSpacing.Xs,
        ),
    )
}

@Composable
private fun TorrentSwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        onClick = { onCheckedChange(!checked) },
        supportingContent = { Text(summary) },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        },
    ) { Text(title) }
}
