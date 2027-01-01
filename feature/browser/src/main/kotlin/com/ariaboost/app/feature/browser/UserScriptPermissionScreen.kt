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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ariaboost.app.component.userscript.InstalledUserScript
import com.ariaboost.app.component.userscript.PermissionDecision
import com.ariaboost.app.component.userscript.UserScriptRepository

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UserScriptPermissionScreen(
    script: InstalledUserScript,
    repository: UserScriptRepository,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val allPerms by repository.permissions.permissions.collectAsState()
    val perm = allPerms[script.id] ?: repository.permissions.getForScript(script.id)

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Permissions: ${script.metadata.name}") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (script.metadata.requestsWildcardConnect) {
                item {
                    Column {
                        Text(
                            "Warning: @connect * requested",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(
                            "This allows cross-origin network requests to any website.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            if (script.metadata.requestsCookieApi) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Allow GM_cookie (High Risk)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                "Disabled in Incognito by default. Grants cookie read access.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Switch(
                            checked = perm.cookieOptIn,
                            onCheckedChange = { repository.permissions.setCookieOptIn(script.id, it) },
                        )
                    }
                    HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                }
            }

            if (script.metadata.invalidConnects.isNotEmpty()) {
                item {
                    Text(
                        "Rejected raw TLD @connect entries: ${script.metadata.invalidConnects.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            item {
                Text("@connect Permissions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }

            if (script.metadata.connects.isEmpty()) {
                item { Text("No @connect domains declared.", style = MaterialTheme.typography.bodySmall) }
            } else {
                items(script.metadata.connects, key = { it }) { host ->
                    val current = perm.connectDecisions[host] ?: PermissionDecision.BLOCK
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(host, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(4.dp))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            PermissionDecision.entries.forEachIndexed { idx, dec ->
                                SegmentedButton(
                                    selected = current == dec,
                                    onClick = { repository.permissions.setConnectDecision(script.id, host, dec) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, PermissionDecision.entries.size),
                                ) {
                                    Text(
                                        when (dec) {
                                            PermissionDecision.ALLOW_ALWAYS -> "Always"
                                            PermissionDecision.ALLOW_PAGE -> "Page"
                                            PermissionDecision.BLOCK -> "Block"
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Spacer(Modifier.height(8.dp))
                Text("Matched Sites", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                val allPatterns = (script.metadata.matches + script.metadata.includes).distinct()
                if (allPatterns.isEmpty()) {
                    Text("No @match/@include patterns.", style = MaterialTheme.typography.bodySmall)
                } else {
                    allPatterns.forEach { pat ->
                        Text("• $pat", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
