package com.myworkout.app.ui.report

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.myworkout.app.domain.VolumeBarPoint
import com.myworkout.app.domain.WorkoutMetricsCalculator

/**
 * Ultra-lightweight inline sparkline drawn once on Canvas (zero animations).
 */
@Composable
fun MiniSparkline(
    values: List<Float>,
    modifier: Modifier = Modifier,
) {
    if (values.size < 2) return
    val lineColor = MaterialTheme.colorScheme.primary
    val dotColor = MaterialTheme.colorScheme.primary

    Canvas(modifier = modifier) {
        val min = values.minOrNull() ?: 0f
        val max = values.maxOrNull() ?: 1f
        val range = (max - min).takeIf { it > 0.001f } ?: 1f
        val pad = 3.dp.toPx()
        val w = (size.width - pad * 2).coerceAtLeast(1f)
        val h = (size.height - pad * 2).coerceAtLeast(1f)

        val path = Path()
        values.forEachIndexed { idx, v ->
            val x = pad + w * (idx.toFloat() / (values.size - 1))
            val y = if (max - min <= 0.001f) pad + h / 2f else pad + h * (1f - (v - min) / range)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        val lastX = pad + w
        val lastV = values.last()
        val lastY = if (max - min <= 0.001f) pad + h / 2f else pad + h * (1f - (lastV - min) / range)
        drawCircle(color = dotColor, radius = 2.4.dp.toPx(), center = Offset(lastX, lastY))
    }
}

/**
 * Minimal OLED line chart with points and min/max edge labels.
 */
@Composable
fun MinimalLineChart(
    values: List<Float>,
    minLabel: String,
    maxLabel: String,
    modifier: Modifier = Modifier,
) {
    if (values.isEmpty()) return
    val lineColor = MaterialTheme.colorScheme.primary
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(text = maxLabel, style = MaterialTheme.typography.labelSmall, color = labelColor)
            Text(text = "${values.size} sessioni", style = MaterialTheme.typography.labelSmall, color = labelColor)
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
        ) {
            val min = values.minOrNull() ?: 0f
            val max = values.maxOrNull() ?: 1f
            val range = (max - min).takeIf { it > 0.001f } ?: 1f
            val pad = 8.dp.toPx()
            val w = (size.width - pad * 2).coerceAtLeast(1f)
            val h = (size.height - pad * 2).coerceAtLeast(1f)

            val points = values.mapIndexed { idx, v ->
                val x = if (values.size == 1) size.width / 2f else pad + w * (idx.toFloat() / (values.size - 1))
                val y = if (max - min <= 0.001f) pad + h / 2f else pad + h * (1f - (v - min) / range)
                Offset(x, y)
            }

            if (points.size >= 2) {
                val path = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
                }
                drawPath(
                    path = path,
                    color = lineColor,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }

            points.forEachIndexed { idx, pt ->
                drawCircle(
                    color = lineColor,
                    radius = if (idx == points.lastIndex) 4.dp.toPx() else 2.8.dp.toPx(),
                    center = pt,
                )
            }
        }

        Text(
            text = minLabel,
            style = MaterialTheme.typography.labelSmall,
            color = labelColor,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/**
 * Minimal vertical bar chart: last bar highlighted in emerald, previous in muted gray.
 */
@Composable
fun MinimalBarChart(
    points: List<VolumeBarPoint>,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) return
    val activeBar = MaterialTheme.colorScheme.primary
    val mutedBar = MaterialTheme.colorScheme.surfaceContainerHigh
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val maxVal = points.maxOf { it.value }.coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "max ${WorkoutMetricsCalculator.formatKg(maxVal)} kg",
                style = MaterialTheme.typography.labelSmall,
                color = labelColor,
            )
            Text(
                text = "${WorkoutMetricsCalculator.formatKg(points.last().value)} kg",
                style = MaterialTheme.typography.labelSmall,
                color = activeBar,
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp),
        ) {
            val count = points.size
            val gap = 8.dp.toPx()
            val totalGap = gap * (count - 1).coerceAtLeast(0)
            val barWidth = ((size.width - totalGap) / count).coerceAtLeast(6.dp.toPx())
            val radius = CornerRadius(4.dp.toPx(), 4.dp.toPx())

            points.forEachIndexed { idx, pt ->
                val ratio = (pt.value / maxVal).toFloat().coerceIn(0f, 1f)
                val barH = if (pt.value > 0.0) (size.height * ratio).coerceAtLeast(4.dp.toPx()) else 2.dp.toPx()
                val left = idx * (barWidth + gap)
                val top = size.height - barH
                drawRoundRect(
                    color = if (idx == points.lastIndex) activeBar else mutedBar,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barH),
                    cornerRadius = radius,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            points.forEach { pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
