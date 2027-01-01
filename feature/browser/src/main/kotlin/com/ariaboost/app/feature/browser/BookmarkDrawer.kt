package com.ariaboost.app.feature.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ariaboost.app.component.browser.BookmarkEntity
import com.ariaboost.app.component.browser.BookmarkHierarchy

@Composable
fun BookmarkDrawerContent(
    bookmarks: List<BookmarkEntity>,
    foldersFirst: Boolean,
    isCurrentPageBookmarked: Boolean,
    onToggleCurrentBookmark: () -> Unit,
    onBookmarkClick: (BookmarkEntity) -> Unit,
    onOpenManager: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentFolderId by remember { mutableLongStateOf(BookmarkEntity.ROOT_FOLDER_ID) }
    var searchQuery by remember { mutableStateOf("") }

    val displayed = remember(bookmarks, currentFolderId, searchQuery, foldersFirst) {
        val q = searchQuery.trim().lowercase()
        if (q.isNotEmpty()) {
            bookmarks.filter {
                !it.isFolder && (it.title.lowercase().contains(q) || it.url.lowercase().contains(q))
            }
        } else {
            BookmarkHierarchy.sortedChildren(bookmarks, currentFolderId, foldersFirst)
        }
    }

    val breadcrumbs = remember(bookmarks, currentFolderId) {
        BookmarkHierarchy.folderPath(bookmarks, currentFolderId)
    }

    Surface(
        modifier = modifier
            .width(300.dp)
            .fillMaxHeight(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Bookmarks",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Row {
                    IconButton(onClick = onToggleCurrentBookmark) {
                        Text(if (isCurrentPageBookmarked) "★" else "☆")
                    }
                    TextButton(onClick = onOpenManager) { Text("Manage") }
                    IconButton(onClick = onClose) { Text("✕") }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search bookmarks") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )

            if (searchQuery.isBlank() && currentFolderId != BookmarkEntity.ROOT_FOLDER_ID) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            currentFolderId = breadcrumbs.dropLast(1).lastOrNull()?.id
                                ?: BookmarkEntity.ROOT_FOLDER_ID
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("↑", color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = breadcrumbs.lastOrNull()?.title ?: "Up",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            HorizontalDivider()

            LazyColumn(modifier = Modifier.weight(1f)) {
                items(displayed, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (item.isFolder) {
                                    currentFolderId = item.id
                                } else {
                                    onBookmarkClick(item)
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(if (item.isFolder) "📁" else "🔖")
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title.ifBlank { item.url },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!item.isFolder && item.url.isNotBlank()) {
                                Text(
                                    text = item.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }
}
