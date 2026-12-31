package com.ariaboost.app.feature.downloads

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.ariaboost.app.common.ui.AriaBoostSpacing

private val commonExtensions = listOf(
    ".mp4", ".mkv", ".webm", ".mp3", ".m4a", ".flac",
    ".zip", ".rar", ".7z", ".apk", ".pdf", ".epub",
    ".jpg", ".png", ".srt", ".iso",
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
            OutlinedButton(
                onClick = { onSelectExtension(ext) },
                shapes = ButtonDefaults.shapesFor(ButtonDefaults.ExtraSmallContainerHeight),
                contentPadding = PaddingValues(horizontal = AriaBoostSpacing.Md),
                modifier = Modifier.height(ButtonDefaults.ExtraSmallContainerHeight),
            ) {
                Text(ext, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
