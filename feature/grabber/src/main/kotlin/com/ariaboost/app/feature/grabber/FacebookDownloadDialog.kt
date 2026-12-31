package com.ariaboost.app.feature.grabber

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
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
import com.ariaboost.app.component.extractors.SocialMediaItem

@Composable
fun SocialMediaDownloadDialog(
    title: String,
    items: List<SocialMediaItem>,
    onDismiss: () -> Unit,
    onConfirm: (selected: List<SocialMediaItem>, useTitleAsFilename: Boolean, wifiOnly: Boolean) -> Unit,
) {
    var selectedIds by remember(items) { mutableStateOf(items.map { it.id }.toSet()) }
    var useTitleAsFilename by remember { mutableStateOf(true) }
    var wifiOnly by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${selectedIds.size} of ${items.size} selected",
                        style = MaterialTheme.typography.labelMedium,
                    )
                    TextButton(
                        onClick = {
                            selectedIds = if (selectedIds.size == items.size) emptySet() else items.map { it.id }.toSet()
                        },
                    ) {
                        Text(if (selectedIds.size == items.size) "Select none" else "Select all")
                    }
                }
                LazyColumn(modifier = Modifier.heightIn(max = 260.dp)) {
                    items(items, key = { it.id }) { item ->
                        val checked = item.id in selectedIds
                        val meta = buildList {
                            add(if (item.isVideo) "Video" else "Image")
                            if (item.qualityLabel.isNotBlank()) add(item.qualityLabel)
                            if (item.sizeBytes > 0L) add(DownloadUtils.formatBytes(item.sizeBytes))
                        }.joinToString(" · ")
                        ListItem(
                            modifier = Modifier.clickable {
                                selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                            },
                            leadingContent = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = {
                                            selectedIds = if (checked) selectedIds - item.id else selectedIds + item.id
                                        },
                                    )
                                    Icon(
                                        painterResource(if (item.isVideo) DesignR.drawable.ic_video else DesignR.drawable.ic_image),
                                        contentDescription = null,
                                    )
                                }
                            },
                            headlineContent = {
                                Text(
                                    text = item.title.ifBlank { item.fileName },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            supportingContent = { Text(meta, style = MaterialTheme.typography.bodySmall) },
                        )
                        HorizontalDivider()
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = useTitleAsFilename, onCheckedChange = { useTitleAsFilename = it })
                    Text("Use post title as filename", style = MaterialTheme.typography.bodyMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = wifiOnly, onCheckedChange = { wifiOnly = it })
                    Text("Wi-Fi only", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedIds.isNotEmpty(),
                onClick = { onConfirm(items.filter { it.id in selectedIds }, useTitleAsFilename, wifiOnly) },
            ) {
                Text("Download (${selectedIds.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun FacebookDownloadDialog(
    items: List<SocialMediaItem>,
    onDismiss: () -> Unit,
    onConfirm: (selected: List<SocialMediaItem>, useTitleAsFilename: Boolean, wifiOnly: Boolean) -> Unit,
) {
    SocialMediaDownloadDialog(
        title = "Facebook Download",
        items = items,
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}
