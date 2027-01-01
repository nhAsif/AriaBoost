package com.ariaboost.app.feature.browser

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariaboost.app.common.ui.AriaBoostMonoFamily
import com.ariaboost.app.common.ui.R as UiR
import com.ariaboost.app.component.browser.HistoryStackItem
import com.ariaboost.app.component.browser.QrCodeHelper
import com.ariaboost.app.component.browser.WebWorkerSnapshot
import com.ariaboost.app.component.settings.BrowserRenderingMode

@Composable
fun FindInPageBar(
    query: String,
    matchIndex: Int,
    matchCount: Int,
    onQueryChange: (String) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f).padding(horizontal = 6.dp),
                decorationBox = { inner ->
                    if (query.isEmpty()) {
                        Text(
                            "Find in page...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    inner()
                },
            )
            Text(
                text = if (query.isEmpty()) "" else "$matchIndex/$matchCount",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            IconButton(onClick = onPrev) {
                Icon(painterResource(UiR.drawable.ic_arrow_up), contentDescription = "Previous match")
            }
            IconButton(onClick = onNext) {
                Icon(painterResource(UiR.drawable.ic_arrow_down), contentDescription = "Next match")
            }
            IconButton(onClick = onClose) {
                Icon(painterResource(UiR.drawable.ic_close), contentDescription = "Close find")
            }
        }
    }
}

@Composable
fun UrlStackDialog(
    items: List<HistoryStackItem>,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("URL stack") },
        text = {
            if (items.isEmpty()) {
                Text("No navigation history in this tab yet.")
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(items, key = { it.index }) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(item.index) }
                                .padding(vertical = 8.dp),
                        ) {
                            Text(
                                text = (if (item.isCurrent) "• " else "") + item.title.ifBlank { item.url },
                                fontWeight = if (item.isCurrent) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = item.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun PageSourceDialog(
    title: String,
    source: String,
    onCopy: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            val truncated = if (source.length > 60_000) source.take(60_000) + "\n<!-- truncated -->" else source
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .horizontalScroll(rememberScrollState()),
            ) {
                Text(
                    text = truncated.ifBlank { "(empty)" },
                    fontFamily = AriaBoostMonoFamily,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                )
            }
        },
        confirmButton = {
            Button(onClick = onCopy) { Text("Copy") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
fun TextSizeDialog(
    currentPercent: Int,
    onApply: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var value by remember(currentPercent) { mutableFloatStateOf(currentPercent.toFloat()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Text size (${value.toInt()}%)") },
        text = {
            Column {
                Text(
                    text = "Preview text scales live with your chosen percentage.",
                    fontSize = (14f * (value / 100f)).coerceIn(9f, 30f).sp,
                )
                Spacer(Modifier.height(12.dp))
                Slider(
                    value = value,
                    onValueChange = { value = it },
                    valueRange = 50f..200f,
                    steps = 14,
                )
            }
        },
        confirmButton = {
            Button(onClick = { onApply(value.toInt()) }) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun RenderingModeDialog(
    current: BrowserRenderingMode,
    onSelect: (BrowserRenderingMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rendering mode") },
        text = {
            Column {
                BrowserRenderingMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(mode) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = mode == current, onClick = { onSelect(mode) })
                        Text(mode.label, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun TextEncodingDialog(
    current: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val encodings = listOf("UTF-8", "ISO-8859-1", "Windows-1252", "Shift_JIS", "EUC-KR", "GBK", "Big5")
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Text encoding") },
        text = {
            Column {
                encodings.forEach { enc ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(enc) }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = enc.equals(current, ignoreCase = true), onClick = { onSelect(enc) })
                        Text(enc, modifier = Modifier.padding(start = 8.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
fun SavePdfDialog(
    suggestedTitle: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(suggestedTitle) {
        mutableStateOf(
            suggestedTitle.replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim().ifBlank { "webpage" },
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save page as PDF") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("File name") },
                singleLine = true,
                suffix = { Text(".pdf") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(name.trim().ifBlank { "webpage" }) }) {
                Text("Save PDF")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WebWorkersBottomSheet(
    workers: List<WebWorkerSnapshot>,
    onCloseTab: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
        ) {
            Text("Active Web Workers", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            if (workers.isEmpty()) {
                Text("No tabs with active Web Workers reported.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                workers.forEach { w ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(w.tabTitle, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Medium)
                            Text("${w.workerCount} worker(s) · ${w.url}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { onCloseTab(w.tabId) }) {
                            Text("Close tab", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
fun QrScannerDialog(
    onDecoded: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var statusText by remember { mutableStateOf("Pick an image or take a photo containing a QR code.") }
    var decodedValue by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val bitmap = runCatching {
                context.contentResolver.openInputStream(uri)?.use(BitmapFactory::decodeStream)
            }.getOrNull()
            if (bitmap == null) {
                statusText = "Could not load selected image."
            } else {
                val result = QrCodeHelper.decodeBitmap(bitmap)
                if (result != null) {
                    decodedValue = result
                    statusText = "Decoded: $result"
                } else {
                    statusText = "No QR code or barcode found in image."
                }
            }
        }
    }

    val cameraPreview = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) {
            val result = QrCodeHelper.decodeBitmap(bitmap)
            if (result != null) {
                decodedValue = result
                statusText = "Decoded: $result"
            } else {
                statusText = "No QR code found in captured photo."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("QR code scanner") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(statusText, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { cameraPreview.launch(null) }) {
                        Text("Camera")
                    }
                    TextButton(onClick = { imagePicker.launch("image/*") }) {
                        Text("Gallery")
                    }
                }
            }
        },
        confirmButton = {
            if (decodedValue != null) {
                Button(onClick = { onDecoded(decodedValue!!) }) {
                    Text("Open")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
