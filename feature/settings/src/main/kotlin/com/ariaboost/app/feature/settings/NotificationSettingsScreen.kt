package com.ariaboost.app.feature.settings

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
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

private enum class RingtoneTarget {
    START,
    ERROR,
    COMPLETE,
    COMPLETE_ALL,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NotificationSettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onOpenOptOuts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var activeRingtoneTarget by remember { mutableStateOf<RingtoneTarget?>(null) }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            val uriStr = uri?.toString().orEmpty()
            when (activeRingtoneTarget) {
                RingtoneTarget.START -> onUpdateSettings { it.copy(soundRingtoneStart = uriStr) }
                RingtoneTarget.ERROR -> onUpdateSettings { it.copy(soundRingtoneError = uriStr) }
                RingtoneTarget.COMPLETE -> onUpdateSettings { it.copy(soundRingtoneComplete = uriStr) }
                RingtoneTarget.COMPLETE_ALL -> onUpdateSettings { it.copy(soundRingtoneCompleteAll = uriStr) }
                null -> Unit
            }
        }
        activeRingtoneTarget = null
    }

    fun pickRingtone(target: RingtoneTarget, currentUri: String) {
        activeRingtoneTarget = target
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            if (currentUri.isNotBlank()) {
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(currentUri))
            }
        }
        ringtoneLauncher.launch(intent)
    }

    fun ringtoneTitle(uriStr: String): String {
        if (uriStr.isBlank()) return "Silent"
        return runCatching {
            RingtoneManager.getRingtone(context, Uri.parse(uriStr))?.getTitle(context)
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: uriStr
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Notifications") },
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
            SectionTitle("General")
            SwitchRow(
                title = "Download notifications",
                summary = "Show active, completed, and error notifications",
                checked = settings.notificationsEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(notificationsEnabled = v) } },
            )
            SwitchRow(
                title = "Suppress progress when screen is off",
                summary = "Saves battery while keeping the download service alive",
                checked = settings.suppressProgressWhenScreenOff,
                onCheckedChange = { v -> onUpdateSettings { it.copy(suppressProgressWhenScreenOff = v) } },
            )
            SwitchRow(
                title = "Hide from lock screen",
                summary = "Marks notifications as secret on the lock screen",
                checked = settings.hideNotificationsLockScreen,
                onCheckedChange = { v ->
                    onUpdateSettings {
                        it.copy(
                            hideNotificationsLockScreen = v,
                            showNotificationsLockScreenSilently = if (v) false else it.showNotificationsLockScreenSilently,
                        )
                    }
                },
            )
            SwitchRow(
                title = "Show silently on lock screen",
                summary = "Public visibility without sound or vibration",
                checked = settings.showNotificationsLockScreenSilently,
                onCheckedChange = { v ->
                    onUpdateSettings {
                        it.copy(
                            showNotificationsLockScreenSilently = v,
                            hideNotificationsLockScreen = if (v) false else it.hideNotificationsLockScreen,
                        )
                    }
                },
            )
            SwitchRow(
                title = "Remove from Recents on Exit",
                summary = "Exit action removes task from Recents on Android 10+",
                checked = settings.closeAppOnExitClick,
                onCheckedChange = { v -> onUpdateSettings { it.copy(closeAppOnExitClick = v) } },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            SectionTitle("Display")
            SwitchRow(
                title = "Show progress bar",
                summary = "Display determinate or indeterminate progress in notification",
                checked = settings.showProgressBarInNotification,
                enabled = settings.notificationsEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(showProgressBarInNotification = v) } },
            )
            SwitchRow(
                title = "Show action buttons",
                summary = "Show Pause/Resume and Exit actions",
                checked = settings.showActionButtonsInNotification,
                enabled = settings.notificationsEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(showActionButtonsInNotification = v) } },
            )
            SwitchRow(
                title = "Combine notifications",
                summary = "Group download status into a single summary notification",
                checked = settings.combineNotifications,
                enabled = settings.notificationsEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(combineNotifications = v) } },
            )
            SwitchRow(
                title = "Detailed mode (T / D / Q / F / P / E)",
                summary = "Show Total, Downloading, Queued, Finished, Paused, and Errored counts",
                checked = settings.combineNotificationsDetailed,
                enabled = settings.notificationsEnabled && settings.combineNotifications,
                onCheckedChange = { v -> onUpdateSettings { it.copy(combineNotificationsDetailed = v) } },
            )
            SwitchRow(
                title = "Filename in title when 1 active",
                summary = "Show the active filename as the combined notification title",
                checked = settings.combineNotificationsShowFilename,
                enabled = settings.notificationsEnabled && settings.combineNotifications,
                onCheckedChange = { v -> onUpdateSettings { it.copy(combineNotificationsShowFilename = v) } },
            )
            SwitchRow(
                title = "Auto-clear after completion",
                summary = "Skip keeping finished notifications in the shade",
                checked = settings.autoClearNotifications,
                enabled = settings.notificationsEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(autoClearNotifications = v) } },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            SectionTitle("Toasts")
            SwitchRow(
                title = "Disable added/started toasts",
                summary = "Hide toast messages when downloads are added or started",
                checked = settings.disableToastDownloadAddedStarted,
                onCheckedChange = { v -> onUpdateSettings { it.copy(disableToastDownloadAddedStarted = v) } },
            )
            SwitchRow(
                title = "Show toast on error",
                summary = "Display a short toast when a download fails",
                checked = settings.showToastOnError,
                onCheckedChange = { v -> onUpdateSettings { it.copy(showToastOnError = v) } },
            )
            SwitchRow(
                title = "Show toast on completion",
                summary = "Display a short toast when a download finishes",
                checked = settings.showToastOnComplete,
                onCheckedChange = { v -> onUpdateSettings { it.copy(showToastOnComplete = v) } },
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            SectionTitle("Sound")
            SwitchRow(
                title = "Play sound",
                summary = "Play custom notification tones for download events",
                checked = settings.soundEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(soundEnabled = v) } },
            )
            if (settings.soundEnabled) {
                ListItem(
                    onClick = { pickRingtone(RingtoneTarget.START, settings.soundRingtoneStart) },
                    supportingContent = { Text(ringtoneTitle(settings.soundRingtoneStart)) },
                ) { Text("Download starts ringtone") }
                ListItem(
                    onClick = { pickRingtone(RingtoneTarget.ERROR, settings.soundRingtoneError) },
                    supportingContent = { Text(ringtoneTitle(settings.soundRingtoneError)) },
                ) { Text("Download error ringtone") }
                ListItem(
                    onClick = { pickRingtone(RingtoneTarget.COMPLETE, settings.soundRingtoneComplete) },
                    supportingContent = { Text(ringtoneTitle(settings.soundRingtoneComplete)) },
                ) { Text("Download complete ringtone") }
                ListItem(
                    onClick = { pickRingtone(RingtoneTarget.COMPLETE_ALL, settings.soundRingtoneCompleteAll) },
                    supportingContent = { Text(ringtoneTitle(settings.soundRingtoneCompleteAll)) },
                ) { Text("All downloads complete ringtone") }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            SectionTitle("Vibration")
            SwitchRow(
                title = "Enable vibration",
                summary = "Vibrate with custom duration per event",
                checked = settings.vibrationEnabled,
                onCheckedChange = { v -> onUpdateSettings { it.copy(vibrationEnabled = v) } },
            )
            if (settings.vibrationEnabled) {
                DurationSlider(
                    title = "Download starts",
                    valueMs = settings.vibrateStartMs,
                    onValueChange = { v -> onUpdateSettings { it.copy(vibrateStartMs = v) } },
                )
                DurationSlider(
                    title = "Download errors",
                    valueMs = settings.vibrateErrorMs,
                    onValueChange = { v -> onUpdateSettings { it.copy(vibrateErrorMs = v) } },
                )
                DurationSlider(
                    title = "Download complete",
                    valueMs = settings.vibrateCompleteMs,
                    onValueChange = { v -> onUpdateSettings { it.copy(vibrateCompleteMs = v) } },
                )
                DurationSlider(
                    title = "All downloads complete",
                    valueMs = settings.vibrateCompleteAllMs,
                    onValueChange = { v -> onUpdateSettings { it.copy(vibrateCompleteAllMs = v) } },
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            SectionTitle("Opt-outs")
            val mutedCount = settings.mutedTaskIds().size + settings.mutedCategories().size
            ListItem(
                onClick = onOpenOptOuts,
                supportingContent = {
                    Text(if (mutedCount == 0) "No muted tasks or categories" else "$mutedCount muted entry(ies)")
                },
            ) { Text("Notification opt-outs manager") }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmallEmphasized,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(
            start = AriaBoostSpacing.Lg,
            end = AriaBoostSpacing.Lg,
            top = AriaBoostSpacing.Md,
            bottom = AriaBoostSpacing.Xs,
        ),
    )
}

@Composable
private fun SwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListItem(
        onClick = if (enabled) ({ onCheckedChange(!checked) }) else ({}),
        supportingContent = { Text(summary) },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled,
            )
        },
    ) { Text(title) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DurationSlider(
    title: String,
    valueMs: Int,
    onValueChange: (Int) -> Unit,
) {
    val sliderState = rememberSliderState(
        valueMs.toFloat().coerceIn(0f, 100f),
        9,
        0f..100f,
    )
    LaunchedEffect(valueMs) {
        val target = valueMs.toFloat().coerceIn(0f, 100f)
        if (sliderState.value != target) {
            sliderState.value = target
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
    ) {
        Text("$title: ${valueMs} ms", style = MaterialTheme.typography.bodyMedium)
        Slider(
            state = sliderState,
            onValueChange = {
                sliderState.value = it
                onValueChange((it / 10f).toInt() * 10)
            },
        )
    }
}
