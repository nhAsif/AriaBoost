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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostMonoFamily
import com.ariaboost.app.component.adblock.AdblockDomainUtils
import com.ariaboost.app.component.adblock.AdblockRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HideElementFiltersScreen(
    repository: AdblockRepository,
    currentSiteUrl: String = "",
    onBack: () -> Unit,
    onExportTxt: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val rules by repository.cosmeticRules.collectAsState()
    var search by remember { mutableStateOf("") }
    var currentSiteOnly by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }

    val currentDomain = remember(currentSiteUrl) { AdblockDomainUtils.normalizeDomain(currentSiteUrl) }
    val filtered = remember(rules, search, currentSiteOnly, currentDomain) {
        val q = search.trim().lowercase()
        rules.filter { rule ->
            val siteOk = !currentSiteOnly || currentDomain.isEmpty() ||
                rule.domains.any { AdblockDomainUtils.domainMatches(currentDomain, it) }
            val queryOk = q.isEmpty() ||
                rule.selector.lowercase().contains(q) ||
                rule.domains.any { it.lowercase().contains(q) }
            siteOk && queryOk
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Hide Element Filters") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                actions = {
                    TextButton(onClick = { showAddDialog = true }) { Text("Add") }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search selectors or domains") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (currentDomain.isNotEmpty()) {
                    TextButton(onClick = { currentSiteOnly = !currentSiteOnly }) {
                        Text(if (currentSiteOnly) "Showing: $currentDomain" else "Filter: $currentDomain")
                    }
                } else {
                    Spacer(Modifier.height(1.dp))
                }
                Row {
                    TextButton(onClick = { showImportDialog = true }) { Text("Import") }
                    TextButton(onClick = { onExportTxt(repository.exportCosmeticRulesTxt()) }) { Text("Export") }
                }
            }
            HorizontalDivider()
            LazyColumn(modifier = Modifier.weight(1f)) {
                items(filtered, key = { it.id }) { rule ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                rule.selector,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = AriaBoostMonoFamily),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (rule.domains.isEmpty()) "All sites" else rule.domains.joinToString(", "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = rule.enabled,
                            onCheckedChange = { repository.toggleCosmeticRule(rule.id, it) },
                        )
                        TextButton(onClick = { repository.deleteCosmeticRule(rule.id) }) { Text("Del") }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    if (showAddDialog) {
        var domain by remember { mutableStateOf(currentDomain) }
        var selector by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Cosmetic Rule") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = domain,
                        onValueChange = { domain = it },
                        label = { Text("Domain (blank = global)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = selector,
                        onValueChange = { selector = it },
                        label = { Text("CSS Selector (e.g. .ad-banner)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val doms = if (domain.isBlank()) emptyList() else listOf(domain.trim())
                    repository.addCosmeticRule(doms, selector, "Manual")
                    showAddDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("Cancel") } },
        )
    }

    if (showImportDialog) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text("Import Cosmetic Rules") },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("One domain##selector per line") },
                    modifier = Modifier.fillMaxWidth().height(160.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    repository.importCosmeticRulesTxt(raw)
                    showImportDialog = false
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text("Cancel") } },
        )
    }
}
