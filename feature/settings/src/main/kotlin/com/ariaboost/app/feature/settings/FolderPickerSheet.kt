package com.ariaboost.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostSpacing
import java.io.File

private enum class FolderSort(val label: String) {
    NAME_ASC("Name A-Z"),
    NAME_DESC("Name Z-A"),
    DATE_DESC("Newest"),
    SIZE_DESC("Largest"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FolderPickerSheet(
    initialDir: File,
    onSelectDir: (File) -> Unit,
    onOpenSystemPicker: () -> Unit,
    onDismiss: () -> Unit,
) {
    var currentDir by remember { mutableStateOf(initialDir) }
    var search by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf(FolderSort.NAME_ASC) }
    var showCreateFolder by remember { mutableStateOf(false) }

    val folders = remember(currentDir, search, sort) {
        val raw = currentDir.listFiles()?.filter { it.isDirectory }.orEmpty()
        val filtered = if (search.isBlank()) raw else raw.filter { it.name.contains(search.trim(), ignoreCase = true) }
        when (sort) {
            FolderSort.NAME_ASC -> filtered.sortedBy { it.name.lowercase() }
            FolderSort.NAME_DESC -> filtered.sortedByDescending { it.name.lowercase() }
            FolderSort.DATE_DESC -> filtered.sortedByDescending { it.lastModified() }
            FolderSort.SIZE_DESC -> filtered.sortedByDescending { it.listFiles()?.size ?: 0 }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AriaBoostSpacing.Lg)
                .padding(bottom = AriaBoostSpacing.Xl),
        ) {
            Text("Choose folder", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(AriaBoostSpacing.Xs))
            Text(
                currentDir.absolutePath,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(AriaBoostSpacing.Sm))

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search folders") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(AriaBoostSpacing.Sm))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs),
            ) {
                currentDir.parentFile?.let { parent ->
                    TextButton(onClick = { currentDir = parent }) { Text("Up") }
                }
                TextButton(onClick = { showCreateFolder = true }) { Text("New folder") }
                TextButton(onClick = {
                    val entries = FolderSort.entries
                    sort = entries[(entries.indexOf(sort) + 1) % entries.size]
                }) { Text(sort.label) }
                TextButton(onClick = {
                    onDismiss()
                    onOpenSystemPicker()
                }) { Text("System picker") }
            }

            if (folders.isEmpty()) {
                Text(
                    text = if (search.isBlank()) "No subfolders in this directory." else "No matching folders.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = AriaBoostSpacing.Lg),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                ) {
                    items(folders, key = { it.absolutePath }) { folder ->
                        ListItem(
                            onClick = { currentDir = folder },
                            supportingContent = { Text("${folder.listFiles()?.size ?: 0} items") },
                        ) { Text(folder.name) }
                    }
                }
            }

            Spacer(Modifier.height(AriaBoostSpacing.Md))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Spacer(Modifier.padding(horizontal = AriaBoostSpacing.Xs))
                Button(onClick = {
                    onSelectDir(currentDir)
                    onDismiss()
                }) { Text("Use this folder") }
            }
        }
    }

    if (showCreateFolder) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateFolder = false },
            title = { Text("Create folder") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(
                    enabled = name.trim().isNotEmpty(),
                    onClick = {
                        val created = File(currentDir, name.trim())
                        if (created.mkdirs() || created.isDirectory) {
                            currentDir = created
                        }
                        showCreateFolder = false
                    },
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolder = false }) { Text("Cancel") }
            },
        )
    }
}
