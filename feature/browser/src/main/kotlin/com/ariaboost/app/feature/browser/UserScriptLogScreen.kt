package com.ariaboost.app.feature.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostMonoFamily
import com.ariaboost.app.component.userscript.UserScriptRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserScriptLogScreen(
    repository: UserScriptRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val allEntries by repository.logStore.entries.collectAsState()
    var search by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(0) }
    val pageSize = 40

    val (pageItems, totalCount) = remember(allEntries, search, page) {
        repository.logStore.searchAndPaginate(query = search, page = page, pageSize = pageSize)
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Userscript Logs ($totalCount)") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                actions = {
                    if (search.isNotBlank()) {
                        TextButton(onClick = {
                            repository.logStore.deleteMatching(search)
                            page = 0
                        }) { Text("Delete matching") }
                    } else {
                        TextButton(onClick = {
                            repository.logStore.clearAll()
                            page = 0
                        }) { Text("Clear") }
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = search,
                onValueChange = {
                    search = it
                    page = 0
                },
                label = { Text("Search script, message, or URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Cap: 100 MB • Auto-pruned after 3 days",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(pageItems, key = { it.id }) { entry ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(entry.scriptName, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                entry.level,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (entry.level == "ERROR" || entry.level == "WARN") {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                            )
                        }
                        Text(
                            entry.message,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = AriaBoostMonoFamily),
                        )
                    }
                    HorizontalDivider()
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = { page = (page - 1).coerceAtLeast(0) }, enabled = page > 0) {
                    Text("Newer")
                }
                Text("Page ${page + 1}", style = MaterialTheme.typography.labelMedium)
                TextButton(
                    onClick = { page++ },
                    enabled = (page + 1) * pageSize < totalCount,
                ) {
                    Text("Older")
                }
            }
        }
    }
}
