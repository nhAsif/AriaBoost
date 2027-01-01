package com.ariaboost.app.feature.browser

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.component.userscript.InstalledUserScript
import com.ariaboost.app.component.userscript.PendingScriptUpdate
import com.ariaboost.app.component.userscript.UpdateCheckResult
import com.ariaboost.app.component.userscript.UserScriptRepository
import com.ariaboost.app.component.userscript.UserScriptSortMode
import com.ariaboost.app.component.userscript.UserScriptUpdater
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserScriptListScreen(
    repository: UserScriptRepository,
    onBack: () -> Unit,
    onOpenPermissions: (InstalledUserScript) -> Unit,
    onOpenLogs: () -> Unit,
    onExportAll: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val allScripts by repository.scripts.collectAsState()
    var search by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(UserScriptSortMode.NAME) }
    var ascending by remember { mutableStateOf(true) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showDeleteAllDialog by remember { mutableStateOf(false) }
    var deleteAllClearData by remember { mutableStateOf(true) }
    var pendingEscalation by remember { mutableStateOf<PendingScriptUpdate?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val displayed = remember(allScripts, search, sortMode, ascending) {
        repository.query(search, sortMode, ascending)
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Userscripts (${allScripts.size})") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                actions = {
                    TextButton(onClick = onOpenLogs) { Text("Logs") }
                    TextButton(onClick = { showAddDialog = true }) { Text("Add") }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search userscripts") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { sortMenuOpen = true }) {
                    Text("Sort: ${sortMode.label} ${if (ascending) "↑" else "↓"}")
                }
                DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                    UserScriptSortMode.entries.forEach { mode ->
                        DropdownMenuItem(
                            text = { Text(mode.label) },
                            onClick = {
                                if (sortMode == mode) ascending = !ascending else {
                                    sortMode = mode
                                    ascending = true
                                }
                                sortMenuOpen = false
                            },
                        )
                    }
                }
                Row {
                    TextButton(onClick = {
                        scope.launch {
                            var updated = 0
                            for (script in allScripts) {
                                when (val res = UserScriptUpdater.checkForUpdate(repository, script)) {
                                    is UpdateCheckResult.Updated -> updated++
                                    is UpdateCheckResult.EscalationRequired -> {
                                        pendingEscalation = res.pending
                                        break
                                    }
                                    else -> Unit
                                }
                            }
                            statusMessage = if (pendingEscalation != null) {
                                "Update paused for permission review"
                            } else {
                                "Checked ${allScripts.size} scripts ($updated updated)"
                            }
                        }
                    }) { Text("Check updates") }
                }
            }
            statusMessage?.let { msg ->
                Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = { repository.setAllEnabled(true) }) { Text("Enable all") }
                TextButton(onClick = { repository.setAllEnabled(false) }) { Text("Disable all") }
                TextButton(onClick = { onExportAll(repository.exportAllBundle()) }) { Text("Export") }
                TextButton(onClick = { showDeleteAllDialog = true }) { Text("Delete all") }
            }
            HorizontalDivider()

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(displayed, key = { it.id }) { script ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPermissions(script) }
                            .padding(vertical = 10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(script.metadata.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                Text(
                                    "v${script.metadata.version} • Runs: ${script.executionCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (script.metadata.description.isNotBlank()) {
                                    Text(
                                        script.metadata.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (script.metadata.hasHighRiskPermissions) {
                                    val warns = buildList {
                                        if (script.metadata.requestsWildcardConnect) add("@connect *")
                                        if (script.metadata.requestsCookieApi) add("GM_cookie")
                                    }.joinToString(", ")
                                    Text(
                                        "Warning: requests $warns",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                            Switch(
                                checked = script.enabled,
                                onCheckedChange = { repository.setEnabled(script.id, it) },
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onOpenPermissions(script) }) { Text("Permissions") }
                            TextButton(onClick = { repository.deleteScript(script.id, clearPersistentData = true) }) { Text("Delete") }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    if (showAddDialog) {
        var source by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Install Userscript") },
            text = {
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text("Paste .user.js source code") },
                    modifier = Modifier.fillMaxWidth().height(200.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (source.contains("==UserScript==")) {
                        repository.installFromSource(source)
                    }
                    showAddDialog = false
                }) { Text("Install") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } },
        )
    }

    if (showDeleteAllDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            title = { Text("Delete all userscripts?") },
            text = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = deleteAllClearData, onCheckedChange = { deleteAllClearData = it })
                    Text("Also clear persistent GM storage & permissions")
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    repository.deleteAll(clearPersistentData = deleteAllClearData)
                    showDeleteAllDialog = false
                }) { Text("Delete all") }
            },
            dismissButton = { TextButton(onClick = { showDeleteAllDialog = false }) { Text("Cancel") } },
        )
    }

    pendingEscalation?.let { pending ->
        AlertDialog(
            onDismissRequest = { pendingEscalation = null },
            title = { Text("Permission Escalation Detected") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "${pending.newMetadata.name} (${pending.currentVersion} → ${pending.newVersion}) requests wider permissions:",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (pending.escalation.addedCookieGrant) {
                        Text("• Adds GM_cookie access!", color = MaterialTheme.colorScheme.error)
                    }
                    if (pending.escalation.addedWildcardConnect) {
                        Text("• Adds @connect * (any domain)!", color = MaterialTheme.colorScheme.error)
                    }
                    if (pending.escalation.addedConnects.isNotEmpty()) {
                        Text("• New @connect: ${pending.escalation.addedConnects.joinToString(", ")}")
                    }
                    if (pending.escalation.addedGrants.isNotEmpty()) {
                        Text("• New @grant: ${pending.escalation.addedGrants.joinToString(", ")}")
                    }
                    if (pending.escalation.addedMatches.isNotEmpty()) {
                        Text("• New @match: ${pending.escalation.addedMatches.joinToString(", ")}")
                    }
                }
            },
            confirmButton = {
                OutlinedButton(onClick = {
                    UserScriptUpdater.approveEscalation(repository, pending)
                    pendingEscalation = null
                    statusMessage = "Approved update to v${pending.newVersion}"
                }) { Text("Approve & Update") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingEscalation = null
                    statusMessage = "Update skipped"
                }) { Text("Keep old version") }
            },
        )
    }
}
