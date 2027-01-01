package com.ariaboost.app.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostMonoFamily
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.component.sdk.SdkAppRecord
import com.ariaboost.app.component.sdk.SdkPermission

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SdkAccessManagerScreen(
    masterEnabled: Boolean,
    apps: List<SdkAppRecord>,
    onBack: () -> Unit,
    onToggleMaster: (Boolean) -> Unit,
    onToggleAppEnabled: (String, Boolean) -> Unit,
    onTogglePermission: (String, SdkPermission, Boolean) -> Unit,
    onRemoveApp: (String) -> Unit,
    onReauthorizeSignature: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedPackage by remember { mutableStateOf<String?>(null) }
    val selectedApp = selectedPackage?.let { pkg -> apps.firstOrNull { it.packageName == pkg } }

    if (selectedApp != null) {
        SdkAccessScreen(
            record = selectedApp,
            onBack = { selectedPackage = null },
            onToggleEnabled = { onToggleAppEnabled(selectedApp.packageName, it) },
            onTogglePermission = { perm, granted -> onTogglePermission(selectedApp.packageName, perm, granted) },
            onRemove = {
                onRemoveApp(selectedApp.packageName)
                selectedPackage = null
            },
            onReauthorize = { onReauthorizeSignature(selectedApp.packageName) },
            modifier = modifier,
        )
        return
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("External Downloader SDK") },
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
                headlineContent = { Text("Allow other apps") },
                supportingContent = {
                    Text("Master switch for third-party apps connecting via the AriaBoost Downloader SDK")
                },
                trailingContent = {
                    Switch(checked = masterEnabled, onCheckedChange = onToggleMaster)
                },
            )
            HorizontalDivider()
            if (apps.isEmpty()) {
                Text(
                    text = "No apps have requested SDK access yet. When another app connects, it will appear here for review.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                apps.forEach { app ->
                    ListItem(
                        headlineContent = { Text(app.appLabel.ifBlank { app.packageName }) },
                        supportingContent = {
                            val status = when {
                                app.signatureChanged -> "App changed (new signature) — revoked"
                                app.enabled -> "${app.grantedPermissions.size} permission(s) granted"
                                else -> "Disabled"
                            }
                            Text(
                                text = "${app.packageName}\n$status",
                                color = if (app.signatureChanged) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        },
                        trailingContent = {
                            Switch(
                                checked = app.enabled && !app.signatureChanged,
                                onCheckedChange = { onToggleAppEnabled(app.packageName, it) },
                                enabled = masterEnabled && !app.signatureChanged,
                            )
                        },
                        modifier = Modifier.clickable { selectedPackage = app.packageName },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SdkAccessScreen(
    record: SdkAppRecord,
    onBack: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onTogglePermission: (SdkPermission, Boolean) -> Unit,
    onRemove: () -> Unit,
    onReauthorize: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingRiskyPermission by remember { mutableStateOf<SdkPermission?>(null) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(record.appLabel.ifBlank { record.packageName }) },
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
                headlineContent = { Text("Package") },
                supportingContent = {
                    Column {
                        Text(record.packageName)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "SHA-256: ${record.sha256Signature.take(47)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = AriaBoostMonoFamily,
                        )
                    }
                },
            )
            if (record.signatureChanged) {
                ListItem(
                    headlineContent = {
                        Text(
                            "App changed (new signature)",
                            color = MaterialTheme.colorScheme.error,
                        )
                    },
                    supportingContent = {
                        Text("All permissions and file URI grants were automatically revoked.")
                    },
                    trailingContent = {
                        TextButton(onClick = onReauthorize) { Text("Trust new") }
                    },
                )
            } else {
                ListItem(
                    headlineContent = { Text("Enable SDK access") },
                    trailingContent = {
                        Switch(checked = record.enabled, onCheckedChange = onToggleEnabled)
                    },
                )
            }
            HorizontalDivider()
            Text(
                text = "Permissions",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            )
            SdkPermission.entries.forEach { perm ->
                val granted = record.grantedPermissions.contains(perm)
                ListItem(
                    headlineContent = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(perm.label)
                            if (perm.risky) {
                                Text(
                                    "Risky",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    },
                    supportingContent = perm.warningText.takeIf { it.isNotBlank() }?.let { { Text(it) } },
                    trailingContent = {
                        Switch(
                            checked = granted,
                            enabled = !record.signatureChanged,
                            onCheckedChange = { enable ->
                                if (enable && perm.risky) {
                                    pendingRiskyPermission = perm
                                } else {
                                    onTogglePermission(perm, enable)
                                }
                            },
                        )
                    },
                )
                HorizontalDivider()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(onClick = onRemove) {
                    Text("Remove app record", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    pendingRiskyPermission?.let { perm ->
        AlertDialog(
            onDismissRequest = { pendingRiskyPermission = null },
            title = { Text("Grant risky permission?") },
            text = { Text("${perm.label}: ${perm.warningText}") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onTogglePermission(perm, true)
                        pendingRiskyPermission = null
                    },
                ) { Text("Grant") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRiskyPermission = null }) { Text("Cancel") }
            },
        )
    }
}
