package com.ariaboost.app.feature.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.component.settings.AppSettings
import com.ariaboost.app.component.settings.OverlayHorizontalAlign
import com.ariaboost.app.component.settings.OverlayVerticalAlign
import com.ariaboost.app.component.system.OverlayProgressController

private val overlayFieldOptions = listOf(
    "FILE_NAME" to "Filename",
    "PERCENT" to "Percent",
    "SPEED" to "Speed",
    "ETA" to "ETA",
    "SIZE" to "Size",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun OverlaySettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val previewController = remember { OverlayProgressController(context) }
    var textColor by remember(settings.overlayTextColorHex) { mutableStateOf(settings.overlayTextColorHex) }
    var bgColor by remember(settings.overlayBackgroundColorHex) { mutableStateOf(settings.overlayBackgroundColorHex) }
    var barColor by remember(settings.overlayProgressBarColorHex) { mutableStateOf(settings.overlayProgressBarColorHex) }

    DisposableEffect(Unit) {
        onDispose { previewController.hide() }
    }

    fun ensurePermissionAndToggle(enabled: Boolean) {
        if (enabled && !Settings.canDrawOverlays(context)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}"),
            )
            runCatching { context.startActivity(intent) }
            return
        }
        onUpdateSettings { it.copy(overlayEnabled = enabled) }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Overlay progress window") },
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(DesignR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
        ) {
            ListItem(
                onClick = { ensurePermissionAndToggle(!settings.overlayEnabled) },
                supportingContent = {
                    Text(
                        if (Settings.canDrawOverlays(context)) {
                            "Show a floating progress box on top of other apps"
                        } else {
                            "Requires Display over other apps permission"
                        },
                    )
                },
                trailingContent = {
                    Switch(
                        checked = settings.overlayEnabled,
                        onCheckedChange = ::ensurePermissionAndToggle,
                    )
                },
            ) { Text("Enable overlay window") }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                Button(
                    onClick = {
                        if (!Settings.canDrawOverlays(context)) {
                            ensurePermissionAndToggle(true)
                        } else {
                            val updated = settings.copy(
                                overlayTextColorHex = textColor,
                                overlayBackgroundColorHex = bgColor,
                                overlayProgressBarColorHex = barColor,
                            )
                            onUpdateSettings { updated }
                            previewController.showPreview(updated)
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Apply & preview") }
                OutlinedButton(
                    onClick = { previewController.hide() },
                    modifier = Modifier.weight(1f),
                ) { Text("Hide preview") }
            }

            ListItem(
                onClick = { onUpdateSettings { it.copy(overlayCombineNotifications = !it.overlayCombineNotifications) } },
                supportingContent = { Text("Combine multiple downloads into a single overlay box") },
                trailingContent = {
                    Switch(
                        checked = settings.overlayCombineNotifications,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(overlayCombineNotifications = v) } },
                    )
                },
            ) { Text("Combine downloads") }

            ListItem(
                onClick = { onUpdateSettings { it.copy(overlayDraggable = !it.overlayDraggable) } },
                supportingContent = { Text("Allow dragging the overlay box to reposition it") },
                trailingContent = {
                    Switch(
                        checked = settings.overlayDraggable,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(overlayDraggable = v) } },
                    )
                },
            ) { Text("Draggable overlay") }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            Text(
                "Information shown",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            )
            val selectedFields = settings.overlayInfoFields()
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                overlayFieldOptions.forEach { (key, label) ->
                    val checked = key in selectedFields
                    FilterChip(
                        selected = checked,
                        onClick = {
                            val next = if (checked) selectedFields - key else selectedFields + key
                            onUpdateSettings {
                                it.copy(overlayInfoFieldsCsv = next.ifEmpty { setOf("PERCENT") }.joinToString(","))
                            }
                        },
                        label = { Text(label) },
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            Text(
                "Size & text",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            )
            OverlaySliderRow("Width", "${settings.overlayWidthDp} dp", settings.overlayWidthDp.toFloat(), 40f..320f) { v ->
                onUpdateSettings { it.copy(overlayWidthDp = v.toInt()) }
            }
            OverlaySliderRow("Height", "${settings.overlayHeightDp} dp", settings.overlayHeightDp.toFloat(), 20f..140f) { v ->
                onUpdateSettings { it.copy(overlayHeightDp = v.toInt()) }
            }
            OverlaySliderRow("Text size", "${settings.overlayTextSizeSp} sp", settings.overlayTextSizeSp.toFloat(), 8f..24f) { v ->
                onUpdateSettings { it.copy(overlayTextSizeSp = v.toInt()) }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            Text(
                "Colors (ARGB hex)",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            )
            OutlinedTextField(
                value = textColor,
                onValueChange = {
                    textColor = it
                    onUpdateSettings { s -> s.copy(overlayTextColorHex = it) }
                },
                label = { Text("Text color") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            )
            OutlinedTextField(
                value = bgColor,
                onValueChange = {
                    bgColor = it
                    onUpdateSettings { s -> s.copy(overlayBackgroundColorHex = it) }
                },
                label = { Text("Background color") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            )
            OutlinedTextField(
                value = barColor,
                onValueChange = {
                    barColor = it
                    onUpdateSettings { s -> s.copy(overlayProgressBarColorHex = it) }
                },
                label = { Text("Progress bar color") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            Text(
                "Position & offsets",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                OverlayHorizontalAlign.entries.forEach { align ->
                    FilterChip(
                        selected = settings.overlayHorizontalAlign == align,
                        onClick = { onUpdateSettings { it.copy(overlayHorizontalAlign = align) } },
                        label = { Text(align.label) },
                    )
                }
            }
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
                horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                OverlayVerticalAlign.entries.forEach { align ->
                    FilterChip(
                        selected = settings.overlayVerticalAlign == align,
                        onClick = { onUpdateSettings { it.copy(overlayVerticalAlign = align) } },
                        label = { Text(align.label) },
                    )
                }
            }
            OverlaySliderRow("Horizontal offset", "${settings.overlayHorizontalOffsetPx} px", settings.overlayHorizontalOffsetPx.toFloat(), 0f..500f) { v ->
                onUpdateSettings { it.copy(overlayHorizontalOffsetPx = v.toInt()) }
            }
            OverlaySliderRow("Vertical offset", "${settings.overlayVerticalOffsetPx} px", settings.overlayVerticalOffsetPx.toFloat(), 0f..500f) { v ->
                onUpdateSettings { it.copy(overlayVerticalOffsetPx = v.toInt()) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OverlaySliderRow(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    val coerced = value.coerceIn(range.start, range.endInclusive)
    val sliderState = rememberSliderState(
        coerced,
        0,
        range,
    )
    LaunchedEffect(coerced) {
        if (sliderState.value != coerced) {
            sliderState.value = coerced
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
    ) {
        Text("$title: $valueLabel", style = MaterialTheme.typography.bodyMedium)
        Slider(
            state = sliderState,
            onValueChange = {
                sliderState.value = it
                onValueChange(it)
            },
        )
    }
}
