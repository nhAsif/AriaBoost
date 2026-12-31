package com.ariaboost.app.feature.scheduler

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import com.ariaboost.app.component.scheduler.RecurrenceEndType
import com.ariaboost.app.component.scheduler.RecurrenceType
import com.ariaboost.app.component.scheduler.ScheduleRecurrence

private val weekdayLabels = listOf(
    1 to "Mon",
    2 to "Tue",
    3 to "Wed",
    4 to "Thu",
    5 to "Fri",
    6 to "Sat",
    7 to "Sun",
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RecurrencePickerDialog(
    initial: ScheduleRecurrence,
    onDismiss: () -> Unit,
    onConfirm: (ScheduleRecurrence) -> Unit,
) {
    var type by remember { mutableStateOf(initial.type) }
    var intervalText by remember { mutableStateOf(initial.interval.coerceAtLeast(1).toString()) }
    var selectedDays by remember { mutableStateOf(initial.daysOfWeek) }
    var monthlyDayText by remember { mutableStateOf(initial.monthlyDay.coerceIn(1, 31).toString()) }
    var nthWeek by remember { mutableStateOf(initial.monthlyNthWeek) }
    var monthlyWeekday by remember { mutableStateOf(initial.monthlyWeekday.coerceIn(1, 7)) }
    var endType by remember { mutableStateOf(initial.endType) }
    var maxEventsText by remember { mutableStateOf(initial.endMaxEvents.coerceAtLeast(1).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Recurrence") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                Text("Repeat pattern", style = MaterialTheme.typography.titleSmallEmphasized)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs),
                ) {
                    RecurrenceType.entries.forEach { option ->
                        FilterChip(
                            selected = type == option,
                            onClick = { type = option },
                            label = { Text(option.label) },
                        )
                    }
                }

                if (type != RecurrenceType.ONE_TIME) {
                    OutlinedTextField(
                        value = intervalText,
                        onValueChange = { intervalText = it.filter(Char::isDigit) },
                        label = { Text("Every N intervals") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (type == RecurrenceType.WEEKLY) {
                    Text("Days of week", style = MaterialTheme.typography.titleSmallEmphasized)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs),
                    ) {
                        weekdayLabels.forEach { (iso, label) ->
                            val selected = iso in selectedDays
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedDays = if (selected) selectedDays - iso else selectedDays + iso
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                }

                if (type == RecurrenceType.MONTHLY_DAY) {
                    OutlinedTextField(
                        value = monthlyDayText,
                        onValueChange = { monthlyDayText = it.filter(Char::isDigit) },
                        label = { Text("Day of month (1-31)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (type == RecurrenceType.MONTHLY_NTH_WEEKDAY) {
                    Text("Which week", style = MaterialTheme.typography.titleSmallEmphasized)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs)) {
                        listOf(1 to "1st", 2 to "2nd", 3 to "3rd", 4 to "4th", -1 to "Last").forEach { (n, label) ->
                            FilterChip(
                                selected = nthWeek == n,
                                onClick = { nthWeek = n },
                                label = { Text(label) },
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs)) {
                        weekdayLabels.forEach { (iso, label) ->
                            FilterChip(
                                selected = monthlyWeekday == iso,
                                onClick = { monthlyWeekday = iso },
                                label = { Text(label) },
                            )
                        }
                    }
                }

                Text("Ends", style = MaterialTheme.typography.titleSmallEmphasized)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs)) {
                    RecurrenceEndType.entries.forEach { option ->
                        FilterChip(
                            selected = endType == option,
                            onClick = { endType = option },
                            label = { Text(option.label) },
                        )
                    }
                }

                if (endType == RecurrenceEndType.FOR_N_EVENTS) {
                    OutlinedTextField(
                        value = maxEventsText,
                        onValueChange = { maxEventsText = it.filter(Char::isDigit) },
                        label = { Text("Number of events") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        initial.copy(
                            type = type,
                            interval = intervalText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                            daysOfWeek = selectedDays,
                            monthlyDay = monthlyDayText.toIntOrNull()?.coerceIn(1, 31) ?: 1,
                            monthlyNthWeek = nthWeek,
                            monthlyWeekday = monthlyWeekday,
                            endType = endType,
                            endMaxEvents = maxEventsText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                        ),
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
