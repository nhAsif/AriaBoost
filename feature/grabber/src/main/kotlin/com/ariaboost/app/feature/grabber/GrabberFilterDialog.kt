package com.ariaboost.app.feature.grabber

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.component.extractors.GrabbedItemType
import com.ariaboost.app.component.extractors.GrabberFilter

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrabberFilterDialog(
    current: GrabberFilter,
    onDismiss: () -> Unit,
    onApply: (GrabberFilter) -> Unit,
) {
    var selectedTypes by remember(current) { mutableStateOf(current.types) }
    var extensionsText by remember(current) { mutableStateOf(current.extensions.joinToString(", ")) }
    var minDurText by remember(current) { mutableStateOf(current.minDurationMs?.div(1000L)?.toString().orEmpty()) }
    var maxDurText by remember(current) { mutableStateOf(current.maxDurationMs?.div(1000L)?.toString().orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filter links") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md),
            ) {
                Text("File types", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs),
                    verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs),
                ) {
                    GrabbedItemType.entries.forEach { type ->
                        val active = type in selectedTypes
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedTypes = if (active) selectedTypes - type else selectedTypes + type
                            },
                            label = { Text(type.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = extensionsText,
                    onValueChange = { extensionsText = it },
                    label = { Text("Extensions (comma-separated)") },
                    placeholder = { Text("mp4, mkv, zip") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                ) {
                    OutlinedTextField(
                        value = minDurText,
                        onValueChange = { minDurText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Min sec") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = maxDurText,
                        onValueChange = { maxDurText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Max sec") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val exts = extensionsText.split(',')
                        .map { it.trim().removePrefix(".").lowercase() }
                        .filter { it.isNotEmpty() }
                        .toSet()
                    onApply(
                        current.copy(
                            types = selectedTypes,
                            extensions = exts,
                            minDurationMs = minDurText.toLongOrNull()?.times(1000L),
                            maxDurationMs = maxDurText.toLongOrNull()?.times(1000L),
                        ),
                    )
                },
            ) {
                Text("Apply")
            }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        onApply(
                            current.copy(
                                types = emptySet(),
                                extensions = emptySet(),
                                minDurationMs = null,
                                maxDurationMs = null,
                            ),
                        )
                    },
                ) { Text("Clear") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
