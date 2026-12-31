package com.ariaboost.app.feature.grabber

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.ariaboost.app.common.ui.AriaBoostSpacing

@Composable
fun DropboxTokenDialog(
    hasExistingToken: Boolean,
    onDismiss: () -> Unit,
    onSaveToken: (String) -> Unit,
) {
    var token by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dropbox access token") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                Text(
                    text = "Stored encrypted with Android Keystore (AES-256-GCM). Leave blank and tap Save to clear.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text(if (hasExistingToken) "New Dropbox token" else "Access token") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSaveToken(token) }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (hasExistingToken) {
                    TextButton(onClick = { onSaveToken("") }) { Text("Clear") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
