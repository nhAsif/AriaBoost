package com.ariaboost.app.feature.grabber

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.ariaboost.app.common.ui.AriaBoostSpacing
import kotlin.math.roundToInt

@Composable
fun GrabberDepthDialog(
    currentDepth: Int,
    currentThreads: Int,
    onDismiss: () -> Unit,
    onConfirm: (depth: Int, threads: Int) -> Unit,
) {
    var depth by remember(currentDepth) { mutableFloatStateOf(currentDepth.toFloat()) }
    var threads by remember(currentThreads) { mutableFloatStateOf(currentThreads.toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crawler depth & threads") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md)) {
                Column {
                    Text(
                        text = "Recursion depth: ${depth.roundToInt()}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Text(
                        text = "0 scans only the entered page. Higher levels follow same-domain links.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Slider(
                        value = depth,
                        onValueChange = { depth = it },
                        valueRange = 0f..5f,
                        steps = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column {
                    Text(
                        text = "Worker threads: ${threads.roundToInt()}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Slider(
                        value = threads,
                        onValueChange = { threads = it },
                        valueRange = 1f..12f,
                        steps = 10,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(depth.roundToInt(), threads.roundToInt()) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
