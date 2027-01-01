package com.ariaboost.app.feature.browser

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostMonoFamily

/**
 * Bulk review dialog allowing users to approve/reject multiple element-picker rules before saving.
 */
@Composable
fun ElementBulkReviewDialog(
    domain: String,
    candidateSelectors: List<String>,
    onApprove: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val checks = remember(candidateSelectors) {
        mutableStateMapOf<String, Boolean>().apply {
            candidateSelectors.forEach { this[it] = true }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review Hidden Elements") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Domain: ${domain.ifBlank { "Global" }}",
                    style = MaterialTheme.typography.labelMedium,
                )
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp)) {
                    items(candidateSelectors, key = { it }) { selector ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checks[selector] == true,
                                onCheckedChange = { checks[selector] = it },
                            )
                            Text(
                                selector,
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = AriaBoostMonoFamily),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val approved = candidateSelectors.filter { checks[it] == true }
                onApprove(approved)
            }) { Text("Save Selected") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Discard") }
        },
    )
}
