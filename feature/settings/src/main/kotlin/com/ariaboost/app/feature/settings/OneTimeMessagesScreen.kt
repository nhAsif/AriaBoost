package com.ariaboost.app.feature.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.R as DesignR

data class OneTimeMessageItem(
    val id: String,
    val title: String,
    val description: String,
)

val KnownOneTimeMessages: List<OneTimeMessageItem> = listOf(
    OneTimeMessageItem("tip_clipboard_monitor", "Clipboard monitor tip", "Explains how automatic URL capture works."),
    OneTimeMessageItem("tip_overlay_permission", "Overlay permission notice", "Explains SYSTEM_ALERT_WINDOW for floating progress."),
    OneTimeMessageItem("tip_battery_optimization", "Battery optimization tip", "Reminds you to exempt AriaBoost for reliable background downloads."),
    OneTimeMessageItem("tip_torrent_dht", "BitTorrent DHT warning", "Shows peer discovery privacy notice."),
    OneTimeMessageItem("tip_browser_gestures", "Browser swipe gestures", "Explains address bar swipe to switch tabs."),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OneTimeMessagesScreen(
    dismissedIds: Set<String>,
    onBack: () -> Unit,
    onResetOne: (String) -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, dismissedIds) {
        val q = query.trim().lowercase()
        KnownOneTimeMessages.filter { item ->
            q.isEmpty() || item.title.lowercase().contains(q) || item.description.lowercase().contains(q)
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("One-time messages") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(DesignR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
                actions = {
                    if (dismissedIds.isNotEmpty()) {
                        TextButton(onClick = onResetAll) { Text("Reset all") }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Filter tips…") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(filtered, key = { it.id }) { item ->
                    val dismissed = dismissedIds.contains(item.id)
                    ListItem(
                        headlineContent = { Text(item.title) },
                        supportingContent = {
                            Text(
                                "${item.description}\n${if (dismissed) "Dismissed" else "Active"}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        trailingContent = {
                            if (dismissed) {
                                TextButton(onClick = { onResetOne(item.id) }) {
                                    Text("Re-enable")
                                }
                            }
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}
