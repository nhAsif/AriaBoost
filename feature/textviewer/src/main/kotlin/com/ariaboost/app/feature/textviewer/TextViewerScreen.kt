package com.ariaboost.app.feature.textviewer

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ariaboost.app.common.ui.AriaBoostMonoFamily

/**
 * High-performance lazy text viewer for large page sources, logs, and scripts (500 KB+).
 * Splits content into bounded line chunks rendered inside a LazyColumn so Compose never
 * hits giant-Text layout or texture limits.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextViewerScreen(
    title: String,
    content: String,
    onBack: () -> Unit,
    onSaveToFile: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var wordWrap by remember { mutableStateOf(true) }
    var textSizeSp by remember { mutableFloatStateOf(12f) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    val lines = remember(content) {
        if (content.isEmpty()) emptyList() else content.split('\n')
    }

    val matchIndices = remember(lines, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptySet()
        else lines.mapIndexedNotNull { idx, line ->
            if (line.lowercase().contains(q)) idx else null
        }.toSet()
    }

    val horizontalScroll = rememberScrollState()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = title.ifBlank { "Text Viewer" },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${lines.size} lines" +
                                if (searchQuery.isNotBlank()) " • ${matchIndices.size} matches" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Text("←", fontSize = 20.sp)
                    }
                },
                actions = {
                    IconButton(onClick = { showSearch = !showSearch }) {
                        Text("⌕", fontSize = 18.sp)
                    }
                    IconButton(onClick = { wordWrap = !wordWrap }) {
                        Text(if (wordWrap) "↩" else "→", fontSize = 16.sp)
                    }
                    IconButton(onClick = { textSizeSp = (textSizeSp - 2f).coerceAtLeast(9f) }) {
                        Text("A-", fontSize = 13.sp)
                    }
                    IconButton(onClick = { textSizeSp = (textSizeSp + 2f).coerceAtMost(24f) }) {
                        Text("A+", fontSize = 13.sp)
                    }
                    if (onSaveToFile != null) {
                        IconButton(onClick = { onSaveToFile(content) }) {
                            Text("↓", fontSize = 18.sp)
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search text") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            val listModifier = if (wordWrap) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxSize()
                    .horizontalScroll(horizontalScroll)
            }

            LazyColumn(
                modifier = listModifier.padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                itemsIndexed(lines) { index, line ->
                    val isMatch = index in matchIndices
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(if (isMatch) Color(0x55FFEB3B) else Color.Transparent)
                            .padding(vertical = 1.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Text(
                            text = "${index + 1}",
                            fontFamily = AriaBoostMonoFamily,
                            fontSize = (textSizeSp - 1f).coerceAtLeast(8f).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier
                                .widthIn(min = 40.dp)
                                .padding(end = 8.dp),
                        )
                        Text(
                            text = line.ifEmpty { " " },
                            fontFamily = AriaBoostMonoFamily,
                            fontSize = textSizeSp.sp,
                            lineHeight = (textSizeSp * 1.4f).sp,
                            softWrap = wordWrap,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}
