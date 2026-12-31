package com.ariaboost.app.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.R as UiR
import com.ariaboost.app.component.browser.UrlToAppMatcher
import com.ariaboost.app.component.browser.UrlToAppRule

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UrlToAppMappingScreen(
    rules: List<UrlToAppRule>,
    onUpsert: (UrlToAppRule) -> Unit,
    onDelete: (String) -> Unit,
    onResetDefaults: () -> Unit,
    onImportRaw: (String) -> Unit,
    onExportText: (String) -> Unit,
    onBack: () -> Unit,
) {
    var editingRule by remember { mutableStateOf<UrlToAppRule?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Domain-to-app mapping") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(UiR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { showImportDialog = true }) {
                        Icon(painterResource(UiR.drawable.ic_import), contentDescription = "Import rules")
                    }
                    IconButton(onClick = { onExportText(UrlToAppMatcher.exportToJson(rules)) }) {
                        Icon(painterResource(UiR.drawable.ic_export), contentDescription = "Export rules")
                    }
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(painterResource(UiR.drawable.ic_add), contentDescription = "Add rule")
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${rules.size} rule(s) · wildcards (*.domain) & schemes",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onResetDefaults) { Text("Reset defaults") }
            }
            HorizontalDivider()
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(rules, key = { it.pattern }) { rule ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.pattern, fontWeight = FontWeight.SemiBold)
                            Text(
                                rule.packages.joinToString(", "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { onUpsert(rule.copy(enabled = it)) },
                        )
                        IconButton(onClick = { editingRule = rule }) {
                            Icon(painterResource(UiR.drawable.ic_settings), contentDescription = "Edit")
                        }
                        IconButton(onClick = { onDelete(rule.pattern) }) {
                            Icon(painterResource(UiR.drawable.ic_delete), contentDescription = "Delete")
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    if (showAddDialog || editingRule != null) {
        RuleEditorDialog(
            initial = editingRule,
            onSave = { rule ->
                onUpsert(rule)
                showAddDialog = false
                editingRule = null
            },
            onDismiss = {
                showAddDialog = false
                editingRule = null
            },
        )
    }

    if (showImportDialog) {
        var rawText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import rules (JSON or TXT)") },
            text = {
                OutlinedTextField(
                    value = rawText,
                    onValueChange = { rawText = it },
                    placeholder = { Text("*.youtube.com com.google.android.youtube") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onImportRaw(rawText)
                        showImportDialog = false
                    },
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun RuleEditorDialog(
    initial: UrlToAppRule?,
    onSave: (UrlToAppRule) -> Unit,
    onDismiss: () -> Unit,
) {
    var pattern by remember(initial) { mutableStateOf(initial?.pattern.orEmpty()) }
    var packagesCsv by remember(initial) { mutableStateOf(initial?.packages?.joinToString(",").orEmpty()) }
    var priority by remember(initial) { mutableStateOf((initial?.priority ?: 0).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add mapping rule" else "Edit mapping rule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("Domain or scheme (e.g. *.youtube.com)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = packagesCsv,
                    onValueChange = { packagesCsv = it },
                    label = { Text("Packages (comma-separated priority)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = priority,
                    onValueChange = { priority = it.filter { ch -> ch.isDigit() || ch == '-' } },
                    label = { Text("Priority") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pkgs = packagesCsv.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                    if (pattern.isNotBlank() && pkgs.isNotEmpty()) {
                        onSave(
                            UrlToAppRule(
                                pattern = pattern.trim(),
                                packages = pkgs,
                                enabled = initial?.enabled ?: true,
                                priority = priority.toIntOrNull() ?: 0,
                            ),
                        )
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
