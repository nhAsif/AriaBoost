package com.ariaboost.app.feature.reader

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.component.browser.SavedPageEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun ArchiveScreen(
    pages: List<SavedPageEntity>,
    onBack: () -> Unit,
    onOpenInReader: (SavedPageEntity) -> Unit,
    onOpenOffline: (SavedPageEntity) -> Unit,
    onOpenLive: (SavedPageEntity) -> Unit,
    onShare: (SavedPageEntity) -> Unit,
    onRename: (Long, String) -> Unit,
    onDeleteIds: (List<Long>) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var renamingPage by remember { mutableStateOf<SavedPageEntity?>(null) }
    var renameText by remember { mutableStateOf("") }

    val selectionMode = selectedIds.isNotEmpty()
    val filtered = remember(pages, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) pages else pages.filter {
            it.title.lowercase().contains(q) || it.sourceUrl.lowercase().contains(q)
        }
    }
    val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(if (selectionMode) "${selectedIds.size} selected" else "Saved Pages")
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selectionMode) selectedIds = emptySet() else onBack()
                    }) {
                        Text(if (selectionMode) "✕" else "←")
                    }
                },
                actions = {
                    if (selectionMode) {
                        TextButton(onClick = {
                            onDeleteIds(selectedIds.toList())
                            selectedIds = emptySet()
                        }) {
                            Text("Delete")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search saved pages") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("No saved pages yet", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Save any webpage from the browser menu to read it offline.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered, key = { it.id }) { page ->
                        var menuOpen by remember { mutableStateOf(false) }
                        val checked = page.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (selectionMode) {
                                            selectedIds = if (checked) selectedIds - page.id else selectedIds + page.id
                                        } else {
                                            onOpenInReader(page)
                                        }
                                    },
                                    onLongClick = {
                                        selectedIds = selectedIds + page.id
                                    },
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (selectionMode) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        selectedIds = if (it) selectedIds + page.id else selectedIds - page.id
                                    },
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = page.title.ifBlank { page.sourceUrl },
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${formatSize(page.sizeBytes)} • ${dateFormat.format(Date(page.savedAt))}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = page.sourceUrl,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { menuOpen = true }) {
                                Text("⋮")
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Open in Reader Mode") },
                                    onClick = { menuOpen = false; onOpenInReader(page) },
                                )
                                DropdownMenuItem(
                                    text = { Text("View offline in browser") },
                                    onClick = { menuOpen = false; onOpenOffline(page) },
                                )
                                DropdownMenuItem(
                                    text = { Text("View live page") },
                                    onClick = { menuOpen = false; onOpenLive(page) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Edit title") },
                                    onClick = {
                                        menuOpen = false
                                        renamingPage = page
                                        renameText = page.title
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share") },
                                    onClick = { menuOpen = false; onShare(page) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete") },
                                    onClick = { menuOpen = false; onDeleteIds(listOf(page.id)) },
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    val editing = renamingPage
    if (editing != null) {
        AlertDialog(
            onDismissRequest = { renamingPage = null },
            title = { Text("Rename saved page") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            dismissButton = {
                TextButton(onClick = { renamingPage = null }) { Text("Cancel") }
            },
            confirmButton = {
                TextButton(onClick = {
                    val trimmed = renameText.trim()
                    if (trimmed.isNotEmpty()) onRename(editing.id, trimmed)
                    renamingPage = null
                }) {
                    Text("Save")
                }
            },
        )
    }
}

private fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    return String.format(Locale.US, "%.2f MB", kb / 1024.0)
}
