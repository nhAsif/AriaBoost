package com.ariaboost.app.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ariaboost.app.component.browser.ShortcutTileEntity
import java.util.UUID

object InternalStartPageRoutes {
    val presets: List<Pair<String, String>> = listOf(
        "Bookmarks" to "ariaboost://bookmarks",
        "History" to "ariaboost://history",
        "Saved Pages" to "ariaboost://archive",
        "Downloads" to "ariaboost://downloads",
        "Settings" to "ariaboost://settings",
    )
}

@Composable
fun ShortcutTileDialog(
    existing: ShortcutTileEntity?,
    onDismiss: () -> Unit,
    onSave: (ShortcutTileEntity) -> Unit,
    onDelete: ((ShortcutTileEntity) -> Unit)? = null,
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var targetUrl by remember(existing) { mutableStateOf(existing?.targetUrl.orEmpty()) }
    var circleCrop by remember(existing) { mutableStateOf(existing?.circleCrop ?: false) }
    var isInternal by remember(existing) { mutableStateOf(existing?.isInternalRoute ?: false) }
    var routeMenuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add shortcut" else "Edit shortcut") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(48) },
                    label = { Text("Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Internal app screen")
                    Switch(checked = isInternal, onCheckedChange = { isInternal = it })
                }
                if (isInternal) {
                    OutlinedButton(
                        onClick = { routeMenuOpen = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val label = InternalStartPageRoutes.presets
                            .firstOrNull { it.second == targetUrl }?.first ?: "Choose screen"
                        Text(label)
                    }
                    DropdownMenu(
                        expanded = routeMenuOpen,
                        onDismissRequest = { routeMenuOpen = false },
                    ) {
                        InternalStartPageRoutes.presets.forEach { (label, route) ->
                            DropdownMenuItem(
                                text = { Text(label) },
                                onClick = {
                                    targetUrl = route
                                    if (title.isBlank()) title = label
                                    routeMenuOpen = false
                                },
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = targetUrl,
                        onValueChange = { targetUrl = it },
                        label = { Text("URL") },
                        placeholder = { Text("https://example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Circle crop icon")
                    Switch(checked = circleCrop, onCheckedChange = { circleCrop = it })
                }
            }
        },
        dismissButton = {
            Row {
                if (existing != null && onDelete != null) {
                    TextButton(onClick = { onDelete(existing) }) {
                        Text("Delete")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmedUrl = targetUrl.trim()
                    if (trimmedUrl.isEmpty()) return@TextButton
                    val normalizedUrl = if (isInternal || trimmedUrl.contains("://")) {
                        trimmedUrl
                    } else {
                        "https://$trimmedUrl"
                    }
                    val tile = ShortcutTileEntity(
                        id = existing?.id ?: UUID.randomUUID().toString(),
                        title = title.trim().ifBlank { normalizedUrl },
                        targetUrl = normalizedUrl,
                        iconPath = existing?.iconPath,
                        circleCrop = circleCrop,
                        sortOrder = existing?.sortOrder ?: Int.MAX_VALUE,
                        isInternalRoute = isInternal,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    )
                    onSave(tile)
                },
            ) {
                Text("Save")
            }
        },
    )
}
