package com.ariaboost.app.feature.downloads

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ariaboost.app.common.ui.AriaBoostSpacing

private val commonExtensions = listOf(
    ".mp4", ".mkv", ".webm", ".mp3", ".m4a", ".flac",
    ".zip", ".rar", ".7z", ".apk", ".pdf", ".epub",
    ".jpg", ".png", ".srt", ".iso",
)

@Composable
fun QuickExtensionPicker(
    onSelectExtension: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs),
    ) {
        commonExtensions.forEach { ext ->
            AssistChip(
                onClick = { onSelectExtension(ext) },
                label = { Text(ext) },
            )
        }
    }
}
