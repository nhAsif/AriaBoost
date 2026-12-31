package com.ariaboost.app.feature.settings

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.component.downloads.DomainPartLimitEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class DomainPartLimitDto(val domain: String, val maxParts: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DomainPartLimitsScreen(
    items: List<DomainPartLimitEntity>,
    onBack: () -> Unit,
    onUpsert: (String, Int) -> Unit,
    onDelete: (String) -> Unit,
    onDeleteAll: () -> Unit,
    onImportAll: (List<DomainPartLimitEntity>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val json = remember { Json { ignoreUnknownKeys = true; prettyPrint = true } }
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<DomainPartLimitEntity?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val payload = json.encodeToString(items.map { DomainPartLimitDto(it.domain, it.maxParts) })
                writeTextToUri(context, uri, payload)
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val text = readTextFromUri(context, uri)
                val parsed = json.decodeFromString<List<DomainPartLimitDto>>(text)
                onImportAll(parsed.map { DomainPartLimitEntity(it.domain.trim().lowercase(), it.maxParts.coerceIn(1, 32)) })
            }
        }
    }

    val filtered = remember(items, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) items else items.filter { it.domain.contains(q, ignoreCase = true) }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Domain part limits") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(DesignR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }) {
                        Text("Import")
                    }
                    TextButton(
                        enabled = items.isNotEmpty(),
                        onClick = { exportLauncher.launch("domain_part_limits.json") },
                    ) {
                        Text("Export")
                    }
                    TextButton(
                        enabled = items.isNotEmpty(),
                        onClick = { showDeleteAllConfirm = true },
                    ) {
                        Text("Clear")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) {
                Text("+", style = MaterialTheme.typography.titleLarge)
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Search domains") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
            )

            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(AriaBoostSpacing.Xl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = if (search.isBlank()) {
                            "No domain part limits configured."
                        } else {
                            "No domains match \"$search\"."
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(AriaBoostSpacing.Xs))
                    Text(
                        text = if (search.isBlank()) {
                            "Add a domain to cap parallel connections for that host."
                        } else {
                            "Try a different domain query."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (search.isBlank()) {
                        Spacer(Modifier.height(AriaBoostSpacing.Lg))
                        Button(onClick = { showAdd = true }) {
                            Text("Add domain rule")
                        }
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered, key = { it.domain }) { rule ->
                        ListItem(
                            onClick = { editing = rule },
                            supportingContent = { Text("Max ${rule.maxParts} parts") },
                            trailingContent = {
                                Row {
                                    TextButton(onClick = { editing = rule }) { Text("Edit") }
                                    TextButton(onClick = { onDelete(rule.domain) }) { Text("Delete") }
                                }
                            },
                        ) { Text(rule.domain) }
                    }
                }
            }
        }
    }

    if (showAdd || editing != null) {
        val current = editing
        var domain by remember(current) { mutableStateOf(current?.domain.orEmpty()) }
        var maxParts by remember(current) { mutableStateOf((current?.maxParts ?: 4).toString()) }
        AlertDialog(
            onDismissRequest = {
                showAdd = false
                editing = null
            },
            title = { Text(if (current == null) "Add domain part limit" else "Edit domain part limit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                    OutlinedTextField(
                        value = domain,
                        onValueChange = { domain = it },
                        label = { Text("Domain (e.g. example.com)") },
                        singleLine = true,
                        enabled = current == null,
                    )
                    OutlinedTextField(
                        value = maxParts,
                        onValueChange = { maxParts = it.filter(Char::isDigit) },
                        label = { Text("Max parts (1 to 32)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = domain.trim().isNotEmpty(),
                    onClick = {
                        onUpsert(domain.trim().lowercase(), (maxParts.toIntOrNull() ?: 4).coerceIn(1, 32))
                        showAdd = false
                        editing = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showAdd = false
                    editing = null
                }) { Text("Cancel") }
            },
        )
    }

    if (showDeleteAllConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirm = false },
            title = { Text("Clear all domain part limits?") },
            text = { Text("This removes all ${items.size} saved rules.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteAll()
                    showDeleteAllConfirm = false
                }) { Text("Delete all") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

internal fun writeTextToUri(context: Context, uri: Uri, content: String) {
    context.contentResolver.openOutputStream(uri)?.use { out ->
        out.write(content.toByteArray(Charsets.UTF_8))
    }
}

internal fun readTextFromUri(context: Context, uri: Uri): String =
    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
