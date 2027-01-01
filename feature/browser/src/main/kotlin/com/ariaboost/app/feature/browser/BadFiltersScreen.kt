package com.ariaboost.app.feature.browser

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostMonoFamily
import com.ariaboost.app.component.adblock.AdblockRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BadFiltersScreen(
    repository: AdblockRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val badFilters by repository.badFilters.collectAsState()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Bad / Disabled Filters") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                actions = {
                    if (badFilters.isNotEmpty()) {
                        TextButton(onClick = { repository.clearBadFilters() }) { Text("Clear all") }
                    }
                },
            )
        },
    ) { padding ->
        if (badFilters.isEmpty()) {
            Column(modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp)) {
                Text("No disabled or bad filters.", style = MaterialTheme.typography.bodyMedium)
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
                items(badFilters, key = { it.id }) { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                entry.rule,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AriaBoostMonoFamily),
                            )
                            Text(
                                "${entry.sourceName.ifBlank { "Filter list" }} • ${entry.reason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { repository.reEnableBadFilter(entry.id) }) {
                            Text("Re-enable")
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
