package com.ariaboost.app.feature.reader

import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingScreen(
    article: ExtractedArticle,
    onBack: () -> Unit,
    onSaveToArchive: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var inverted by remember { mutableStateOf(false) }
    var textSizeSp by remember { mutableFloatStateOf(18f) }
    var customTextColor by remember { mutableStateOf<Color?>(null) }
    var showAppearanceDialog by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var ttsReady by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var activeSentenceIndex by remember { mutableIntStateOf(-1) }
    var ttsInstance by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(context) {
        var tts: TextToSpeech? = null
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
                ttsReady = true
            }
        }
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val idx = utteranceId?.removePrefix("s_")?.toIntOrNull()
                if (idx != null) activeSentenceIndex = idx
            }

            override fun onDone(utteranceId: String?) {
                val idx = utteranceId?.removePrefix("s_")?.toIntOrNull() ?: return
                if (idx >= article.sentences.lastIndex) {
                    isSpeaking = false
                    activeSentenceIndex = -1
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                isSpeaking = false
            }
        })
        ttsInstance = tts
        onDispose {
            tts.stop()
            tts.shutdown()
            ttsInstance = null
        }
    }

    fun startTts(fromIndex: Int = 0) {
        val tts = ttsInstance ?: return
        if (!ttsReady || article.sentences.isEmpty()) return
        tts.stop()
        val safeStart = fromIndex.coerceIn(0, article.sentences.lastIndex)
        for (i in safeStart..article.sentences.lastIndex) {
            val mode = if (i == safeStart) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts.speak(article.sentences[i], mode, null, "s_$i")
        }
        isSpeaking = true
        activeSentenceIndex = safeStart
    }

    fun stopTts() {
        ttsInstance?.stop()
        isSpeaking = false
        activeSentenceIndex = -1
    }

    val bgColor = if (inverted) Color(0xFF121212) else MaterialTheme.colorScheme.surface
    val defaultFg = if (inverted) Color(0xFFE8E6E3) else MaterialTheme.colorScheme.onSurface
    val fgColor = customTextColor ?: defaultFg
    val highlightColor = if (inverted) Color(0xFF3E351A) else Color(0xFFFFF3B0)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = bgColor,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = article.title.ifBlank { "Reader Mode" },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = fgColor,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = bgColor),
                navigationIcon = {
                    IconButton(onClick = {
                        stopTts()
                        onBack()
                    }) {
                        Text("←", color = fgColor, fontSize = 20.sp)
                    }
                },
                actions = {
                    IconButton(onClick = { showSearch = !showSearch }) {
                        Text("⌕", color = fgColor, fontSize = 20.sp)
                    }
                    IconButton(onClick = {
                        if (isSpeaking) stopTts() else startTts(if (activeSentenceIndex >= 0) activeSentenceIndex else 0)
                    }) {
                        Text(if (isSpeaking) "■" else "▶", color = fgColor, fontSize = 18.sp)
                    }
                    IconButton(onClick = { showAppearanceDialog = true }) {
                        Text("Aa", color = fgColor, fontWeight = FontWeight.Bold)
                    }
                    if (onSaveToArchive != null) {
                        IconButton(onClick = onSaveToArchive) {
                            Text("↓", color = fgColor, fontSize = 20.sp)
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
                    placeholder = { Text("Search in article") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }

            if (isSpeaking) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Reading sentence ${(activeSentenceIndex + 1).coerceAtLeast(1)} / ${article.sentences.size}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        TextButton(onClick = { stopTts() }) {
                            Text("Stop")
                        }
                    }
                }
            }

            if (article.isEmpty) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "Could not extract article text from this page.",
                        color = fgColor,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                ) {
                    item {
                        Spacer(modifier = Modifier.height(12.dp))
                        if (article.title.isNotBlank()) {
                            Text(
                                text = article.title,
                                color = fgColor,
                                fontSize = (textSizeSp + 6).sp,
                                lineHeight = (textSizeSp + 12).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        if (article.sourceUrl.isNotBlank()) {
                            Text(
                                text = article.sourceUrl,
                                color = fgColor.copy(alpha = 0.6f),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }

                    val q = searchQuery.trim().lowercase()
                    itemsIndexed(article.sentences) { index, sentence ->
                        val isActiveTts = index == activeSentenceIndex
                        val matchesSearch = q.isNotEmpty() && sentence.lowercase().contains(q)
                        val rowBg = when {
                            isActiveTts || matchesSearch -> highlightColor
                            else -> Color.Transparent
                        }
                        Text(
                            text = sentence,
                            color = fgColor,
                            fontSize = textSizeSp.sp,
                            lineHeight = (textSizeSp * 1.55f).sp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg, RoundedCornerShape(6.dp))
                                .clickable { startTts(index) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                        )
                    }
                    item { Spacer(modifier = Modifier.height(48.dp)) }
                }
            }
        }
    }

    if (showAppearanceDialog) {
        val colorChoices = listOf(
            null to "Auto",
            Color(0xFF1F1F1F) to "Ink",
            Color(0xFF4A3B2C) to "Sepia",
            Color(0xFFE8E6E3) to "Light",
            Color(0xFF90CAF9) to "Blue",
        )
        AlertDialog(
            onDismissRequest = { showAppearanceDialog = false },
            title = { Text("Reader Appearance") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Invert colors (Dark mode)")
                        Switch(checked = inverted, onCheckedChange = { inverted = it })
                    }
                    Text("Text size: ${textSizeSp.toInt()} sp")
                    Slider(
                        value = textSizeSp,
                        onValueChange = { textSizeSp = it },
                        valueRange = 13f..28f,
                    )
                    Text("Text color")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        colorChoices.forEach { (color, label) ->
                            val selected = customTextColor == color
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clickable { customTextColor = color },
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape),
                                    color = color ?: defaultFg,
                                    border = if (selected) {
                                        androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                                    } else null,
                                ) {}
                                Spacer(modifier = Modifier.width(2.dp))
                                Text(label, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    inverted = false
                    textSizeSp = 18f
                    customTextColor = null
                }) {
                    Text("Reset")
                }
            },
            confirmButton = {
                TextButton(onClick = { showAppearanceDialog = false }) {
                    Text("Done")
                }
            },
        )
    }
}
