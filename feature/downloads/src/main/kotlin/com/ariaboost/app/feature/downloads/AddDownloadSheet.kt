package com.ariaboost.app.feature.downloads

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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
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
import com.ariaboost.app.component.downloads.AddDownloadRequest
import com.ariaboost.app.component.downloads.DownloadKind
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.DownloadClassifiers
import com.ariaboost.app.component.settings.UserAgentPreset
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddDownloadSheet(
    seed: AddSheetSeed,
    defaultConnections: Int,
    defaultFolderLabel: String,
    defaultSafUri: String?,
    defaultAdvancedExpanded: Boolean = false,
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
    var urlExpanded by remember(seed) { mutableStateOf(seed.url.isBlank() || seed.isRetryEditForId != null) }
    var fileName by remember(seed) { mutableStateOf(seed.fileName) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var advancedExpanded by remember(seed, defaultAdvancedExpanded) { mutableStateOf(defaultAdvancedExpanded || seed.isEditOptionsForId != null) }
    var mirrorsText by remember { mutableStateOf("") }
    var speedLimitKbps by remember(seed) { mutableStateOf(seed.maxSpeedKbps) }
    var uploadLimitKbps by remember(seed) { mutableStateOf(seed.uploadLimitKbps) }
    var referer by remember(seed) { mutableStateOf(seed.referer) }
    var userAgentPreset by remember(seed) {
        mutableStateOf(runCatching { UserAgentPreset.valueOf(seed.userAgentPresetName) }.getOrDefault(UserAgentPreset.DEFAULT))
    }
    var userAgent by remember { mutableStateOf("") }
    var uaMenuOpen by remember { mutableStateOf(false) }
    var cookie by remember { mutableStateOf("") }
    var httpUser by remember { mutableStateOf("") }
    var httpPass by remember { mutableStateOf("") }
    var customHeaders by remember { mutableStateOf("") }
    var checksum by remember { mutableStateOf("") }
    var decryptionKey by remember(seed) { mutableStateOf(seed.decryptionKeyBase64) }
    var decryptionIv by remember(seed) { mutableStateOf(seed.decryptionIvBase64) }
    var wifiOnly by remember(seed) { mutableStateOf(seed.wifiOnly) }
    var retryEnabled by remember(seed) { mutableStateOf(seed.retryEnabled) }
    var useProxy by remember(seed) { mutableStateOf(seed.useProxy) }
    var hiddenFile by remember(seed) { mutableStateOf(seed.hiddenFile) }
    var advanceMethod by remember(seed) { mutableStateOf(seed.advanceMethod) }
    var sequential by remember(seed) { mutableStateOf(seed.sequential) }
    var firstLastPieces by remember(seed) { mutableStateOf(seed.firstLastPieces) }
    var disableFileMove by remember(seed) { mutableStateOf(seed.disableFileMove) }
    var useSystemDownloader by remember(seed) { mutableStateOf(seed.useSystemDownloader) }
    var usePageTitle by remember(seed) { mutableStateOf(seed.usePageTitle) }
    var splitMenuOpen by remember { mutableStateOf(false) }

    val connectionsState = rememberSliderState(
        (seed.connections ?: defaultConnections).coerceIn(1, 32).toFloat(),
        30,
        1f..32f,
    )

    val isFilePayload = seed.payloadBase64 != null &&
        (seed.kind == DownloadKind.TORRENT || seed.kind == DownloadKind.METALINK)
    val isRetryOnly = seed.isRetryEditForId != null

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
        val resolvedUa = if (userAgentPreset == UserAgentPreset.CUSTOM) userAgent.trim() else userAgentPreset.userAgent
        val req = AddDownloadRequest(
            url = url.trim(),
            mirrors = mirrorsText.lines().map { it.trim() }.filter { it.isNotEmpty() },
            fileName = fileName.trim(),
            saveDir = seed.saveDir,
            safTreeUri = defaultSafUri,
            connections = connectionsState.value.roundToInt().coerceIn(1, 32),
            maxSpeedBytesPerSec = (speedLimitKbps.toLongOrNull() ?: 0L).coerceAtLeast(0L) * 1024L,
            uploadLimitBytesPerSec = (uploadLimitKbps.toLongOrNull() ?: 0L).coerceAtLeast(0L) * 1024L,
            headers = customHeaders.lines().map { it.trim() }.filter { it.contains(':') },
            cookie = cookie.trim(),
            referer = referer.trim(),
            userAgent = resolvedUa,
            userAgentPreset = userAgentPreset.name,
            httpUser = httpUser.trim(),
            httpPass = httpPass,
            startPaused = startPaused,
            kind = resolvedKind,
            payloadBase64 = seed.payloadBase64,
            checksum = checksum.trim(),
            retryEnabled = retryEnabled,
            useProxy = useProxy,
            wifiOnly = wifiOnly,
            hiddenFile = hiddenFile,
            disableFileMove = disableFileMove,
            useSystemDownloader = useSystemDownloader,
            advanceMethod = advanceMethod,
            sequential = sequential,
            firstLastPieces = firstLastPieces,
            usePageTitle = usePageTitle,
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
                    seed.isEditOptionsForId != null -> "Edit download settings"
                    seed.isRedownloadWithOptions -> "Redownload with options"
                    seed.kind == DownloadKind.TORRENT && isFilePayload -> "Add torrent file"
                    seed.kind == DownloadKind.METALINK && isFilePayload -> "Add metalink file"
                    seed.kind == DownloadKind.MAGNET -> "Add magnet link"
                    else -> "Add download"
                },
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )

            if (!isFilePayload) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val secure = DownloadUtils.isSecureUrl(url)
                    Text(
                        text = if (url.isNotBlank() && secure) "Link (Secure)" else "Link",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (url.isNotBlank() && secure) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { urlExpanded = !urlExpanded }) {
                        Text(if (urlExpanded) "Collapse" else "Expand")
                    }
                }
                if (urlExpanded) {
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
            }

            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text("Save as") },
                placeholder = { Text("Automatic from server") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            QuickExtensionPicker(
                onSelectExtension = { ext ->
                    fileName = DownloadUtils.replaceOrAppendExtension(fileName.ifBlank { "download" }, ext)
                },
            )

            if (!isRetryOnly) {
                OutlinedTextField(
                    value = referer,
                    onValueChange = { referer = it },
                    label = { Text("Referer link (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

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

            if (!isFilePayload && !isRetryOnly) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Parts / connections", style = MaterialTheme.typography.labelLarge)
                        Text("${connectionsState.value.roundToInt()}", style = MaterialTheme.typography.labelLarge)
                    }
                    Slider(
                        state = connectionsState,
                        onValueChange = { connectionsState.value = it },
                    )
                }
            }

            if (!isRetryOnly) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                ) {
                    FilterChip(selected = wifiOnly, onClick = { wifiOnly = !wifiOnly }, label = { Text("Wi-Fi only") })
                    FilterChip(selected = retryEnabled, onClick = { retryEnabled = !retryEnabled }, label = { Text("Retry") })
                    FilterChip(selected = hiddenFile, onClick = { hiddenFile = !hiddenFile }, label = { Text("Hidden") })
                }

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
                        EditorCheckboxRow("Advance download method", advanceMethod) { advanceMethod = it }
                        EditorCheckboxRow("Use proxy", useProxy) { useProxy = it }
                        EditorCheckboxRow("Use webpage title", usePageTitle) { usePageTitle = it }
                        EditorCheckboxRow("Sequential download", sequential) { sequential = it }
                        EditorCheckboxRow("First & last pieces first", firstLastPieces) { firstLastPieces = it }
                        EditorCheckboxRow("Disable file move", disableFileMove) { disableFileMove = it }
                        EditorCheckboxRow("Use system DownloadManager", useSystemDownloader) { useSystemDownloader = it }

                        Row(horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                            OutlinedTextField(
                                value = speedLimitKbps,
                                onValueChange = { speedLimitKbps = it.filter(Char::isDigit) },
                                label = { Text("DL limit (KB/s)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = uploadLimitKbps,
                                onValueChange = { uploadLimitKbps = it.filter(Char::isDigit) },
                                label = { Text("UL limit (KB/s)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Box {
                            OutlinedTextField(
                                value = userAgentPreset.label,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("User-Agent preset") },
                                trailingIcon = {
                                    IconButton(onClick = { uaMenuOpen = true }) {
                                        Icon(painterResource(DesignR.drawable.ic_arrow_down), contentDescription = "Choose User-Agent")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().clickable { uaMenuOpen = true },
                            )
                            DropdownMenu(expanded = uaMenuOpen, onDismissRequest = { uaMenuOpen = false }) {
                                UserAgentPreset.entries.forEach { preset ->
                                    DropdownMenuItem(
                                        text = { Text(preset.label) },
                                        onClick = {
                                            userAgentPreset = preset
                                            uaMenuOpen = false
                                        },
                                    )
                                }
                            }
                        }
                        if (userAgentPreset == UserAgentPreset.CUSTOM) {
                            OutlinedTextField(
                                value = userAgent,
                                onValueChange = { userAgent = it },
                                label = { Text("Custom User-Agent") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        OutlinedTextField(
                            value = mirrorsText,
                            onValueChange = { mirrorsText = it },
                            label = { Text("Mirror URLs (one per line)") },
                            maxLines = 4,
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
                            value = customHeaders,
                            onValueChange = { customHeaders = it },
                            label = { Text("Custom headers (Name: value per line)") },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = decryptionKey,
                            onValueChange = { decryptionKey = it },
                            label = { Text("AES-128 Key (Base64, optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = decryptionIv,
                            onValueChange = { decryptionIv = it },
                            label = { Text("AES-128 IV (Base64, optional)") },
                            singleLine = true,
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
                                Text(
                                    when {
                                        seed.isRetryEditForId != null -> "Retry download"
                                        seed.isEditOptionsForId != null -> "Save changes"
                                        else -> "Start"
                                    },
                                )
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

@Composable
private fun EditorCheckboxRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Spacer(Modifier.width(AriaBoostSpacing.Sm))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
