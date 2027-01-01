package com.ariaboost.app.feature.browser

import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariaboost.app.component.browser.NewsArticle
import com.ariaboost.app.component.browser.NewsHiddenEntity
import com.ariaboost.app.component.browser.SearchEngineId
import com.ariaboost.app.component.browser.SearchSuggestionItem
import com.ariaboost.app.component.browser.ShortcutTileEntity

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun StartPageScreen(
    searchEngine: SearchEngineId,
    isIncognito: Boolean,
    simpleMode: Boolean,
    showNewsFeed: Boolean,
    tiles: List<ShortcutTileEntity>,
    suggestions: List<SearchSuggestionItem>,
    newsArticles: List<NewsArticle>,
    newsLoading: Boolean,
    newsError: String?,
    onSearchQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onSuggestionClick: (SearchSuggestionItem) -> Unit,
    onVoiceSearchClick: () -> Unit,
    onReverseImageSearchClick: () -> Unit,
    onTileClick: (ShortcutTileEntity) -> Unit,
    onSaveTile: (ShortcutTileEntity) -> Unit,
    onDeleteTile: (ShortcutTileEntity) -> Unit,
    onReorderTile: (ShortcutTileEntity, Int) -> Unit,
    onRefreshNews: () -> Unit,
    onOpenNews: (NewsArticle, Boolean) -> Unit,
    onShareNews: (NewsArticle) -> Unit,
    onHideNews: (kind: String, value: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var editingTile by remember { mutableStateOf<ShortcutTileEntity?>(null) }
    var showAddTileDialog by remember { mutableStateOf(false) }

    val logoBitmap = remember(searchEngine) {
        val assetPath = searchEngine.iconAssetName ?: return@remember null
        runCatching {
            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Spacer(modifier = Modifier.height(if (simpleMode) 96.dp else 36.dp))
            if (logoBitmap != null) {
                Image(
                    bitmap = logoBitmap,
                    contentDescription = searchEngine.displayName,
                    modifier = Modifier.size(64.dp),
                )
            } else {
                Text(
                    text = searchEngine.displayName,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (isIncognito) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Incognito",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = query,
                onValueChange = {
                    query = it
                    onSearchQueryChange(it)
                },
                placeholder = { Text("Search with ${searchEngine.displayName}") },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        if (query.isNotBlank()) onSubmitSearch(query)
                    },
                ),
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = {
                                query = ""
                                onSearchQueryChange("")
                            }) {
                                Text("✕", fontSize = 14.sp)
                            }
                        }
                        IconButton(onClick = onVoiceSearchClick) {
                            Text("Mic", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = onReverseImageSearchClick) {
                            Text("Img", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            if (suggestions.isNotEmpty() && query.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                ) {
                    Column {
                        suggestions.forEachIndexed { idx, item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSuggestionClick(item) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = when {
                                        item.isBookmarklet -> "JS"
                                        item.isBookmark -> "★"
                                        else -> "⌕"
                                    },
                                    modifier = Modifier.width(24.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (item.subtitle.isNotBlank()) {
                                        Text(
                                            text = item.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                            if (idx < suggestions.lastIndex) HorizontalDivider()
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        if (!simpleMode) {
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    tiles.take(ShortcutTileEntity.MAX_TILES).forEachIndexed { index, tile ->
                        var tileMenuOpen by remember { mutableStateOf(false) }
                        Column(
                            modifier = Modifier
                                .width(72.dp)
                                .combinedClickable(
                                    onClick = { onTileClick(tile) },
                                    onLongClick = { tileMenuOpen = true },
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(if (tile.circleCrop) CircleShape else RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tile.title.trim().firstOrNull()?.uppercase() ?: "?",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = tile.title,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                            DropdownMenu(
                                expanded = tileMenuOpen,
                                onDismissRequest = { tileMenuOpen = false },
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Edit") },
                                    onClick = { tileMenuOpen = false; editingTile = tile },
                                )
                                if (index > 0) {
                                    DropdownMenuItem(
                                        text = { Text("Move left") },
                                        onClick = { tileMenuOpen = false; onReorderTile(tile, index - 1) },
                                    )
                                }
                                if (index < tiles.lastIndex) {
                                    DropdownMenuItem(
                                        text = { Text("Move right") },
                                        onClick = { tileMenuOpen = false; onReorderTile(tile, index + 1) },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Delete") },
                                    onClick = { tileMenuOpen = false; onDeleteTile(tile) },
                                )
                            }
                        }
                    }

                    if (tiles.size < ShortcutTileEntity.MAX_TILES) {
                        Column(
                            modifier = Modifier
                                .width(72.dp)
                                .clickable { showAddTileDialog = true },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("+", fontSize = 24.sp, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Add", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            if (showNewsFeed) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Top Stories",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        TextButton(onClick = onRefreshNews) {
                            Text("Refresh")
                        }
                    }
                }

                if (newsLoading && newsArticles.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                } else if (newsError != null && newsArticles.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = newsError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = onRefreshNews) { Text("Retry") }
                        }
                    }
                } else {
                    items(newsArticles, key = { it.id }) { article ->
                        var menuOpen by remember { mutableStateOf(false) }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp)
                                .clickable { onOpenNews(article, false) },
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = article.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (article.summary.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = article.summary,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                    Box {
                                        IconButton(onClick = { menuOpen = true }) { Text("⋮") }
                                        DropdownMenu(
                                            expanded = menuOpen,
                                            onDismissRequest = { menuOpen = false },
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Open") },
                                                onClick = { menuOpen = false; onOpenNews(article, false) },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Open in Incognito") },
                                                onClick = { menuOpen = false; onOpenNews(article, true) },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Share") },
                                                onClick = { menuOpen = false; onShareNews(article) },
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Hide article") },
                                                onClick = {
                                                    menuOpen = false
                                                    onHideNews(NewsHiddenEntity.KIND_ARTICLE, article.id)
                                                },
                                            )
                                            if (article.source.isNotBlank()) {
                                                DropdownMenuItem(
                                                    text = { Text("Mute source: ${article.source}") },
                                                    onClick = {
                                                        menuOpen = false
                                                        onHideNews(NewsHiddenEntity.KIND_SOURCE, article.source)
                                                    },
                                                )
                                            }
                                            if (article.topic.isNotBlank()) {
                                                DropdownMenuItem(
                                                    text = { Text("Mute topic: ${article.topic}") },
                                                    onClick = {
                                                        menuOpen = false
                                                        onHideNews(NewsHiddenEntity.KIND_TOPIC, article.topic)
                                                    },
                                                )
                                            }
                                        }
                                    }
                                }
                                val meta = listOf(article.source, article.topic, article.published)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                if (meta.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = meta,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(48.dp)) }
    }

    if (showAddTileDialog) {
        ShortcutTileDialog(
            existing = null,
            onDismiss = { showAddTileDialog = false },
            onSave = {
                onSaveTile(it)
                showAddTileDialog = false
            },
        )
    }

    val tileToEdit = editingTile
    if (tileToEdit != null) {
        ShortcutTileDialog(
            existing = tileToEdit,
            onDismiss = { editingTile = null },
            onSave = {
                onSaveTile(it)
                editingTile = null
            },
            onDelete = {
                onDeleteTile(it)
                editingTile = null
            },
        )
    }
}
