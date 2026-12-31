package com.ariaboost.app.feature.downloads

import android.os.Environment
import android.os.StatFs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.utils.DownloadUtils
import java.io.File

data class StorageStats(
    val path: String,
    val totalBytes: Long,
    val freeBytes: Long,
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0L)
    val usedFraction: Float get() = if (totalBytes > 0L) (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f) else 0f
}

fun readStorageStats(directory: File): StorageStats {
    val target = if (directory.exists()) directory else Environment.getExternalStorageDirectory()
    return runCatching {
        val stat = StatFs(target.absolutePath)
        StorageStats(
            path = target.absolutePath,
            totalBytes = stat.totalBytes,
            freeBytes = stat.availableBytes,
        )
    }.getOrElse {
        StorageStats(path = target.absolutePath, totalBytes = 0L, freeBytes = 0L)
    }
}

@Composable
fun StorageInfoDialog(
    downloadDir: File,
    onDismiss: () -> Unit,
) {
    val stats = remember(downloadDir) { readStorageStats(downloadDir) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Storage info") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md)) {
                Text(
                    text = stats.path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { stats.usedFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                )
                StorageStatRow("Total", DownloadUtils.formatBytes(stats.totalBytes))
                StorageStatRow("Used", DownloadUtils.formatBytes(stats.usedBytes))
                StorageStatRow("Free", DownloadUtils.formatBytes(stats.freeBytes))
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
private fun StorageStatRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
