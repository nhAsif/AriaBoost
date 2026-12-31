package com.ariaboost.app.feature.settings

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
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.component.downloads.SavedHttpCredentialEntity
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedCredentialsScreen(
    items: List<SavedHttpCredentialEntity>,
    onBack: () -> Unit,
    onUpsert: (SavedHttpCredentialEntity) -> Unit,
    onDelete: (String) -> Unit,
    onDeleteAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var search by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<SavedHttpCredentialEntity?>(null) }
    var showAdd by remember { mutableStateOf(false) }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }

    val filtered = remember(items, search) {
        val q = search.trim().lowercase()
        if (q.isEmpty()) items else items.filter {
            it.hostPattern.contains(q, ignoreCase = true) || it.username.contains(q, ignoreCase = true)
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Saved HTTP credentials") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(DesignR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
                actions = {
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
                label = { Text("Search host or username") },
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
                            "No saved HTTP credentials."
                        } else {
                            "No credentials match \"$search\"."
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.height(AriaBoostSpacing.Xs))
                    Text(
                        text = if (search.isBlank()) {
                            "Passwords are encrypted with Android Keystore before storage."
                        } else {
                            "Try a different host or username."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (search.isBlank()) {
                        Spacer(Modifier.height(AriaBoostSpacing.Lg))
                        Button(onClick = { showAdd = true }) {
                            Text("Add credential")
                        }
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(filtered, key = { it.id }) { cred ->
                        val scopeLabel = if (cred.includeSubdomains) " (incl. subdomains)" else ""
                        ListItem(
                            onClick = { editing = cred },
                            supportingContent = { Text("${cred.username} • ••••••••$scopeLabel") },
                            trailingContent = {
                                Row {
                                    TextButton(onClick = { editing = cred }) { Text("Edit") }
                                    TextButton(onClick = { onDelete(cred.id) }) { Text("Delete") }
                                }
                            },
                        ) { Text(cred.hostPattern) }
                    }
                }
            }
        }
    }

    if (showAdd || editing != null) {
        val current = editing
        var host by remember(current) { mutableStateOf(current?.hostPattern.orEmpty()) }
        var username by remember(current) { mutableStateOf(current?.username.orEmpty()) }
        var password by remember(current) { mutableStateOf("") }
        var includeSubdomains by remember(current) { mutableStateOf(current?.includeSubdomains ?: true) }

        AlertDialog(
            onDismissRequest = {
                showAdd = false
                editing = null
            },
            title = { Text(if (current == null) "Add HTTP credential" else "Edit HTTP credential") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        label = { Text("Host (e.g. files.example.com)") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text(if (current == null) "Password" else "New password (blank keeps current)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = includeSubdomains,
                            onCheckedChange = { includeSubdomains = it },
                        )
                        Text("Include subdomains")
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = host.trim().isNotEmpty() && username.trim().isNotEmpty(),
                    onClick = {
                        val plain = if (password.isNotEmpty() || current == null) {
                            password
                        } else {
                            current.decryptedPassword()
                        }
                        onUpsert(
                            SavedHttpCredentialEntity.create(
                                id = current?.id ?: UUID.randomUUID().toString(),
                                hostPattern = host,
                                includeSubdomains = includeSubdomains,
                                username = username,
                                plainPassword = plain,
                            ),
                        )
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
            title = { Text("Clear all saved credentials?") },
            text = { Text("This deletes all ${items.size} stored HTTP credentials.") },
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
