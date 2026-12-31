package com.ariaboost.app.feature.settings

import android.content.Intent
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.OutlinedTextField
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.component.settings.AllDoneBehavior
import com.ariaboost.app.component.settings.AppSettings

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AutomationSettingsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showDaysDialog by remember { mutableStateOf(false) }

    val targetFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            }
            onUpdateSettings {
                it.copy(
                    autoMoveFilesAfterFinish = true,
                    autoMoveTargetSafTreeUri = uri.toString(),
                )
            }
        }
    }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Automation") },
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
                onClick = { onUpdateSettings { it.copy(autoRemoveLinkAfterFinish = !it.autoRemoveLinkAfterFinish) } },
                supportingContent = { Text("Remove finished links from the queue while keeping downloaded files") },
                trailingContent = {
                    Switch(
                        checked = settings.autoRemoveLinkAfterFinish,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoRemoveLinkAfterFinish = v) } },
                    )
                },
            ) { Text("Remove link after download finishes") }

            ListItem(
                onClick = {
                    if (settings.autoMoveFilesAfterFinish) {
                        onUpdateSettings { it.copy(autoMoveFilesAfterFinish = false) }
                    } else {
                        targetFolderLauncher.launch(null)
                    }
                },
                supportingContent = {
                    Text(settings.autoMoveTargetSafTreeUri ?: "Pick a SAF target folder to move completed files")
                },
                trailingContent = {
                    Switch(
                        checked = settings.autoMoveFilesAfterFinish,
                        onCheckedChange = { v ->
                            if (v) targetFolderLauncher.launch(null)
                            else onUpdateSettings { it.copy(autoMoveFilesAfterFinish = false) }
                        },
                    )
                },
            ) { Text("Move files after finished") }

            ListItem(
                onClick = { showDaysDialog = true },
                supportingContent = {
                    Text(
                        if (settings.autoDeleteOldLinksDays <= 0) "Disabled"
                        else "Remove links older than ${settings.autoDeleteOldLinksDays} day(s)",
                    )
                },
            ) { Text("Remove old links after N days") }

            ListItem(
                onClick = { onUpdateSettings { it.copy(autoDeleteOldLinksOnlyFinished = !it.autoDeleteOldLinksOnlyFinished) } },
                supportingContent = { Text("When pruning old links, only remove completed entries") },
                trailingContent = {
                    Switch(
                        checked = settings.autoDeleteOldLinksOnlyFinished,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoDeleteOldLinksOnlyFinished = v) } },
                    )
                },
            ) { Text("Only remove finished links") }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            Text(
                "Wi-Fi & completion",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            )
            ListItem(
                onClick = { onUpdateSettings { it.copy(autoWifiOffOnAllFinish = !it.autoWifiOffOnAllFinish) } },
                supportingContent = {
                    Text(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            "Android 10+ shows a notification to open Wi-Fi panel"
                        } else {
                            "Switch off Wi-Fi after queue settles"
                        },
                    )
                },
                trailingContent = {
                    Switch(
                        checked = settings.autoWifiOffOnAllFinish,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(autoWifiOffOnAllFinish = v) } },
                    )
                },
            ) { Text("Switch off Wi-Fi when all finish/error") }
            if (settings.autoWifiOffOnAllFinish) {
                ListItem(
                    onClick = { onUpdateSettings { it.copy(autoWifiOffOnlyWhenAllFinished = !it.autoWifiOffOnlyWhenAllFinished) } },
                    supportingContent = { Text("Do not turn off Wi-Fi if any download errored") },
                    trailingContent = {
                        Switch(
                            checked = settings.autoWifiOffOnlyWhenAllFinished,
                            onCheckedChange = { v -> onUpdateSettings { it.copy(autoWifiOffOnlyWhenAllFinished = v) } },
                        )
                    },
                ) { Text("Only when all downloads succeed") }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = AriaBoostSpacing.Sm))
            Text(
                "Behavior when all downloads stop",
                style = MaterialTheme.typography.titleSmallEmphasized,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Xs),
            )
            AllDoneBehavior.entries.forEach { behavior ->
                ListItem(
                    onClick = { onUpdateSettings { it.copy(allDoneBehavior = behavior) } },
                    leadingContent = {
                        RadioButton(
                            selected = settings.allDoneBehavior == behavior,
                            onClick = { onUpdateSettings { it.copy(allDoneBehavior = behavior) } },
                        )
                    },
                ) { Text(behavior.label) }
            }
        }
    }

    if (showDaysDialog) {
        var text by remember { mutableStateOf(settings.autoDeleteOldLinksDays.toString()) }
        AlertDialog(
            onDismissRequest = { showDaysDialog = false },
            title = { Text("Remove old links after N days") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit) },
                    label = { Text("Days (0 to disable)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDaysDialog = false
                        onUpdateSettings { it.copy(autoDeleteOldLinksDays = text.toIntOrNull()?.coerceAtLeast(0) ?: 0) }
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showDaysDialog = false }) { Text("Cancel") }
            },
        )
    }
}
