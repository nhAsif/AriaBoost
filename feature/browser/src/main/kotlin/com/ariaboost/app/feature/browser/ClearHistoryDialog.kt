package com.ariaboost.app.feature.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ariaboost.app.component.browser.HistoryClearRange

@Composable
fun ClearHistoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (HistoryClearRange) -> Unit,
) {
    var selected by remember { mutableStateOf(HistoryClearRange.LAST_HOUR) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clear browsing history") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                HistoryClearRange.entries.forEach { range ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = range }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selected == range, onClick = { selected = range })
                        Text(range.label)
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        confirmButton = { TextButton(onClick = { onConfirm(selected) }) { Text("Clear") } },
    )
}
