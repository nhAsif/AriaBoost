package com.ariaboost.app.feature.downloads

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostCornerRadius
import com.ariaboost.app.common.ui.AriaBoostMonoStyle
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.downloads.AddDownloadRequest
import com.ariaboost.app.component.downloads.DownloadClassifiers
import com.ariaboost.app.component.downloads.DownloadKind
import com.ariaboost.app.component.settings.UserAgentPreset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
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
    var fileName by remember(seed) { mutableStateOf(seed.fileName) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var advancedExpanded by remember(seed, defaultAdvancedExpanded) {
        mutableStateOf(defaultAdvancedExpanded || seed.isEditOptionsForId != null)
    }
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

    val connectionsState = rememberSliderState(
        (seed.connections ?: defaultConnections).coerceIn(1, 32).toFloat(),
        30,
        1f..32f,
    )

    val isFilePayload = seed.payloadBase64 != null &&
        (seed.kind == DownloadKind.TORRENT || seed.kind == DownloadKind.METALINK)
    val isRetryOnly = seed.isRetryEditForId != null

    // Split filename into base name and extension for the expressive 9/3 row
    val dotIndex = fileName.lastIndexOf('.')
    val displayExt = if (dotIndex > 0 && dotIndex < fileName.length - 1) {
        fileName.substring(dotIndex)
    } else {
        ""
    }
    val displayBase = if (displayExt.isNotEmpty()) fileName.substring(0, dotIndex) else fileName

    val fieldColors = OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        unfocusedBorderColor = Color.Transparent,
        focusedBorderColor = MaterialTheme.colorScheme.primary,
    )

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
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = AriaBoostCornerRadius.Xxl,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant, AriaBoostCornerRadius.Full),
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = AriaBoostSpacing.Lg)
                .padding(bottom = AriaBoostSpacing.Xl),
            verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Lg),
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            seed.isRetryEditForId != null -> "Update download URL"
                            seed.isEditOptionsForId != null -> "Edit download settings"
                            seed.isRedownloadWithOptions -> "Redownload with options"
                            seed.kind == DownloadKind.TORRENT && isFilePayload -> "Add torrent file"
                            seed.kind == DownloadKind.METALINK && isFilePayload -> "Add metalink file"
                            seed.kind == DownloadKind.MAGNET -> "Add magnet link"
                            else -> "New download"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (DownloadUtils.isSecureUrl(url)) "HTTPS · ready to connect" else "Paste link or pick options",
                        style = AriaBoostMonoStyle.Sm,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SheetCircleIconButton(
                        iconRes = DesignR.drawable.ic_dns,
                        contentDescription = "Toggle advanced options",
                        onClick = { advancedExpanded = !advancedExpanded },
                    )
                    SheetCircleIconButton(
                        iconRes = DesignR.drawable.ic_paste,
                        contentDescription = "Paste link from clipboard",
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
                    )
                }
            }

            // Download Link Input
            if (!isFilePayload) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Download link",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = url,
                        onValueChange = {
                            url = it
                            errorText = null
                            if (fileName.isBlank() && DownloadUtils.isAllowedScheme(it)) {
                                fileName = DownloadUtils.extractFilenameFromUrl(it)
                            }
                        },
                        placeholder = {
                            Text(
                                "https://example.com/file.zip",
                                style = AriaBoostMonoStyle.Sm,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        textStyle = AriaBoostMonoStyle.Sm.copy(color = MaterialTheme.colorScheme.onSurface),
                        isError = errorText != null,
                        supportingText = errorText?.let { msg -> { Text(msg) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        singleLine = true,
                        shape = AriaBoostCornerRadius.Md,
                        colors = fieldColors,
                        leadingIcon = {
                            Icon(
                                painterResource(DesignR.drawable.ic_link),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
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
                                Icon(
                                    painterResource(DesignR.drawable.ic_content_copy),
                                    contentDescription = "Paste from clipboard",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Filename & Extension Row (9/3 split)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(
                    modifier = Modifier.weight(3f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Save as",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = displayBase,
                        onValueChange = { nextBase ->
                            fileName = if (displayExt.isNotEmpty()) "$nextBase$displayExt" else nextBase
                        },
                        placeholder = { Text("Automatic from server") },
                        singleLine = true,
                        shape = AriaBoostCornerRadius.Md,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Type",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        shape = AriaBoostCornerRadius.Md,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = displayExt.ifBlank { ".file" },
                                style = AriaBoostMonoStyle.Md,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                    }
                }
            }

            QuickExtensionPicker(
                onSelectExtension = { ext ->
                    fileName = DownloadUtils.replaceOrAppendExtension(fileName.ifBlank { "download" }, ext)
                },
            )

            // Destination Storage Card matching ariaboost_add_download_sheet.html
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = AriaBoostCornerRadius.Xl,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AriaBoostSpacing.Lg),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Destination",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${connectionsState.value.roundToInt()} parts",
                            style = AriaBoostMonoStyle.Sm,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = defaultFolderLabel,
                            style = AriaBoostMonoStyle.Sm,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(AriaBoostSpacing.Sm))
                        Surface(
                            onClick = onPickFolder,
                            shape = AriaBoostCornerRadius.Full,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ) {
                            Text(
                                text = "Change",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            if (!isFilePayload && !isRetryOnly) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Parallel parts",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${connectionsState.value.roundToInt()}",
                            style = AriaBoostMonoStyle.Md,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Slider(
                        state = connectionsState,
                        onValueChange = { connectionsState.value = it },
                    )
                }
            }

            // Expressive Option Toggle Chips
            if (!isRetryOnly) {
                Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                    Text(
                        text = "Transfer options",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                        verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                    ) {
                        ExpressiveOptionChip(
                            label = "Advanced method",
                            selected = advanceMethod,
                            onClick = { advanceMethod = !advanceMethod },
                        )
                        ExpressiveOptionChip(
                            label = "Auto-retry",
                            selected = retryEnabled,
                            onClick = { retryEnabled = !retryEnabled },
                        )
                        ExpressiveOptionChip(
                            label = "Wi-Fi only",
                            selected = wifiOnly,
                            leadingIconRes = if (!wifiOnly) DesignR.drawable.ic_wifi else null,
                            onClick = { wifiOnly = !wifiOnly },
                        )
                        ExpressiveOptionChip(
                            label = "Use proxy",
                            selected = useProxy,
                            onClick = { useProxy = !useProxy },
                        )
                        ExpressiveOptionChip(
                            label = "Hidden file",
                            selected = hiddenFile,
                            onClick = { hiddenFile = !hiddenFile },
                        )
                    }
                }

                TextButton(
                    onClick = { advancedExpanded = !advancedExpanded },
                    modifier = Modifier.align(Alignment.Start),
                ) {
                    Icon(
                        painterResource(if (advancedExpanded) DesignR.drawable.ic_expand_less else DesignR.drawable.ic_arrow_down),
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(AriaBoostSpacing.Xs))
                    Text(if (advancedExpanded) "Hide advanced options" else "More advanced options")
                }

                AnimatedVisibility(visible = advancedExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Md)) {
                        OutlinedTextField(
                            value = referer,
                            onValueChange = { referer = it },
                            label = { Text("Referer link (optional)") },
                            singleLine = true,
                            shape = AriaBoostCornerRadius.Md,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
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
                                shape = AriaBoostCornerRadius.Md,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = uploadLimitKbps,
                                onValueChange = { uploadLimitKbps = it.filter(Char::isDigit) },
                                label = { Text("UL limit (KB/s)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = AriaBoostCornerRadius.Md,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        Box {
                            OutlinedTextField(
                                value = userAgentPreset.label,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("User-Agent preset") },
                                shape = AriaBoostCornerRadius.Md,
                                colors = fieldColors,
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
                                shape = AriaBoostCornerRadius.Md,
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }

                        OutlinedTextField(
                            value = mirrorsText,
                            onValueChange = { mirrorsText = it },
                            label = { Text("Mirror URLs (one per line)") },
                            maxLines = 4,
                            shape = AriaBoostCornerRadius.Md,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                            OutlinedTextField(
                                value = httpUser,
                                onValueChange = { httpUser = it },
                                label = { Text("HTTP username") },
                                singleLine = true,
                                shape = AriaBoostCornerRadius.Md,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = httpPass,
                                onValueChange = { httpPass = it },
                                label = { Text("HTTP password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                shape = AriaBoostCornerRadius.Md,
                                colors = fieldColors,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        OutlinedTextField(
                            value = cookie,
                            onValueChange = { cookie = it },
                            label = { Text("Cookies") },
                            singleLine = true,
                            shape = AriaBoostCornerRadius.Md,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = customHeaders,
                            onValueChange = { customHeaders = it },
                            label = { Text("Custom headers (Name: value per line)") },
                            maxLines = 3,
                            shape = AriaBoostCornerRadius.Md,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = decryptionKey,
                            onValueChange = { decryptionKey = it },
                            label = { Text("AES-128 Key (Base64, optional)") },
                            singleLine = true,
                            shape = AriaBoostCornerRadius.Md,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = decryptionIv,
                            onValueChange = { decryptionIv = it },
                            label = { Text("AES-128 IV (Base64, optional)") },
                            singleLine = true,
                            shape = AriaBoostCornerRadius.Md,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = checksum,
                            onValueChange = { checksum = it },
                            label = { Text("SHA-256 checksum (optional)") },
                            singleLine = true,
                            shape = AriaBoostCornerRadius.Md,
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Bottom Action Bar matching ariaboost_add_download_sheet.html: Cancel on left, Queue + Start now on right
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = AriaBoostSpacing.Xs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onDismiss,
                    shape = AriaBoostCornerRadius.Full,
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelLarge)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                ) {
                    Surface(
                        onClick = { buildAndSubmit(startPaused = true) },
                        shape = AriaBoostCornerRadius.Full,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ) {
                        Text(
                            text = "Queue",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
                    Button(
                        onClick = { buildAndSubmit(startPaused = false) },
                        shape = AriaBoostCornerRadius.Full,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Text(
                            text = when {
                                seed.isRetryEditForId != null -> "Retry download"
                                seed.isEditOptionsForId != null -> "Save changes"
                                else -> "Start now"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetCircleIconButton(
    iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = AriaBoostCornerRadius.Full,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(40.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun ExpressiveOptionChip(
    label: String,
    selected: Boolean,
    leadingIconRes: Int? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = AriaBoostCornerRadius.Full,
        color = if (selected) {
            MaterialTheme.colorScheme.secondaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        contentColor = if (selected) {
            MaterialTheme.colorScheme.onSecondaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        },
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (selected) {
                Icon(
                    painterResource(DesignR.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            } else if (leadingIconRes != null) {
                Icon(
                    painterResource(leadingIconRes),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
            )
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
            .clip(AriaBoostCornerRadius.Default)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Spacer(Modifier.width(AriaBoostSpacing.Sm))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
