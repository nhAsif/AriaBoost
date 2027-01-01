package com.ariaboost.app.feature.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.R as DesignR

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpChangelogScreen(
    onBack: () -> Unit,
    onClearCache: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showChangelog by remember { mutableStateOf(false) }
    var showFaq by remember { mutableStateOf(false) }
    var showOemGuide by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Help, Diagnostics & Maintenance") },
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
                headlineContent = { Text("Battery optimization") },
                supportingContent = { Text("Open Android battery settings to keep downloads alive in the background") },
                modifier = Modifier.clickable {
                    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    runCatching { context.startActivity(intent) }
                },
            )
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Background & OEM auto-sleep guide") },
                supportingContent = { Text("Fix killed downloads on Samsung, Xiaomi, OnePlus, and Huawei") },
                modifier = Modifier.clickable { showOemGuide = true },
            )
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("App info / Clear data & cache") },
                supportingContent = { Text("Open system app storage screen") },
                modifier = Modifier.clickable {
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.fromParts("package", context.packageName, null)
                    }
                    runCatching { context.startActivity(intent) }
                },
            )
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Clear app cache now") },
                supportingContent = { Text("Remove temporary logcat and preview cache files") },
                modifier = Modifier.clickable { onClearCache() },
            )
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Help & FAQs") },
                supportingContent = { Text("Common questions about speed, torrents, and browser capture") },
                modifier = Modifier.clickable { showFaq = true },
            )
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Changelog") },
                supportingContent = { Text("View AriaBoost release notes") },
                modifier = Modifier.clickable { showChangelog = true },
            )
            HorizontalDivider()
            ListItem(
                headlineContent = { Text("Version") },
                supportingContent = {
                    val version = runCatching {
                        context.packageManager.getPackageInfo(context.packageName, 0).versionName
                    }.getOrNull() ?: "1.0.0"
                    Text("AriaBoost $version · Android ${Build.VERSION.RELEASE}")
                },
            )
        }
    }

    if (showOemGuide) {
        AlertDialog(
            onDismissRequest = { showOemGuide = false },
            title = { Text("Background fix guide") },
            text = {
                Text(
                    "• Samsung: Device care → Battery → Background usage limits → Never sleeping apps → add AriaBoost.\n\n" +
                        "• Xiaomi / MIUI / HyperOS: App info → Battery saver → No restrictions; enable Autostart.\n\n" +
                        "• OnePlus / Oppo / Realme: App info → Battery usage → Allow background activity.\n\n" +
                        "• Stock Android: App info → App battery usage → Unrestricted.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showOemGuide = false }) { Text("Done") }
            },
        )
    }

    if (showFaq) {
        AlertDialog(
            onDismissRequest = { showFaq = false },
            title = { Text("Help & FAQs") },
            text = {
                Text(
                    "Q: Why does a download slow down near 99%?\n" +
                        "A: Enable HTTP speed recovery in Engine settings to reassign stalled tail chunks.\n\n" +
                        "Q: Why did my background download pause?\n" +
                        "A: Disable battery optimization for AriaBoost and check Wi-Fi only / metered rules.\n\n" +
                        "Q: How do I control downloads from Quick Settings?\n" +
                        "A: Edit your notification shade and add AriaBoost Tile 1–4. Long-press any tile to assign its action.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showFaq = false }) { Text("Close") }
            },
        )
    }

    if (showChangelog) {
        val text = remember {
            runCatching {
                context.assets.open("changelog.html").bufferedReader().use { it.readText() }
            }.getOrElse {
                "AriaBoost 1.0.0\n\n• 4 configurable Quick Settings tiles & launcher shortcuts\n• Companion-prioritized Open With sheet\n• Android TV Leanback launcher & Boot receiver\n• External Downloader SDK with SHA-256 signature tracking\n• Unified Settings Search, privacy-safe Diagnostics, Logcat capture, and Feedback dialog"
            }
        }
        AlertDialog(
            onDismissRequest = { showChangelog = false },
            title = { Text("Changelog") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(text, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { showChangelog = false }) { Text("Close") }
            },
        )
    }
}
