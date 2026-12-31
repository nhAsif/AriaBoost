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
fun MegaLoginDialog(
    hasExistingSession: Boolean,
    onDismiss: () -> Unit,
    onSaveSession: (email: String, sessionToken: String) -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var sessionToken by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("MEGA account session") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                Text(
                    text = "Your MEGA session ID is stored encrypted inside the device keystore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = sessionToken,
                    onValueChange = { sessionToken = it },
                    label = { Text(if (hasExistingSession) "New session token" else "Session token") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSaveSession(email, sessionToken) }) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (hasExistingSession) {
                    TextButton(onClick = { onSaveSession("", "") }) { Text("Sign out") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
