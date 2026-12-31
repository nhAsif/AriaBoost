package com.ariaboost.app.feature.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.DownloadTask

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DownloadPropertiesDialog(
    task: DownloadTask,
    useBitsPerSecond: Boolean,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Properties",
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                PropertyRow("File name", task.fileName)
                PropertyRow("Status", task.status.name)
                PropertyRow("Category", task.category.label)
                PropertyRow("Engine", task.engineType.name)
                PropertyRow("URL", task.url)
                if (task.referer.isNotBlank()) {
                    PropertyRow("Referer", task.referer)
                }
                PropertyRow("Save path", task.saveDir.ifBlank { "Default" })
                if (!task.stagingDir.isNullOrBlank()) {
                    PropertyRow("Staging path", task.stagingDir!!)
                }
                PropertyRow(
                    "Size",
                    if (task.totalBytes > 0L) {
                        "${DownloadUtils.formatBytes(task.completedBytes)} / ${DownloadUtils.formatBytes(task.totalBytes)}"
                    } else {
                        "${DownloadUtils.formatBytes(task.completedBytes)} (unknown total)"
                    },
                )
                PropertyRow("Current speed", DownloadUtils.formatSpeed(task.downloadSpeed, useBitsPerSecond))
                PropertyRow("Average speed", DownloadUtils.formatSpeed(task.averageSpeed, useBitsPerSecond))
                PropertyRow("Active time", DownloadUtils.formatDuration(task.totalActiveTimeMs))
                PropertyRow("Connections", "${task.activeConnections} / ${task.connections}")
                PropertyRow("Wi-Fi only", if (task.wifiOnly) "Yes" else "No")
                PropertyRow("Retry", if (task.retryEnabled) "Enabled (${task.retryCount})" else "Disabled")
                PropertyRow("Use proxy", if (task.useProxy) "Yes" else "No")
                PropertyRow("Hidden file", if (task.hiddenFile) "Yes" else "No")
                PropertyRow("Added", DownloadUtils.formatTimestamp(task.createdAt))
                task.completedAt?.let {
                    PropertyRow("Finished", DownloadUtils.formatTimestamp(it))
                }
                if (!task.errorMessage.isNullOrBlank()) {
                    PropertyRow("Last error", task.errorMessage!!)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun PropertyRow(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
