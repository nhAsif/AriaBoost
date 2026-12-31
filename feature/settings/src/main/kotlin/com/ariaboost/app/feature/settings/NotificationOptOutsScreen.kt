package com.ariaboost.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.component.settings.AppSettings

private data class OptOutEntry(
    val id: String,
    val label: String,
    val isCategory: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationOptOutsScreen(
    settings: AppSettings,
    onBack: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    modifier: Modifier = Modifier,
) {
    var search by remember { mutableStateOf("") }
    val allEntries = remember(settings.mutedNotificationTaskIdsCsv, settings.mutedNotificationCategoriesCsv) {
        buildList {
            settings.mutedCategories().sorted().forEach { cat ->
                add(OptOutEntry(id = cat, label = "Category: $cat", isCategory = true))
            }
            settings.mutedTaskIds().sorted().forEach { taskId ->
                add(OptOutEntry(id = taskId, label = "Task: $taskId", isCategory = false))
            }
        }
    }
    val filtered = remember(allEntries, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) allEntries else allEntries.filter { it.label.lowercase().contains(q) }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Notification opt-outs") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(DesignR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
                actions = {
                    if (allEntries.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                onUpdateSettings {
                                    it.copy(
                                        mutedNotificationTaskIdsCsv = "",
                                        mutedNotificationCategoriesCsv = "",
                                    )
                                }
                            },
                        ) { Text("Reset all") }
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
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search muted tasks or categories") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
            )
            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (allEntries.isEmpty()) {
                            "No tasks or categories are currently muted."
                        } else {
                            "No matching opt-outs."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs),
                ) {
                    items(filtered, key = { "${it.isCategory}_${it.id}" }) { entry ->
                        ListItem(
                            supportingContent = { Text(if (entry.isCategory) "Category alert muted" else "Task alert muted") },
                            trailingContent = {
                                TextButton(
                                    onClick = {
                                        onUpdateSettings { current ->
                                            if (entry.isCategory) {
                                                val next = current.mutedCategories() - entry.id
                                                current.copy(mutedNotificationCategoriesCsv = next.joinToString(","))
                                            } else {
                                                val next = current.mutedTaskIds() - entry.id
                                                current.copy(mutedNotificationTaskIdsCsv = next.joinToString(","))
                                            }
                                        }
                                    },
                                ) { Text("Unmute") }
                            },
                        ) { Text(entry.label) }
                    }
                }
            }
        }
    }
}
