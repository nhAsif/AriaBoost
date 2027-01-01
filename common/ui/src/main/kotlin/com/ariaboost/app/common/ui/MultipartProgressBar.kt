package com.ariaboost.app.common.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class ProgressSegment(
    val startFraction: Float,
    val endFraction: Float,
    val active: Boolean = false,
)

private const val IndeterminateSegmentWidthFraction = 0.35f
private const val IndeterminateAnimationDurationMs = 1200
private val OverlayInsideMinHeight = 18.dp

@Composable
fun SegmentedPartsProgressBar(
    progress: Float,
    segmentCount: Int = 8,
    barHeight: Dp = 10.dp,
    gap: Dp = 4.dp,
    indeterminate: Boolean = false,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    fillColor: Color = MaterialTheme.colorScheme.primary,
    activeSegmentColor: Color = MaterialTheme.colorScheme.primaryContainer,
    modifier: Modifier = Modifier,
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val count = segmentCount.coerceIn(2, 16)
    val filledExact = clampedProgress * count
    val fullSegments = filledExact.toInt().coerceIn(0, count)
    val hasPartial = (filledExact - fullSegments) > 0.05f && fullSegments < count

    val reducedMotion = LocalReducedMotion.current
    val pulseIndex = if (indeterminate && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "segmented_parts_pulse")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = count.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "pulse_index",
        )
        animated.toInt().coerceIn(0, count - 1)
    } else {
        -1
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                progressBarRangeInfo = if (indeterminate) {
                    ProgressBarRangeInfo.Indeterminate
                } else {
                    ProgressBarRangeInfo(current = clampedProgress, range = 0f..1f)
                }
            },
        horizontalArrangement = Arrangement.spacedBy(gap),
    ) {
        repeat(count) { index ->
            val segColor = when {
                indeterminate && index == pulseIndex -> fillColor
                indeterminate && (index == (pulseIndex + 1) % count || index == (pulseIndex - 1 + count) % count) -> activeSegmentColor
                !indeterminate && index < fullSegments -> fillColor
                !indeterminate && index == fullSegments && hasPartial -> activeSegmentColor
                else -> trackColor
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(barHeight)
                    .background(color = segColor, shape = AriaBoostCornerRadius.Full),
            )
        }
    }
}

@Composable
fun MultipartProgressBar(
    progress: Float,
    segments: List<ProgressSegment> = emptyList(),
    showChunks: Boolean = true,
    barHeight: Dp = 8.dp,
    overlayText: String = "",
    indeterminate: Boolean = false,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    fillColor: Color = MaterialTheme.colorScheme.primary,
    activeSegmentColor: Color = MaterialTheme.colorScheme.tertiary,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val reducedMotion = LocalReducedMotion.current

    val indeterminateStart = if (indeterminate && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "multipart_progress_indeterminate")
        val animated by transition.animateFloat(
            initialValue = -IndeterminateSegmentWidthFraction,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = IndeterminateAnimationDurationMs,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
            label = "indeterminate_offset",
        )
        animated
    } else {
        (1f - IndeterminateSegmentWidthFraction) / 2f
    }

    val semanticsModifier = Modifier.semantics {
        progressBarRangeInfo = if (indeterminate) {
            ProgressBarRangeInfo.Indeterminate
        } else {
            ProgressBarRangeInfo(
                current = clampedProgress,
                range = 0f..1f,
            )
        }
    }

    val hasOverlayText = overlayText.isNotBlank()
    val drawTextInside = hasOverlayText && barHeight >= OverlayInsideMinHeight

    if (hasOverlayText && !drawTextInside) {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Sm),
        ) {
            ProgressBarCanvas(
                progress = clampedProgress,
                segments = segments,
                showChunks = showChunks,
                indeterminate = indeterminate,
                indeterminateStart = indeterminateStart,
                trackColor = trackColor,
                fillColor = fillColor,
                activeSegmentColor = activeSegmentColor,
                modifier = Modifier
                    .weight(1f)
                    .height(barHeight)
                    .then(semanticsModifier),
            )
            Text(
                text = overlayText,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = textColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(barHeight)
                .then(semanticsModifier),
            contentAlignment = Alignment.Center,
        ) {
            ProgressBarCanvas(
                progress = clampedProgress,
                segments = segments,
                showChunks = showChunks,
                indeterminate = indeterminate,
                indeterminateStart = indeterminateStart,
                trackColor = trackColor,
                fillColor = fillColor,
                activeSegmentColor = activeSegmentColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight),
            )
            if (drawTextInside) {
                Text(
                    text = overlayText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = textColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = AriaBoostSpacing.Sm),
                )
            }
        }
    }
}

@Composable
private fun ProgressBarCanvas(
    progress: Float,
    segments: List<ProgressSegment>,
    showChunks: Boolean,
    indeterminate: Boolean,
    indeterminateStart: Float,
    trackColor: Color,
    fillColor: Color,
    activeSegmentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas

        val radius = height / 2f
        val trackCorner = CornerRadius(radius, radius)

        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = Size(width, height),
            cornerRadius = trackCorner,
        )

        if (indeterminate) {
            val startPx = (indeterminateStart * width).coerceIn(0f, width)
            val endPx = ((indeterminateStart + IndeterminateSegmentWidthFraction) * width).coerceIn(0f, width)
            val segWidth = endPx - startPx
            if (segWidth > 0f) {
                val segRadius = radius.coerceAtMost(segWidth / 2f)
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(startPx, 0f),
                    size = Size(segWidth, height),
                    cornerRadius = CornerRadius(segRadius, segRadius),
                )
            }
        } else if (showChunks && segments.isNotEmpty()) {
            for (index in segments.indices) {
                val segment = segments[index]
                val startFraction = segment.startFraction.coerceIn(0f, 1f)
                val endFraction = segment.endFraction.coerceIn(0f, 1f)
                if (endFraction <= startFraction) continue

                val startPx = startFraction * width
                val segWidth = (endFraction - startFraction) * width
                val segRadius = radius.coerceAtMost(segWidth / 2f)
                val segColor = if (segment.active) activeSegmentColor else fillColor

                drawRoundRect(
                    color = segColor,
                    topLeft = Offset(startPx, 0f),
                    size = Size(segWidth, height),
                    cornerRadius = CornerRadius(segRadius, segRadius),
                )
            }
        } else if (progress > 0f) {
            val fillWidth = width * progress
            val fillRadius = radius.coerceAtMost(fillWidth / 2f)
            drawRoundRect(
                color = fillColor,
                topLeft = Offset.Zero,
                size = Size(fillWidth, height),
                cornerRadius = CornerRadius(fillRadius, fillRadius),
            )
        }
    }
}

@Composable
fun DockedQueueProgressBar(
    progress: Float,
    summaryText: String,
    modifier: Modifier = Modifier,
    fileName: String? = null,
    segments: List<ProgressSegment> = emptyList(),
    showChunks: Boolean = true,
    indeterminate: Boolean = false,
    barHeight: Dp = 6.dp,
    overlayText: String = "",
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    fillColor: Color = MaterialTheme.colorScheme.primary,
    activeSegmentColor: Color = MaterialTheme.colorScheme.tertiary,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    onClick: (() -> Unit)? = null,
) {
    val surfaceModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }

    Surface(
        modifier = surfaceModifier,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
        ) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = AriaBoostSpacing.Lg,
                        vertical = AriaBoostSpacing.Sm,
                    ),
                verticalArrangement = Arrangement.spacedBy(AriaBoostSpacing.Xs),
            ) {
                if (!fileName.isNullOrBlank()) {
                    Text(
                        text = fileName,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = textColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MultipartProgressBar(
                    progress = progress,
                    segments = segments,
                    showChunks = showChunks,
                    barHeight = barHeight,
                    overlayText = overlayText,
                    indeterminate = indeterminate,
                    trackColor = trackColor,
                    fillColor = fillColor,
                    activeSegmentColor = activeSegmentColor,
                    textColor = textColor,
                )
                if (summaryText.isNotBlank()) {
                    Text(
                        text = summaryText,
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
