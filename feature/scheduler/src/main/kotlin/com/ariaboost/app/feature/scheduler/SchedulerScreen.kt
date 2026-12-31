package com.ariaboost.app.feature.scheduler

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDialog
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.component.downloads.ScheduleConfigEntity
import com.ariaboost.app.component.scheduler.RecurrenceCalculator
import com.ariaboost.app.component.scheduler.SchedulerAlarmManager
import com.ariaboost.app.component.scheduler.toRecurrence
import com.ariaboost.app.component.settings.AppSettings
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SchedulerScreen(
    config: ScheduleConfigEntity,
    settings: AppSettings,
    scheduledCount: Int,
    onBack: () -> Unit,
    onSaveConfig: (ScheduleConfigEntity) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showRecurrence by remember { mutableStateOf(false) }
    var showTroubleshoot by remember { mutableStateOf(false) }
    var editingRetry by remember { mutableStateOf(false) }
    var editingSpeed by remember { mutableStateOf(false) }
    var pickingStartTime by remember { mutableStateOf(false) }
    var pickingStopTime by remember { mutableStateOf(false) }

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
            onSaveConfig(config.copy(ringtoneUri = uri?.toString().orEmpty(), updatedAt = System.currentTimeMillis()))
        }
    }

    val nextTriggerText = remember(config) {
        if (!config.enabled) "Disabled"
        else {
            val nextMs = RecurrenceCalculator.nextTriggerEpochMs(config.toRecurrence(), System.currentTimeMillis())
            if (nextMs == null) "No upcoming runs"
            else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(nextMs))
        }
    }

    fun formatTime(hour: Int, minute: Int): String =
        String.format(Locale.US, "%02d:%02d", hour.coerceIn(0, 23), minute.coerceIn(0, 59))

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Scheduler") },
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(DesignR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { showTroubleshoot = true }) {
                        Text("Help")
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
                onClick = { onSaveConfig(config.copy(enabled = !config.enabled, updatedAt = System.currentTimeMillis())) },
                supportingContent = { Text("Next run: $nextTriggerText ($scheduledCount scheduled task(s))") },
                trailingContent = {
                    Switch(
                        checked = config.enabled,
                        onCheckedChange = { checked ->
                            onSaveConfig(config.copy(enabled = checked, updatedAt = System.currentTimeMillis()))
                        },
                    )
                },
            ) { Text("Enable scheduler") }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !SchedulerAlarmManager.canScheduleExactAlarms(context)) {
                ListItem(
                    onClick = {
                        runCatching { context.startActivity(SchedulerAlarmManager.exactAlarmSettingsIntent(context)) }
                    },
                    supportingContent = { Text("Tap to grant exact alarm permission for on-time runs") },
                ) { Text("Exact alarm permission missing", color = MaterialTheme.colorScheme.error) }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            Text(
                "Timing",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            )
            ListItem(
                onClick = { pickingStartTime = true },
                supportingContent = { Text(formatTime(config.startHour, config.startMinute)) },
            ) { Text("Start time") }

            ListItem(
                onClick = { onSaveConfig(config.copy(stopEnabled = !config.stopEnabled, updatedAt = System.currentTimeMillis())) },
                supportingContent = { Text("Automatically pause scheduled tasks at stop time") },
                trailingContent = {
                    Switch(
                        checked = config.stopEnabled,
                        onCheckedChange = { checked ->
                            onSaveConfig(config.copy(stopEnabled = checked, updatedAt = System.currentTimeMillis()))
                        },
                    )
                },
            ) { Text("Enable stop time") }

            if (config.stopEnabled) {
                ListItem(
                    onClick = { pickingStopTime = true },
                    supportingContent = { Text(formatTime(config.stopHour, config.stopMinute)) },
                ) { Text("Stop time") }
            }

            ListItem(
                onClick = { showRecurrence = true },
                supportingContent = { Text("${config.toRecurrence().type.label} • every ${config.interval}") },
            ) { Text("Recurrence") }

            ListItem(
                onClick = { onSaveConfig(config.copy(useAlarmClock = !config.useAlarmClock, updatedAt = System.currentTimeMillis())) },
                supportingContent = { Text("More reliable wake-up on aggressive battery savers") },
                trailingContent = {
                    Switch(
                        checked = config.useAlarmClock,
                        onCheckedChange = { checked ->
                            onSaveConfig(config.copy(useAlarmClock = checked, updatedAt = System.currentTimeMillis()))
                        },
                    )
                },
            ) { Text("Use system alarm clock") }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            Text(
                "Network & limits",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            )
            ListItem(
                onClick = { onSaveConfig(config.copy(wifiOnly = !config.wifiOnly, updatedAt = System.currentTimeMillis())) },
                supportingContent = { Text("Run scheduled tasks only when on Wi-Fi") },
                trailingContent = {
                    Switch(
                        checked = config.wifiOnly,
                        onCheckedChange = { checked ->
                            onSaveConfig(config.copy(wifiOnly = checked, updatedAt = System.currentTimeMillis()))
                        },
                    )
                },
            ) { Text("Wi-Fi only") }
            ListItem(
                onClick = { onSaveConfig(config.copy(switchWifiOnBeforeStart = !config.switchWifiOnBeforeStart, updatedAt = System.currentTimeMillis())) },
                supportingContent = {
                    Text(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            "Android 10+ shows a notification to open Wi-Fi panel"
                        } else {
                            "Turn on Wi-Fi before schedule starts"
                        },
                    )
                },
                trailingContent = {
                    Switch(
                        checked = config.switchWifiOnBeforeStart,
                        onCheckedChange = { checked ->
                            onSaveConfig(config.copy(switchWifiOnBeforeStart = checked, updatedAt = System.currentTimeMillis()))
                        },
                    )
                },
            ) { Text("Switch on Wi-Fi before start") }
            ListItem(
                onClick = { onSaveConfig(config.copy(switchWifiOffAfterStop = !config.switchWifiOffAfterStop, updatedAt = System.currentTimeMillis())) },
                supportingContent = {
                    Text(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            "Android 10+ shows a notification to open Wi-Fi panel"
                        } else {
                            "Turn off Wi-Fi after schedule stops"
                        },
                    )
                },
                trailingContent = {
                    Switch(
                        checked = config.switchWifiOffAfterStop,
                        onCheckedChange = { checked ->
                            onSaveConfig(config.copy(switchWifiOffAfterStop = checked, updatedAt = System.currentTimeMillis()))
                        },
                    )
                },
            ) { Text("Switch off Wi-Fi after stop") }
            ListItem(
                onClick = { editingSpeed = true },
                supportingContent = {
                    Text(if (config.speedLimitKbps <= 0) "Use global limit" else "${config.speedLimitKbps} KB/s")
                },
            ) { Text("Schedule speed limit") }
            ListItem(
                onClick = { editingRetry = true },
                supportingContent = {
                    Text(if (config.customRetryCount <= 0) "Use default retry count" else "${config.customRetryCount} retries")
                },
            ) { Text("Custom retry count") }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            Text(
                "Queue & alerts",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            )
            ListItem(
                onClick = { onUpdateSettings { it.copy(schedulerAutoAddNewLinks = !it.schedulerAutoAddNewLinks) } },
                supportingContent = { Text("New downloads automatically appear in the Scheduled tab") },
                trailingContent = {
                    Switch(
                        checked = settings.schedulerAutoAddNewLinks,
                        onCheckedChange = { checked -> onUpdateSettings { it.copy(schedulerAutoAddNewLinks = checked) } },
                    )
                },
            ) { Text("Auto-add new links to scheduled list") }
            ListItem(
                onClick = { onSaveConfig(config.copy(silentMode = !config.silentMode, updatedAt = System.currentTimeMillis())) },
                supportingContent = { Text("Suppress notifications during scheduled run") },
                trailingContent = {
                    Switch(
                        checked = config.silentMode,
                        onCheckedChange = { checked ->
                            onSaveConfig(config.copy(silentMode = checked, updatedAt = System.currentTimeMillis()))
                        },
                    )
                },
            ) { Text("Silent mode") }
            ListItem(
                onClick = { onSaveConfig(config.copy(enableVibration = !config.enableVibration, updatedAt = System.currentTimeMillis())) },
                supportingContent = { Text("Vibrate when schedule stops") },
                trailingContent = {
                    Switch(
                        checked = config.enableVibration,
                        onCheckedChange = { checked ->
                            onSaveConfig(config.copy(enableVibration = checked, updatedAt = System.currentTimeMillis()))
                        },
                    )
                },
            ) { Text("Enable vibration on finish/stop") }
            ListItem(
                onClick = { onSaveConfig(config.copy(enableSound = !config.enableSound, updatedAt = System.currentTimeMillis())) },
                supportingContent = { Text("Play ringtone when schedule stops") },
                trailingContent = {
                    Switch(
                        checked = config.enableSound,
                        onCheckedChange = { checked ->
                            onSaveConfig(config.copy(enableSound = checked, updatedAt = System.currentTimeMillis()))
                        },
                    )
                },
            ) { Text("Enable sound on finish/stop") }
            if (config.enableSound) {
                ListItem(
                    onClick = {
                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                            if (config.ringtoneUri.isNotBlank()) {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(config.ringtoneUri))
                            }
                        }
                        ringtoneLauncher.launch(intent)
                    },
                    supportingContent = { Text(config.ringtoneUri.ifBlank { "Default notification tone" }) },
                ) { Text("Schedule ringtone") }
            }
            ListItem(
                onClick = { showTroubleshoot = true },
                supportingContent = { Text("Exact alarm, battery optimization & OEM tips") },
            ) { Text("Scheduler not working?") }
        }
    }

    if (pickingStartTime) {
        val state = rememberTimePickerState(
            initialHour = config.startHour.coerceIn(0, 23),
            initialMinute = config.startMinute.coerceIn(0, 59),
            is24Hour = true,
        )
        TimePickerDialog(
            onDismissRequest = { pickingStartTime = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickingStartTime = false
                        onSaveConfig(
                            config.copy(
                                startHour = state.hour,
                                startMinute = state.minute,
                                updatedAt = System.currentTimeMillis(),
                            ),
                        )
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStartTime = false }) { Text("Cancel") }
            },
            title = { Text("Start time") },
        ) {
            TimePicker(state = state)
        }
    }

    if (pickingStopTime) {
        val state = rememberTimePickerState(
            initialHour = config.stopHour.coerceIn(0, 23),
            initialMinute = config.stopMinute.coerceIn(0, 59),
            is24Hour = true,
        )
        TimePickerDialog(
            onDismissRequest = { pickingStopTime = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickingStopTime = false
                        onSaveConfig(
                            config.copy(
                                stopHour = state.hour,
                                stopMinute = state.minute,
                                updatedAt = System.currentTimeMillis(),
                            ),
                        )
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { pickingStopTime = false }) { Text("Cancel") }
            },
            title = { Text("Stop time") },
        ) {
            TimePicker(state = state)
        }
    }

    if (showRecurrence) {
        RecurrencePickerDialog(
            initial = config.toRecurrence(),
            onDismiss = { showRecurrence = false },
            onConfirm = { rec ->
                showRecurrence = false
                onSaveConfig(
                    config.copy(
                        recurrenceType = rec.type.name,
                        interval = rec.interval,
                        daysOfWeekCsv = rec.daysOfWeek.sorted().joinToString(","),
                        monthlyDay = rec.monthlyDay,
                        monthlyNthWeek = rec.monthlyNthWeek,
                        monthlyWeekday = rec.monthlyWeekday,
                        endType = rec.endType.name,
                        endMaxEvents = rec.endMaxEvents,
                        endUntilEpochMs = rec.endUntilEpochMs,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            },
        )
    }

    if (showTroubleshoot) {
        SchedulerTroubleshootDialog(onDismiss = { showTroubleshoot = false })
    }

    if (editingSpeed) {
        NumberInputDialog(
            title = "Schedule speed limit",
            label = "KB/s (0 = global limit)",
            initial = config.speedLimitKbps,
            onDismiss = { editingSpeed = false },
            onConfirm = { v ->
                editingSpeed = false
                onSaveConfig(config.copy(speedLimitKbps = v.coerceAtLeast(0), updatedAt = System.currentTimeMillis()))
            },
        )
    }

    if (editingRetry) {
        NumberInputDialog(
            title = "Custom retry count",
            label = "Retries (0 = default)",
            initial = config.customRetryCount,
            onDismiss = { editingRetry = false },
            onConfirm = { v ->
                editingRetry = false
                onSaveConfig(config.copy(customRetryCount = v.coerceAtLeast(0), updatedAt = System.currentTimeMillis()))
            },
        )
    }
}

@Composable
private fun NumberInputDialog(
    title: String,
    label: String,
    initial: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var text by remember { mutableStateOf(initial.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.filter(Char::isDigit) },
                label = { Text(label) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(text.toIntOrNull() ?: 0) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
