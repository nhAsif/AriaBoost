package com.ariaboost.app.feature.scheduler

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.component.scheduler.SchedulerAlarmManager

@Composable
fun SchedulerTroubleshootDialog(
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val exactGranted = SchedulerAlarmManager.canScheduleExactAlarms(context)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scheduler not working?") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                Text(
                    "Android and OEM battery managers can delay or block scheduled downloads. Check these steps:",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "1. Exact alarms permission: ${if (exactGranted) "Allowed" else "Not allowed — tap below to grant."}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "2. Disable battery optimization / set AriaBoost to Unrestricted in system settings.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "3. Enable \"Use system alarm clock\" for strict wake-up reliability on aggressive OEM devices (Xiaomi, Samsung, Oppo, Vivo).",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "4. Android 10+ prevents apps from toggling Wi-Fi automatically; use the Wi-Fi action notification when prompted.",
                    style = MaterialTheme.typography.bodySmall,
                )
                OutlinedButton(
                    onClick = {
                        runCatching { context.startActivity(SchedulerAlarmManager.exactAlarmSettingsIntent(context)) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Open Alarms & Reminders settings") }
                OutlinedButton(
                    onClick = {
                        runCatching { context.startActivity(SchedulerAlarmManager.batteryOptimizationSettingsIntent(context)) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Disable battery optimization") }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
