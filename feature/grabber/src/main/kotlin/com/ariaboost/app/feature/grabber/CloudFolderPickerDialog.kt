package com.ariaboost.app.feature.grabber

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.extractors.CloudExtractResult
import com.ariaboost.app.component.extractors.CloudFileEntry
import com.ariaboost.app.component.extractors.CloudFolderSort
import com.ariaboost.app.component.extractors.DropboxExtractor

@Composable
fun CloudFolderPickerDialog(
    folder: CloudExtractResult.Folder,
    onDismiss: () -> Unit,
    onConfirmEntries: (List<CloudFileEntry>) -> Unit,
) {
    val fileEntries = remember(folder.items) { folder.items.filterNot { it.isFolder } }
    // Keyed by file ID / node handle so sorting never drops checkbox selection.
    var selectedIds by remember(folder.folderId) {
        mutableStateOf(fileEntries.map { it.id }.toSet())
    }
    var sort by remember { mutableStateOf(CloudFolderSort.NAME_ASC) }
    var sortMenuOpen by remember { mutableStateOf(false) }
    var showZipWarning by remember { mutableStateOf(false) }

    val sortedEntries = remember(fileEntries, sort) {
        when (sort) {
            CloudFolderSort.NAME_ASC -> fileEntries.sortedBy { it.name.lowercase() }
            CloudFolderSort.NAME_DESC -> fileEntries.sortedByDescending { it.name.lowercase() }
            CloudFolderSort.SIZE_DESC -> fileEntries.sortedByDescending { it.sizeBytes }
            CloudFolderSort.SIZE_ASC -> fileEntries.sortedBy { it.sizeBytes }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = folder.folderName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    IconButton(onClick = { sortMenuOpen = true }) {
                        Icon(painterResource(DesignR.drawable.ic_sort), contentDescription = "Sort folder")
                    }
                    DropdownMenu(
                        expanded = sortMenuOpen,
                        onDismissRequest = { sortMenuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Name (A-Z)") },
                            onClick = { sort = CloudFolderSort.NAME_ASC; sortMenuOpen = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Name (Z-A)") },
                            onClick = { sort = CloudFolderSort.NAME_DESC; sortMenuOpen = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Size (largest)") },
                            onClick = { sort = CloudFolderSort.SIZE_DESC; sortMenuOpen = false },
                        )
                        DropdownMenuItem(
                            text = { Text("Size (smallest)") },
                            onClick = { sort = CloudFolderSort.SIZE_ASC; sortMenuOpen = false },
                        )
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                if (!folder.zipDownloadUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = { showZipWarning = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Download entire folder as ZIP")
                    }
                }
                if (sortedEntries.isEmpty()) {
                    Text(
                        text = "No individual files listed. Use ZIP download if available or check account access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                        items(sortedEntries, key = { it.id }) { entry ->
                            val checked = entry.id in selectedIds
                            ListItem(
                                modifier = Modifier.clickable {
                                    selectedIds = if (checked) selectedIds - entry.id else selectedIds + entry.id
                                },
                                leadingContent = {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            selectedIds = if (checked) selectedIds - entry.id else selectedIds + entry.id
                                        },
                                    )
                                },
                                headlineContent = {
                                    Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                                supportingContent = {
                                    val size = if (entry.sizeBytes > 0L) DownloadUtils.formatBytes(entry.sizeBytes) else "Unknown size"
                                    Text(size, style = MaterialTheme.typography.bodySmall)
                                },
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedIds.isNotEmpty(),
                onClick = { onConfirmEntries(fileEntries.filter { it.id in selectedIds }) },
            ) {
                Text("Download (${selectedIds.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )

    if (showZipWarning && !folder.zipDownloadUrl.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = { showZipWarning = false },
            title = { Text(DropboxExtractor.ZIP_WARNING_TITLE) },
            text = { Text(DropboxExtractor.ZIP_WARNING_MESSAGE) },
            confirmButton = {
                Button(
                    onClick = {
                        showZipWarning = false
                        onConfirmEntries(
                            listOf(
                                CloudFileEntry(
                                    id = "${folder.folderId}_zip",
                                    name = DownloadUtils.sanitizeFilename("${folder.folderName}.zip", "folder.zip"),
                                    downloadUrl = folder.zipDownloadUrl!!,
                                    provider = folder.provider,
                                ),
                            ),
                        )
                    },
                ) { Text("Download ZIP") }
            },
            dismissButton = {
                TextButton(onClick = { showZipWarning = false }) { Text("Cancel") }
            },
        )
    }
}
