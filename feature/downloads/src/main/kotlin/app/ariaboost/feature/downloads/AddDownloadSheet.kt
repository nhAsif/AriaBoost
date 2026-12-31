package app.ariaboost.feature.downloads

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import app.ariaboost.component.downloads.AddDownloadRequest
import app.ariaboost.component.downloads.DownloadKind
import app.ariaboost.common.utils.DownloadUtils
import app.ariaboost.component.downloads.DownloadClassifiers
import app.ariaboost.common.ui.AriaBoostSpacing
import app.ariaboost.common.ui.R as DesignR
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddDownloadSheet(
    seed: AddSheetSeed,
    defaultConnections: Int,
    defaultFolderLabel: String,
    defaultSafUri: String?,
    onPickFolder: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (AddDownloadRequest) -> Unit,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Expanded,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    var url by remember(seed) { mutableStateOf(seed.url) }
    var fileName by remember(seed) { mutableStateOf(seed.fileName) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var advancedExpanded by remember { mutableStateOf(false) }
    var mirrorsText by remember { mutableStateOf("") }
    var speedLimitKbps by remember { mutableStateOf("") }
    var referer by remember { mutableStateOf("") }
    var userAgent by remember { mutableStateOf("") }
    var cookie by remember { mutableStateOf("") }
    var httpUser by remember { mutableStateOf("") }
    var httpPass by remember { mutableStateOf("") }
    var customHeaders by remember { mutableStateOf("") }
    var checksum by remember { mutableStateOf("") }
    var splitMenuOpen by remember { mutableStateOf(false) }

    val connectionsState = rememberSliderState(
        defaultConnections.coerceIn(1, 16).toFloat(),
        14,
        1f..16f,
    )

    val isFilePayload = seed.payloadBase64 != null &&
        (seed.kind == DownloadKind.TORRENT || seed.kind == DownloadKind.METALINK)

    fun buildAndSubmit(startPaused: Boolean) {
        if (!isFilePayload) {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) {
                errorText = "Enter a download URL or magnet link."
                return
            }
            if (!DownloadUtils.isAllowedScheme(trimmed)) {
                errorText = "Use http, https, ftp, sftp, or magnet links."
                return
            }
        }
        errorText = null
        val resolvedKind = if (isFilePayload) seed.kind else DownloadClassifiers.detectKind(url.trim())
        val req = AddDownloadRequest(
            url = url.trim(),
            mirrors = mirrorsText.lines().map { it.trim() }.filter { it.isNotEmpty() },
            fileName = fileName.trim(),
            safTreeUri = defaultSafUri,
            connections = connectionsState.value.roundToInt().coerceIn(1, 16),
            maxSpeedBytesPerSec = (speedLimitKbps.toLongOrNull() ?: 0L).coerceAtLeast(0L) * 1024L,
            headers = customHeaders.lines().map { it.trim() }.filter { it.contains(':') },
            cookie = cookie.trim(),
            referer = referer.trim(),
            userAgent = userAgent.trim(),
            httpUser = httpUser.trim(),
            httpPass = httpPass,
            startPaused = startPaused,
            kind = resolvedKind,
            payloadBase64 = seed.payloadBase64,
            checksum = checksum.trim(),
        )
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            onSubmit(req)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = AriaBoostSpacing.Xl)
                .padding(bottom = AriaBoostSpacing.Xl),
            verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md),
        ) {
            Text(
                text = when {
                    seed.isRetryEditForId != null -> "Update download URL"
                    seed.kind == DownloadKind.TORRENT && isFilePayload -> "Add torrent file"
                    seed.kind == DownloadKind.METALINK && isFilePayload -> "Add metalink file"
                    seed.kind == DownloadKind.MAGNET -> "Add magnet link"
                    else -> "Add download"
                },
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )

            if (!isFilePayload) {
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        errorText = null
                        if (fileName.isBlank() && DownloadUtils.isAllowedScheme(it)) {
                            fileName = DownloadUtils.extractFilenameFromUrl(it)
                        }
                    },
                    label = { Text("URL or magnet link") },
                    isError = errorText != null,
                    supportingText = errorText?.let { msg -> { Text(msg) } },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    maxLines = 3,
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                if (pasted.isNotEmpty()) {
                                    url = pasted
                                    errorText = null
                                    if (DownloadUtils.isAllowedScheme(pasted)) {
                                        fileName = DownloadUtils.extractFilenameFromUrl(pasted)
                                    }
                                }
                            },
                        ) {
                            Icon(painterResource(DesignR.drawable.ic_paste), contentDescription = "Paste from clipboard")
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text("Filename") },
                placeholder = { Text("Automatic from server") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onPickFolder)
                    .padding(vertical = AriaBoostSpacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(DesignR.drawable.ic_folder),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(AriaBoostSpacing.Md))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Save folder", style = MaterialTheme.typography.labelLarge)
                    Text(
                        defaultFolderLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onPickFolder) {
                    Text("Change")
                }
            }

            if (!isFilePayload && seed.isRetryEditForId == null) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Connections", style = MaterialTheme.typography.labelLarge)
                        Text("${connectionsState.value.roundToInt()}", style = MaterialTheme.typography.labelLarge)
                    }
                    Slider(
                        state = connectionsState,
                        onValueChange = { connectionsState.value = it },
                    )
                }
            }

            if (seed.isRetryEditForId == null) {
                TextButton(
                    onClick = { advancedExpanded = !advancedExpanded },
                    modifier = Modifier.align(Alignment.Start),
                ) {
                    Icon(
                        painterResource(if (advancedExpanded) DesignR.drawable.ic_arrow_up else DesignR.drawable.ic_arrow_down),
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(AriaBoostSpacing.Xs))
                    Text(if (advancedExpanded) "Hide advanced options" else "Advanced options")
                }

                AnimatedVisibility(visible = advancedExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md)) {
                        OutlinedTextField(
                            value = mirrorsText,
                            onValueChange = { mirrorsText = it },
                            label = { Text("Mirror URLs (one per line)") },
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = speedLimitKbps,
                            onValueChange = { speedLimitKbps = it.filter(Char::isDigit) },
                            label = { Text("Speed limit (KB/s, empty for unlimited)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                            OutlinedTextField(
                                value = httpUser,
                                onValueChange = { httpUser = it },
                                label = { Text("HTTP username") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = httpPass,
                                onValueChange = { httpPass = it },
                                label = { Text("HTTP password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = cookie,
                            onValueChange = { cookie = it },
                            label = { Text("Cookies") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = referer,
                            onValueChange = { referer = it },
                            label = { Text("Referer") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = userAgent,
                            onValueChange = { userAgent = it },
                            label = { Text("User-Agent") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = customHeaders,
                            onValueChange = { customHeaders = it },
                            label = { Text("Custom headers (Name: value per line)") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = checksum,
                            onValueChange = { checksum = it },
                            label = { Text("SHA-256 checksum (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            Spacer(Modifier.height(AriaBoostSpacing.Sm))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
                Spacer(Modifier.width(AriaBoostSpacing.Sm))
                Box {
                    SplitButtonLayout(
                        leadingButton = {
                            SplitButtonDefaults.LeadingButton(
                                onClick = { buildAndSubmit(startPaused = false) },
                            ) {
                                Text(if (seed.isRetryEditForId != null) "Retry download" else "Start")
                            }
                        },
                        trailingButton = {
                            SplitButtonDefaults.TrailingButton(
                                checked = splitMenuOpen,
                                onCheckedChange = { splitMenuOpen = it },
                            ) {
                                Icon(
                                    painterResource(DesignR.drawable.ic_arrow_down),
                                    contentDescription = "More start options",
                                )
                            }
                        },
                    )
                    DropdownMenu(
                        expanded = splitMenuOpen,
                        onDismissRequest = { splitMenuOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Add paused") },
                            onClick = {
                                splitMenuOpen = false
                                buildAndSubmit(startPaused = true)
                            },
                        )
                    }
                }
            }
        }
    }
}
