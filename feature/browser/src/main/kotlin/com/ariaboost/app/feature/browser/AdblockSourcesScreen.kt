package com.ariaboost.app.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.component.adblock.AdblockRepository
import com.ariaboost.app.component.adblock.FilterListSource
import com.ariaboost.app.component.adblock.FilterListType
import com.ariaboost.app.component.adblock.FilterRebuildCoordinator
import com.ariaboost.app.component.adblock.FilterRebuildState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdblockSourcesScreen(
    repository: AdblockRepository,
    hostsMode: Boolean = false,
    onBack: () -> Unit,
    onRebuild: (forceDownload: Boolean) -> Unit,
    onOpenManualFilters: () -> Unit = {},
    onOpenBadFilters: () -> Unit = {},
    onOpenWhitelist: () -> Unit = {},
    onBlockCurrentSiteHosts: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val sources by repository.sources.collectAsState()
    val rebuildState by FilterRebuildCoordinator.state.collectAsState()
    val isRebuilding = rebuildState is FilterRebuildState.Running
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(sources, hostsMode) {
        sources.filter { if (hostsMode) it.type == FilterListType.HOSTS else it.type == FilterListType.ADBLOCK }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(if (hostsMode) "Hosts Sources" else "Adblock Sources") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                actions = {
                    TextButton(onClick = { showAddDialog = true }, enabled = !isRebuilding) {
                        Text("Add")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
        ) {
            when (val st = rebuildState) {
                is FilterRebuildState.Running -> {
                    Text(st.message, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    LinearProgressIndicator(progress = { st.progress.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                }
                is FilterRebuildState.Completed -> {
                    Text(
                        "Compiled ${st.ruleCount} rules & ${st.hostsCount} hosts in ${st.durationMs} ms",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                is FilterRebuildState.Failed -> {
                    Text(st.error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                }
                FilterRebuildState.Idle -> Unit
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { onRebuild(false) },
                    enabled = !isRebuilding,
                    modifier = Modifier.weight(1f),
                ) { Text("Update") }
                OutlinedButton(
                    onClick = { onRebuild(true) },
                    enabled = !isRebuilding,
                    modifier = Modifier.weight(1f),
                ) { Text("Force Update") }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onOpenManualFilters) { Text("Manual") }
                TextButton(onClick = onOpenBadFilters) { Text("Bad Filters") }
                TextButton(onClick = onOpenWhitelist) { Text("Whitelist") }
            }
            if (onBlockCurrentSiteHosts != null && hostsMode) {
                OutlinedButton(onClick = onBlockCurrentSiteHosts, modifier = Modifier.fillMaxWidth()) {
                    Text("Block current website via hosts")
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(filtered, key = { it.id }) { source ->
                    SourceRow(
                        source = source,
                        enabledControls = !isRebuilding,
                        onToggle = { repository.toggleSource(source.id, it) },
                        onDelete = { repository.removeSource(source.id) },
                    )
                    HorizontalDivider()
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { repository.clearCache() }, enabled = !isRebuilding) {
                    Text("Clear cache")
                }
                TextButton(onClick = { repository.resetSourcesToDefault() }, enabled = !isRebuilding) {
                    Text("Reset defaults")
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var url by remember { mutableStateOf("") }
        var selectedType by remember {
            mutableStateOf(if (hostsMode) FilterListType.HOSTS else FilterListType.ADBLOCK)
        }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Subscribe to Filter List") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Name (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("List URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = selectedType == FilterListType.ADBLOCK,
                            onClick = { selectedType = FilterListType.ADBLOCK },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                        ) { Text("Adblock") }
                        SegmentedButton(
                            selected = selectedType == FilterListType.HOSTS,
                            onClick = { selectedType = FilterListType.HOSTS },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                        ) { Text("Hosts") }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        repository.addSource(name, url, selectedType)
                        showAddDialog = false
                    },
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SourceRow(
    source: FilterListSource,
    enabledControls: Boolean,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(source.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(source.url, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val meta = if (source.lastError != null) {
                "Error: ${source.lastError}"
            } else {
                "${source.ruleCount} rules"
            }
            Text(
                meta,
                style = MaterialTheme.typography.labelSmall,
                color = if (source.lastError != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = source.enabled, onCheckedChange = onToggle, enabled = enabledControls)
        if (!source.isDefault) {
            TextButton(onClick = onDelete, enabled = enabledControls) { Text("Remove") }
        }
    }
}
