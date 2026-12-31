package com.ariaboost.app.feature.downloads

import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.ariaboost.app.component.downloads.DownloadStatus
import com.ariaboost.app.component.downloads.DownloadTask

sealed interface RowAction {
    data object Open : RowAction
    data object Share : RowAction
    data object OpenFolder : RowAction
    data object Resume : RowAction
    data object Pause : RowAction
    data object ForceStart : RowAction
    data object UpdateLink : RowAction
    data object UpdateReferer : RowAction
    data object EditSettings : RowAction
    data object Redownload : RowAction
    data object RedownloadWithOptions : RowAction
    data object CopyLink : RowAction
    data object CopyLinkAndName : RowAction
    data object ExportDownload : RowAction
    data object RenameFile : RowAction
    data object Properties : RowAction
    data object MoveUp : RowAction
    data object MoveDown : RowAction
    data object Remove : RowAction
}

@Composable
fun DownloadRowMenu(
    task: DownloadTask,
    expanded: Boolean,
    showMoveActions: Boolean,
    onDismiss: () -> Unit,
    onAction: (RowAction) -> Unit,
) {
    fun fire(action: RowAction) {
        onDismiss()
        onAction(action)
    }

    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        if (task.status == DownloadStatus.COMPLETE) {
            DropdownMenuItem(text = { Text("Open") }, onClick = { fire(RowAction.Open) })
            DropdownMenuItem(text = { Text("Share") }, onClick = { fire(RowAction.Share) })
        }
        DropdownMenuItem(text = { Text("Open folder") }, onClick = { fire(RowAction.OpenFolder) })
        HorizontalDivider()

        when (task.status) {
            DownloadStatus.ACTIVE, DownloadStatus.QUEUED -> {
                DropdownMenuItem(text = { Text("Pause") }, onClick = { fire(RowAction.Pause) })
            }
            DownloadStatus.PAUSED, DownloadStatus.ERROR -> {
                DropdownMenuItem(text = { Text("Resume") }, onClick = { fire(RowAction.Resume) })
                DropdownMenuItem(text = { Text("Force start") }, onClick = { fire(RowAction.ForceStart) })
            }
            else -> Unit
        }
        DropdownMenuItem(text = { Text("Update download link") }, onClick = { fire(RowAction.UpdateLink) })
        DropdownMenuItem(text = { Text("Update referer link") }, onClick = { fire(RowAction.UpdateReferer) })
        DropdownMenuItem(text = { Text("Change settings") }, onClick = { fire(RowAction.EditSettings) })
        DropdownMenuItem(text = { Text("Redownload") }, onClick = { fire(RowAction.Redownload) })
        DropdownMenuItem(text = { Text("Redownload with options") }, onClick = { fire(RowAction.RedownloadWithOptions) })
        HorizontalDivider()

        DropdownMenuItem(text = { Text("Copy link") }, onClick = { fire(RowAction.CopyLink) })
        DropdownMenuItem(text = { Text("Copy link + filename") }, onClick = { fire(RowAction.CopyLinkAndName) })
        DropdownMenuItem(text = { Text("Export download") }, onClick = { fire(RowAction.ExportDownload) })
        DropdownMenuItem(text = { Text("Rename file") }, onClick = { fire(RowAction.RenameFile) })
        DropdownMenuItem(text = { Text("Properties") }, onClick = { fire(RowAction.Properties) })

        if (showMoveActions) {
            HorizontalDivider()
            DropdownMenuItem(text = { Text("Move up") }, onClick = { fire(RowAction.MoveUp) })
            DropdownMenuItem(text = { Text("Move down") }, onClick = { fire(RowAction.MoveDown) })
        }

        HorizontalDivider()
        DropdownMenuItem(text = { Text("Remove") }, onClick = { fire(RowAction.Remove) })
    }
}
