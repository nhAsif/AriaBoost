package com.ariaboost.app.feature.grabber

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.component.downloads.AddDownloadRequest
import com.ariaboost.app.component.extractors.BatchPatternConfig
import com.ariaboost.app.component.extractors.BatchUrlGenerator
import java.math.BigInteger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchDownloadSheet(
    defaultConnections: Int,
    defaultFolderLabel: String,
    defaultSafUri: String?,
    onPickFolder: () -> Unit,
    onDismiss: () -> Unit,
    onSubmitBatch: (config: BatchPatternConfig, templateRequest: AddDownloadRequest) -> Unit,
) {
    var pattern by remember { mutableStateOf("") }
    var fromText by remember { mutableStateOf("0") }
    var toText by remember { mutableStateOf("100") }
    var digitsText by remember { mutableStateOf("1") }
    var wifiOnly by remember { mutableStateOf(false) }
    var retryEnabled by remember { mutableStateOf(true) }
    var useProxy by remember { mutableStateOf(false) }
    var hiddenFile by remember { mutableStateOf(false) }
    var startPaused by remember { mutableStateOf(false) }
    var showAdvanced by remember { mutableStateOf(false) }
    var connectionsText by remember { mutableStateOf(defaultConnections.coerceIn(1, 32).toString()) }
    var speedLimitText by remember { mutableStateOf("0") }
    var userAgent by remember { mutableStateOf("") }
    var httpUser by remember { mutableStateOf("") }
    var httpPass by remember { mutableStateOf("") }

    val fromVal = remember(fromText) { fromText.trim().toBigIntegerOrNull() ?: BigInteger.valueOf(-1) }
    val toVal = remember(toText) { toText.trim().toBigIntegerOrNull() ?: BigInteger.valueOf(-1) }
    val digitsVal = remember(digitsText) { digitsText.trim().toIntOrNull() ?: 0 }

    val config = remember(pattern, fromVal, toVal, digitsVal) {
        BatchPatternConfig(
            pattern = pattern,
            from = fromVal,
            to = toVal,
            digits = digitsVal,
        )
    }
    val preview = remember(config) { BatchUrlGenerator.preview(config) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = AriaBoostSpacing.Lg)
                .padding(bottom = AriaBoostSpacing.Xl),
            verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Batch Download",
                    style = MaterialTheme.typography.titleLarge,
                )
                IconButton(onClick = onDismiss) {
                    Icon(painterResource(DesignR.drawable.ic_close), contentDescription = "Close")
                }
            }

            OutlinedTextField(
                value = pattern,
                onValueChange = { pattern = it },
                label = { Text("URL pattern with * wildcard") },
                placeholder = { Text("https://example.com/img*.jpg") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                OutlinedTextField(
                    value = fromText,
                    onValueChange = { fromText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("From") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = toText,
                    onValueChange = { toText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("To") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = digitsText,
                    onValueChange = { digitsText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Digits") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.75f),
                )
            }

            Surface(
                color = if (preview.isValid) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(AriaBoostSpacing.Md),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (preview.isValid) {
                        Text(
                            text = "${preview.totalCount} URLs will be queued",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = "First: ${preview.firstUrl.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = "Last: ${preview.lastUrl.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    } else {
                        Text(
                            text = preview.error ?: "Enter a valid pattern to preview.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onPickFolder,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(painterResource(DesignR.drawable.ic_folder), contentDescription = null)
                Spacer(Modifier.padding(horizontal = AriaBoostSpacing.Xs))
                Text(
                    text = "Save to: $defaultFolderLabel",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                CompactCheckItem("Wi-Fi only", wifiOnly, { wifiOnly = it }, Modifier.weight(1f))
                CompactCheckItem("Retry", retryEnabled, { retryEnabled = it }, Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                CompactCheckItem("Use proxy", useProxy, { useProxy = it }, Modifier.weight(1f))
                CompactCheckItem("Hidden file", hiddenFile, { hiddenFile = it }, Modifier.weight(1f))
            }
            CompactCheckItem("Add paused", startPaused, { startPaused = it }, Modifier.fillMaxWidth())

            TextButton(onClick = { showAdvanced = !showAdvanced }) {
                Text(if (showAdvanced) "Hide advanced options" else "Show advanced options")
            }

            AnimatedVisibility(visible = showAdvanced) {
                Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                    ) {
                        OutlinedTextField(
                            value = connectionsText,
                            onValueChange = { connectionsText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Parts") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = speedLimitText,
                            onValueChange = { speedLimitText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Max KB/s (0=∞)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    OutlinedTextField(
                        value = userAgent,
                        onValueChange = { userAgent = it },
                        label = { Text("Custom User-Agent (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                    ) {
                        OutlinedTextField(
                            value = httpUser,
                            onValueChange = { httpUser = it },
                            label = { Text("HTTP user") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = httpPass,
                            onValueChange = { httpPass = it },
                            label = { Text("HTTP password") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(AriaBoostSpacing.Xs))

            Button(
                enabled = preview.isValid,
                onClick = {
                    val template = AddDownloadRequest(
                        url = preview.firstUrl.orEmpty(),
                        safTreeUri = defaultSafUri,
                        connections = (connectionsText.toIntOrNull() ?: defaultConnections).coerceIn(1, 32),
                        maxSpeedBytesPerSec = (speedLimitText.toLongOrNull() ?: 0L) * 1024L,
                        userAgent = userAgent.trim(),
                        httpUser = httpUser,
                        httpPass = httpPass,
                        wifiOnly = wifiOnly,
                        retryEnabled = retryEnabled,
                        useProxy = useProxy,
                        hiddenFile = hiddenFile,
                        startPaused = startPaused,
                    )
                    onSubmitBatch(config, template)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Queue Batch")
            }
        }
    }
}

@Composable
private fun CompactCheckItem(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
    }
}
