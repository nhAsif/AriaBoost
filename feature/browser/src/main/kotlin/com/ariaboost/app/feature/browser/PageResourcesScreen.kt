package com.ariaboost.app.feature.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostMonoFamily
import com.ariaboost.app.component.adblock.AdblockDomainUtils
import com.ariaboost.app.component.adblock.AdblockRepository
import com.ariaboost.app.component.adblock.FilterResourceType
import com.ariaboost.app.component.adblock.MatchAction
import com.ariaboost.app.component.adblock.PageResourceRecorder
import com.ariaboost.app.component.adblock.RecordedPageResource
import com.ariaboost.app.component.adblock.ResourceStatusFilter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageResourcesScreen(
    recorder: PageResourceRecorder,
    adblockRepository: AdblockRepository,
    onBack: () -> Unit,
    onOpenInNewTab: (String) -> Unit = {},
    onOpenInIncognito: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val allItems by recorder.resources.collectAsState()
    var recording by remember { mutableStateOf(recorder.enabled) }
    var statusFilter by remember { mutableStateOf(ResourceStatusFilter.ALL) }
    var typeFilter by remember { mutableStateOf<FilterResourceType?>(null) }
    var search by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<RecordedPageResource?>(null) }

    val filtered = remember(allItems, statusFilter, typeFilter, search) {
        PageResourceRecorder.filter(allItems, statusFilter, typeFilter, search)
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Page Resources (${filtered.size})") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
                actions = {
                    TextButton(onClick = { recorder.clear() }) { Text("Clear") }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Record page resources", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = recording,
                    onCheckedChange = {
                        recording = it
                        recorder.enabled = it
                    },
                )
            }
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Filter URL, list, or rule") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ResourceStatusFilter.entries.forEach { sf ->
                    FilterChip(
                        selected = statusFilter == sf,
                        onClick = { statusFilter = sf },
                        label = { Text(sf.label) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = typeFilter == null,
                    onClick = { typeFilter = null },
                    label = { Text("All types") },
                )
                FilterResourceType.entries.forEach { tf ->
                    FilterChip(
                        selected = typeFilter == tf,
                        onClick = { typeFilter = tf },
                        label = { Text(tf.label) },
                    )
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(filtered, key = { it.id }) { res ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selected = res }
                            .padding(vertical = 8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            val badge = when {
                                res.isCosmetic -> "COSMETIC"
                                res.action == MatchAction.BLOCK -> "BLOCKED"
                                res.action == MatchAction.REDIRECT -> "REDIRECTED"
                                res.action == MatchAction.WHITELISTED -> "WHITELISTED"
                                else -> "ALLOWED"
                            }
                            Text(
                                badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = when (res.action) {
                                    MatchAction.BLOCK -> MaterialTheme.colorScheme.error
                                    MatchAction.REDIRECT -> MaterialTheme.colorScheme.tertiary
                                    else -> MaterialTheme.colorScheme.primary
                                },
                            )
                            Text(
                                "${res.resourceType.label} • ${if (res.isThirdParty) "3P" else "1P"}",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        Text(
                            res.url,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (res.sourceName.isNotBlank()) {
                            Text(
                                res.sourceName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    selected?.let { item ->
        ResourceDetailsDialog(
            resource = item,
            onDismiss = { selected = null },
            onDisableRule = {
                if (item.rawRule.isNotBlank()) adblockRepository.disableRule(item.rawRule, item.sourceName)
                selected = null
            },
            onAllowUrl = {
                adblockRepository.addManualFilter("@@|${item.url}", highPriority = true, note = "Allowed from inspector")
                selected = null
            },
            onBlockDomain = {
                val dom = AdblockDomainUtils.normalizeDomain(item.url)
                if (dom.isNotEmpty()) adblockRepository.addManualFilter("||$dom^", highPriority = true, note = "Blocked from inspector")
                selected = null
            },
            onOpenNewTab = { onOpenInNewTab(item.url); selected = null },
            onOpenIncognito = { onOpenInIncognito(item.url); selected = null },
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("URL", item.url))
                selected = null
            },
            onShare = {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, item.url)
                }
                runCatching { context.startActivity(Intent.createChooser(intent, "Share URL")) }
                selected = null
            },
        )
    }
}

@Composable
fun ResourceDetailsDialog(
    resource: RecordedPageResource,
    onDismiss: () -> Unit,
    onDisableRule: () -> Unit,
    onAllowUrl: () -> Unit,
    onBlockDomain: () -> Unit,
    onOpenNewTab: () -> Unit,
    onOpenIncognito: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Resource Details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(resource.url, style = MaterialTheme.typography.bodySmall)
                Text("Type: ${resource.resourceType.label} (${if (resource.isThirdParty) "Third party" else "First party"})", style = MaterialTheme.typography.labelMedium)
                Text("Action: ${resource.action.name}", style = MaterialTheme.typography.labelMedium)
                if (resource.sourceName.isNotBlank()) {
                    Text("Source list: ${resource.sourceName}", style = MaterialTheme.typography.labelMedium)
                }
                if (resource.redirectResource != null) {
                    Text("Redirect stub: ${resource.redirectResource}", style = MaterialTheme.typography.labelMedium)
                }
                if (resource.rawRule.isNotBlank()) {
                    Text("Matched rule:", style = MaterialTheme.typography.labelSmall)
                    Text(
                        resource.rawRule,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = AriaBoostMonoFamily),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (resource.rawRule.isNotBlank()) TextButton(onClick = onDisableRule) { Text("Disable rule") }
                    TextButton(onClick = onAllowUrl) { Text("Allow URL") }
                    TextButton(onClick = onBlockDomain) { Text("Block domain") }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = onOpenNewTab) { Text("New tab") }
                    TextButton(onClick = onOpenIncognito) { Text("Incognito") }
                    TextButton(onClick = onCopy) { Text("Copy") }
                    TextButton(onClick = onShare) { Text("Share") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
