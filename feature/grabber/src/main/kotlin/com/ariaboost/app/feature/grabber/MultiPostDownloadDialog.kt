package com.ariaboost.app.feature.grabber

import androidx.compose.runtime.Composable
import com.ariaboost.app.component.extractors.SocialMediaItem

@Composable
fun MultiPostDownloadDialog(
    platformLabel: String,
    items: List<SocialMediaItem>,
    onDismiss: () -> Unit,
    onConfirm: (selected: List<SocialMediaItem>, useTitleAsFilename: Boolean, wifiOnly: Boolean) -> Unit,
) {
    SocialMediaDownloadDialog(
        title = "$platformLabel (${items.size} items)",
        items = items,
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}
