package com.ariaboost.app.common.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun SpeedGraph(
    samples: List<Long>,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    gridColor: Color = MaterialTheme.colorScheme.outlineVariant,
) {
    val maxSample = (samples.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(140.dp)
            .semantics {
                contentDescription = if (samples.isEmpty()) {
                    "No speed history recorded yet"
                } else {
                    "Download speed graph with ${samples.size} samples"
                }
            },
    ) {
        val w = size.width
        val h = size.height
        val padTop = 8.dp.toPx()
        val padBottom = 8.dp.toPx()
        val chartH = (h - padTop - padBottom).coerceAtLeast(1f)

        // Subtle horizontal reference guides at 0%, 50%, 100%.
        listOf(0f, 0.5f, 1f).forEach { frac ->
            val y = padTop + chartH * frac
            drawLine(
                color = gridColor.copy(alpha = 0.5f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx(),
            )
        }

        if (samples.size < 2) {
            if (samples.size == 1) {
                val y = padTop + chartH * (1f - (samples[0].toFloat() / maxSample.toFloat()))
                drawCircle(color = lineColor, radius = 4.dp.toPx(), center = Offset(w / 2f, y))
            }
            return@Canvas
        }

        val stepX = w / (samples.size - 1).coerceAtLeast(1)
        val linePath = Path()
        val fillPath = Path()

        samples.forEachIndexed { index, value ->
            val x = index * stepX
            val normalized = (value.toFloat() / maxSample.toFloat()).coerceIn(0f, 1f)
            val y = padTop + chartH * (1f - normalized)
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, padTop + chartH)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo((samples.size - 1) * stepX, padTop + chartH)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.24f), lineColor.copy(alpha = 0.0f)),
                startY = padTop,
                endY = padTop + chartH,
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}
