package com.ariaboost.app.feature.grabber

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.common.ui.AriaBoostSpacing
import com.ariaboost.app.common.ui.R as DesignR
import com.ariaboost.app.common.utils.DownloadUtils
import com.ariaboost.app.component.extractors.GrabbedItem
import com.ariaboost.app.component.extractors.GrabbedItemType
import com.ariaboost.app.component.extractors.GrabberSortField

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GrabberScreen(
    state: GrabberUiState,
    onBack: () -> Unit,
    onUrlChange: (String) -> Unit,
    onStartCrawl: () -> Unit,
    onStopCrawl: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (GrabberSortField, Boolean) -> Unit,
    onToggleSkipUrls: (Boolean) -> Unit,
    onToggleSkipFiles: (Boolean) -> Unit,
    onToggleItem: (String) -> Unit,
    onSelectAll: (Boolean) -> Unit,
    onQueueSelected: () -> Unit,
    onExportText: () -> Unit,
    onExportJson: () -> Unit,
    onOpenDepthDialog: () -> Unit,
    onOpenFilterDialog: () -> Unit,
    onOpenDropboxToken: () -> Unit,
    onOpenMegaLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var sortMenuOpen by remember { mutableStateOf(false) }
    var moreMenuOpen by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { Text("Link Grabber") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(DesignR.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onOpenFilterDialog) {
                        Icon(painterResource(DesignR.drawable.ic_category), contentDescription = "Filter")
                    }
                    Box {
                        IconButton(onClick = { sortMenuOpen = true }) {
                            Icon(painterResource(DesignR.drawable.ic_sort), contentDescription = "Sort")
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false },
                        ) {
                            GrabberSortField.entries.forEach { field ->
                                DropdownMenuItem(
                                    text = { Text("${field.label} (Asc)") },
                                    onClick = {
                                        sortMenuOpen = false
                                        onSortChange(field, true)
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("${field.label} (Desc)") },
                                    onClick = {
                                        sortMenuOpen = false
                                        onSortChange(field, false)
                                    },
                                )
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { moreMenuOpen = true }) {
                            Icon(painterResource(DesignR.drawable.ic_more_vert), contentDescription = "More")
                        }
                        DropdownMenu(
                            expanded = moreMenuOpen,
                            onDismissRequest = { moreMenuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Depth (${state.maxDepth}) & threads (${state.threadCount})") },
                                onClick = {
                                    moreMenuOpen = false
                                    onOpenDepthDialog()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Export links (Text)") },
                                onClick = {
                                    moreMenuOpen = false
                                    onExportText()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Export links (JSON)") },
                                onClick = {
                                    moreMenuOpen = false
                                    onExportJson()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (state.hasDropboxToken) "Update Dropbox token" else "Set Dropbox token") },
                                onClick = {
                                    moreMenuOpen = false
                                    onOpenDropboxToken()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (state.hasMegaSession) "Update MEGA login" else "MEGA login") },
                                onClick = {
                                    moreMenuOpen = false
                                    onOpenMegaLogin()
                                },
                            )
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
                    horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            val allSelected = state.visibleItems.isNotEmpty() && state.selectedCount == state.visibleItems.size
                            onSelectAll(!allSelected)
                        },
                    ) {
                        Text(
                            if (state.visibleItems.isNotEmpty() && state.selectedCount == state.visibleItems.size) {
                                "Select none"
                            } else {
                                "Select all"
                            },
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        enabled = state.selectedCount > 0,
                        onClick = onQueueSelected,
                    ) {
                        Text("Download (${state.selectedCount})")
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AriaBoostSpacing.Lg, vertical = AriaBoostSpacing.Sm),
                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = state.urlInput,
                        onValueChange = onUrlChange,
                        label = { Text("Website or cloud URL") },
                        placeholder = { Text("https://example.com") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    if (state.progress.running) {
                        OutlinedButton(onClick = onStopCrawl) { Text("Stop") }
                    } else {
                        Button(onClick = onStartCrawl) { Text("Grab") }
                    }
                }

                if (state.progress.running) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Visited ${state.progress.visitedPages} pages · ${state.progress.itemsFound} links",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                state.errorBanner?.let { banner ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(AriaBoostSpacing.Sm),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
                ) {
                    FilterChip(
                        selected = state.skipExistingUrls,
                        onClick = { onToggleSkipUrls(!state.skipExistingUrls) },
                        label = { Text("Skip queued URLs") },
                    )
                    FilterChip(
                        selected = state.skipExistingFiles,
                        onClick = { onToggleSkipFiles(!state.skipExistingFiles) },
                        label = { Text("Skip existing files") },
                    )
                }

                if (state.allItems.isNotEmpty()) {
                    OutlinedTextField(
                        value = state.filter.query,
                        onValueChange = onSearchChange,
                        label = { Text("Search ${state.visibleItems.size} of ${state.allItems.size} links") },
                        leadingIcon = {
                            Icon(painterResource(DesignR.drawable.ic_search), contentDescription = null)
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            HorizontalDivider()

            if (state.visibleItems.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(AriaBoostSpacing.Xl),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (state.progress.running) {
                            "Scanning page for links and media..."
                        } else {
                            "Enter a website, Google Drive, Dropbox, or MEGA link and tap Grab."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(state.visibleItems, key = { it.id }) { item ->
                        GrabbedItemRow(item = item, onToggle = { onToggleItem(item.id) })
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun GrabbedItemRow(
    item: GrabbedItem,
    onToggle: () -> Unit,
) {
    val iconRes = when (item.type) {
        GrabbedItemType.VIDEO, GrabbedItemType.STREAM -> DesignR.drawable.ic_video
        GrabbedItemType.AUDIO -> DesignR.drawable.ic_audio
        GrabbedItemType.IMAGE -> DesignR.drawable.ic_image
        GrabbedItemType.ARCHIVE -> DesignR.drawable.ic_archive
        GrabbedItemType.APP -> DesignR.drawable.ic_apk
        else -> DesignR.drawable.ic_file
    }
    val meta = buildList {
        add(item.type.label)
        if (item.extension.isNotBlank()) add(item.extension.uppercase())
        if (item.sizeBytes > 0L) add(DownloadUtils.formatBytes(item.sizeBytes))
        if (item.alreadyInQueue) add("In queue")
        if (item.alreadyOnDisk) add("On disk")
    }.joinToString(" · ")

    ListItem(
        modifier = Modifier.clickable(onClick = onToggle),
        leadingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = item.selected, onCheckedChange = { onToggle() })
                Spacer(Modifier.width(AriaBoostSpacing.Xs))
                Icon(painterResource(iconRes), contentDescription = item.type.label)
            }
        },
        headlineContent = {
            Text(
                text = item.fileName,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Column {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = item.url,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    )
}
