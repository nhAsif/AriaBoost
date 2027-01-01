package com.ariaboost.app.feature.browser

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.component.browser.BookmarkEntity
import com.ariaboost.app.component.browser.BookmarkHierarchy

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkEntity>,
    foldersFirst: Boolean,
    onBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onAddBookmark: (title: String, url: String, parentId: Long, isFolder: Boolean) -> Unit,
    onUpdateBookmark: (id: Long, title: String, url: String) -> Unit,
    onMoveItems: (ids: List<Long>, targetFolderId: Long) -> Boolean,
    onDeleteIds: (List<Long>) -> Unit,
    onDeleteAll: () -> Unit,
    onExportHtml: () -> Unit,
    onExportTsv: () -> Unit,
    onImportBookmarks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentFolderId by remember { mutableLongStateOf(BookmarkEntity.ROOT_FOLDER_ID) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var overflowOpen by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf<Boolean?>(null) } // true = folder, false = bookmark
    var editingItem by remember { mutableStateOf<BookmarkEntity?>(null) }
    var showMoveDialog by remember { mutableStateOf(false) }
    var moveError by remember { mutableStateOf<String?>(null) }
    var confirmDeleteAll by remember { mutableStateOf(false) }

    val selectionMode = selectedIds.isNotEmpty()
    val breadcrumbs = remember(bookmarks, currentFolderId) {
        BookmarkHierarchy.folderPath(bookmarks, currentFolderId)
    }
    val displayed = remember(bookmarks, currentFolderId, searchQuery, foldersFirst) {
        val q = searchQuery.trim().lowercase()
        if (q.isNotEmpty()) {
            bookmarks.filter {
                it.title.lowercase().contains(q) || it.url.lowercase().contains(q)
            }
        } else {
            BookmarkHierarchy.sortedChildren(bookmarks, currentFolderId, foldersFirst)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (selectionMode) "${selectedIds.size} selected" else {
                            breadcrumbs.lastOrNull()?.title ?: "Bookmarks"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        when {
                            selectionMode -> selectedIds = emptySet()
                            currentFolderId != BookmarkEntity.ROOT_FOLDER_ID ->
                                currentFolderId = breadcrumbs.dropLast(1).lastOrNull()?.id
                                    ?: BookmarkEntity.ROOT_FOLDER_ID
                            else -> onBack()
                        }
                    }) {
                        Text(if (selectionMode) "✕" else "←")
                    }
                },
                actions = {
                    if (selectionMode) {
                        TextButton(onClick = { moveError = null; showMoveDialog = true }) { Text("Move") }
                        TextButton(onClick = {
                            onDeleteIds(selectedIds.toList())
                            selectedIds = emptySet()
                        }) { Text("Delete") }
                    } else {
                        IconButton(onClick = { showAddDialog = false }) { Text("+") }
                        IconButton(onClick = { overflowOpen = true }) { Text("⋮") }
                        DropdownMenu(expanded = overflowOpen, onDismissRequest = { overflowOpen = false }) {
                            DropdownMenuItem(text = { Text("New folder") }, onClick = { overflowOpen = false; showAddDialog = true })
                            DropdownMenuItem(text = { Text("Import HTML / TSV") }, onClick = { overflowOpen = false; onImportBookmarks() })
                            DropdownMenuItem(text = { Text("Export HTML") }, onClick = { overflowOpen = false; onExportHtml() })
                            DropdownMenuItem(text = { Text("Export TSV") }, onClick = { overflowOpen = false; onExportTsv() })
                            DropdownMenuItem(text = { Text("Delete all") }, onClick = { overflowOpen = false; confirmDeleteAll = true })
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
                placeholder = { Text("Search bookmarks") },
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
                    Text("No bookmarks here", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Tap + to add a bookmark or import an HTML/TSV backup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(displayed, key = { it.id }) { item ->
                        val checked = item.id in selectedIds
                        var itemMenuOpen by remember { mutableStateOf(false) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (selectionMode) {
                                            selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                        } else if (item.isFolder) {
                                            currentFolderId = item.id
                                        } else {
                                            onOpenUrl(item.url)
                                        }
                                    },
                                    onLongClick = { selectedIds = selectedIds + item.id },
                                )
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (selectionMode) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        selectedIds = if (it) selectedIds + item.id else selectedIds - item.id
                                    },
                                )
                            } else {
                                Text(if (item.isFolder) "📁" else "🔖")
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title.ifBlank { item.url },
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!item.isFolder) {
                                    Text(
                                        text = item.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (!selectionMode) {
                                IconButton(onClick = { itemMenuOpen = true }) { Text("⋮") }
                                DropdownMenu(expanded = itemMenuOpen, onDismissRequest = { itemMenuOpen = false }) {
                                    DropdownMenuItem(text = { Text("Edit") }, onClick = { itemMenuOpen = false; editingItem = item })
                                    DropdownMenuItem(
                                        text = { Text("Move to folder") },
                                        onClick = {
                                            itemMenuOpen = false
                                            selectedIds = setOf(item.id)
                                            moveError = null
                                            showMoveDialog = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete") },
                                        onClick = { itemMenuOpen = false; onDeleteIds(listOf(item.id)) },
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    val addingFolder = showAddDialog
    if (addingFolder != null) {
        BookmarkEditDialog(
            isFolder = addingFolder,
            initialTitle = "",
            initialUrl = "",
            onDismiss = { showAddDialog = null },
            onSave = { title, url ->
                onAddBookmark(title, url, currentFolderId, addingFolder)
                showAddDialog = null
            },
        )
    }

    val editing = editingItem
    if (editing != null) {
        BookmarkEditDialog(
            isFolder = editing.isFolder,
            initialTitle = editing.title,
            initialUrl = editing.url,
            onDismiss = { editingItem = null },
            onSave = { title, url ->
                onUpdateBookmark(editing.id, title, url)
                editingItem = null
            },
        )
    }

    if (showMoveDialog) {
        val folders = remember(bookmarks) {
            bookmarks.filter { it.isFolder }.sortedBy { it.title.lowercase() }
        }
        AlertDialog(
            onDismissRequest = { showMoveDialog = false },
            title = { Text("Move to folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (moveError != null) {
                        Text(moveError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelMedium)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (onMoveItems(selectedIds.toList(), BookmarkEntity.ROOT_FOLDER_ID)) {
                                    selectedIds = emptySet()
                                    showMoveDialog = false
                                }
                            }
                            .padding(vertical = 10.dp),
                    ) { Text("📁 Root") }
                    folders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val moved = onMoveItems(selectedIds.toList(), folder.id)
                                    if (moved) {
                                        selectedIds = emptySet()
                                        showMoveDialog = false
                                    } else {
                                        moveError = "Cannot move a folder into itself or its subfolder."
                                    }
                                }
                                .padding(vertical = 10.dp),
                        ) { Text("📁 ${folder.title}") }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMoveDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Delete all bookmarks?") },
            text = { Text("This action cannot be undone unless you have an exported backup.") },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancel") } },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteAll()
                    confirmDeleteAll = false
                }) { Text("Delete all") }
            },
        )
    }
}

@Composable
private fun BookmarkEditDialog(
    isFolder: Boolean,
    initialTitle: String,
    initialUrl: String,
    onDismiss: () -> Unit,
    onSave: (title: String, url: String) -> Unit,
) {
    var title by remember { mutableStateOf(initialTitle) }
    var url by remember { mutableStateOf(initialUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isFolder) "Folder" else "Bookmark") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!isFolder) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = { url = it },
                        label = { Text("URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = {
            TextButton(onClick = {
                val t = title.trim()
                val u = url.trim()
                if (isFolder && t.isEmpty()) return@TextButton
                if (!isFolder && u.isEmpty()) return@TextButton
                onSave(t.ifBlank { u }, u)
            }) { Text("Save") }
        },
    )
}
