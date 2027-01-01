package com.ariaboost.app.feature.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostMonoFamily
import com.ariaboost.app.component.adblock.AdblockRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualFiltersScreen(
    repository: AdblockRepository,
    onBack: () -> Unit,
    onSaveAndRebuild: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val filters by repository.manualFilters.collectAsState()
    var combinedMode by remember { mutableStateOf(false) }
    var highPriorityTab by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }

    val shown = remember(filters, highPriorityTab) {
        filters.filter { it.highPriority == highPriorityTab }
    }
    var combinedText by remember(shown, combinedMode) {
        mutableStateOf(shown.joinToString("\n") { it.rule })
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Manual Filters") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                actions = {
                    TextButton(onClick = { combinedMode = !combinedMode }) {
                        Text(if (combinedMode) "List" else "Combined")
                    }
                    TextButton(onClick = { showAddDialog = true }) { Text("Add") }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!highPriorityTab) {
                    Button(onClick = {}, modifier = Modifier.weight(1f)) { Text("Normal") }
                    OutlinedButton(onClick = { highPriorityTab = true }, modifier = Modifier.weight(1f)) { Text("High Priority") }
                } else {
                    OutlinedButton(onClick = { highPriorityTab = false }, modifier = Modifier.weight(1f)) { Text("Normal") }
                    Button(onClick = {}, modifier = Modifier.weight(1f)) { Text("High Priority") }
                }
            }
            Spacer(Modifier.height(8.dp))

            if (combinedMode) {
                OutlinedTextField(
                    value = combinedText,
                    onValueChange = { combinedText = it },
                    label = { Text("One ABP/uBlock filter per line") },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = AriaBoostMonoFamily),
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { copyText(context, combinedText) },
                        modifier = Modifier.weight(1f),
                    ) { Text("Copy") }
                    OutlinedButton(
                        onClick = { shareText(context, combinedText) },
                        modifier = Modifier.weight(1f),
                    ) { Text("Share") }
                    Button(
                        onClick = {
                            repository.replaceManualFiltersCombined(combinedText, highPriorityTab)
                            onSaveAndRebuild()
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Save") }
                }
                Spacer(Modifier.height(8.dp))
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(shown, key = { it.id }) { entry ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    entry.rule,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AriaBoostMonoFamily),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (entry.note.isNotBlank()) {
                                    Text(entry.note, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            TextButton(onClick = { copyText(context, entry.rule) }) { Text("Copy") }
                            TextButton(onClick = { repository.deleteManualFilter(entry.id) }) { Text("Del") }
                        }
                        HorizontalDivider()
                    }
                }
                Button(onClick = onSaveAndRebuild, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    Text("Rebuild Filter Index")
                }
            }
        }
    }

    if (showAddDialog) {
        var rule by remember { mutableStateOf("") }
        var highPriority by remember { mutableStateOf(highPriorityTab) }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Manual Filter") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rule,
                        onValueChange = { rule = it },
                        label = { Text("Filter rule (e.g. ||ads.example.com^)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = highPriority, onCheckedChange = { highPriority = it })
                        Text("High priority (overrides normal lists)")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    repository.addManualFilter(rule, highPriority = highPriority)
                    showAddDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
        )
    }
}

private fun copyText(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Filters", text))
}

private fun shareText(context: Context, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching { context.startActivity(Intent.createChooser(intent, "Share filters")) }
}
