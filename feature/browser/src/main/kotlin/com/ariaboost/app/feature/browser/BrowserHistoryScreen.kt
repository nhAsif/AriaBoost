package com.ariaboost.app.feature.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.ariaboost.app.component.browser.HistoryClearRange
import com.ariaboost.app.component.browser.HistoryEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class HistorySortOrder(val label: String) {
    DATE_DESC("Newest first"),
    DATE_ASC("Oldest first"),
    NAME_ASC("Title A–Z"),
    NAME_DESC("Title Z–A"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BrowserHistoryScreen(
    entries: List<HistoryEntity>,
    resultLimit: Int = 200,
    onBack: () -> Unit,
    onOpenUrl: (String, Boolean) -> Unit, // url, incognito
    onCopyUrl: (String) -> Unit,
    onShareUrl: (String, String) -> Unit,
    onDeleteUrls: (List<String>) -> Unit,
    onClearRange: (HistoryClearRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf(HistorySortOrder.DATE_DESC) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    var selectedUrls by remember { mutableStateOf<Set<String>>(emptySet()) }

    val selectionMode = selectedUrls.isNotEmpty()
    val dateFormat = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val displayed = remember(entries, searchQuery, sortOrder, resultLimit) {
        val q = searchQuery.trim().lowercase()
        val filtered = if (q.isEmpty()) entries else entries.filter {
            it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
        }
        val sorted = when (sortOrder) {
            HistorySortOrder.DATE_DESC -> filtered.sortedByDescending { it.visitedAt }
            HistorySortOrder.DATE_ASC -> filtered.sortedBy { it.visitedAt }
            HistorySortOrder.NAME_ASC -> filtered.sortedBy { it.title.ifBlank { it.url }.lowercase() }
            HistorySortOrder.NAME_DESC -> filtered.sortedByDescending { it.title.ifBlank { it.url }.lowercase() }
        }
        sorted.take(resultLimit)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(if (selectionMode) "${selectedUrls.size} selected" else "History")
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (selectionMode) selectedUrls = emptySet() else onBack()
                    }) {
                        Text(if (selectionMode) "✕" else "←")
                    }
                },
                actions = {
                    if (selectionMode) {
                        TextButton(onClick = {
                            onDeleteUrls(selectedUrls.toList())
                            selectedUrls = emptySet()
                        }) { Text("Delete") }
                    } else {
                        IconButton(onClick = { sortMenuOpen = true }) { Text("⇅") }
                        DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                            HistorySortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.label) },
                                    onClick = {
                                        sortOrder = order
                                        sortMenuOpen = false
                                    },
                                )
                            }
                        }
                        TextButton(onClick = { showClearDialog = true }) { Text("Clear") }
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
                placeholder = { Text("Search history") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )

            if (displayed.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("No browsing history", style = MaterialTheme.typography.titleMedium)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(displayed, key = { it.url }) { entry ->
                        val checked = entry.url in selectedUrls
                        var itemMenuOpen by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (selectionMode) {
                                            selectedUrls = if (checked) selectedUrls - entry.url else selectedUrls + entry.url
                                        } else {
                                            onOpenUrl(entry.url, false)
                                        }
                                    },
                                    onLongClick = { selectedUrls = selectedUrls + entry.url },
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (selectionMode) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        selectedUrls = if (it) selectedUrls + entry.url else selectedUrls - entry.url
                                    },
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title.ifBlank { entry.url },
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = entry.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${dateFormat.format(Date(entry.visitedAt))} • ${entry.visitCount} visit${if (entry.visitCount == 1) "" else "s"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (!selectionMode) {
                                IconButton(onClick = { itemMenuOpen = true }) { Text("⋮") }
                                DropdownMenu(expanded = itemMenuOpen, onDismissRequest = { itemMenuOpen = false }) {
                                    DropdownMenuItem(text = { Text("Open") }, onClick = { itemMenuOpen = false; onOpenUrl(entry.url, false) })
                                    DropdownMenuItem(text = { Text("Open in Incognito") }, onClick = { itemMenuOpen = false; onOpenUrl(entry.url, true) })
                                    DropdownMenuItem(text = { Text("Copy link") }, onClick = { itemMenuOpen = false; onCopyUrl(entry.url) })
                                    DropdownMenuItem(text = { Text("Share") }, onClick = { itemMenuOpen = false; onShareUrl(entry.url, entry.title) })
                                    DropdownMenuItem(text = { Text("Delete") }, onClick = { itemMenuOpen = false; onDeleteUrls(listOf(entry.url)) })
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        ClearHistoryDialog(
            onDismiss = { showClearDialog = false },
            onConfirm = { range ->
                onClearRange(range)
                showClearDialog = false
            },
        )
    }
}
