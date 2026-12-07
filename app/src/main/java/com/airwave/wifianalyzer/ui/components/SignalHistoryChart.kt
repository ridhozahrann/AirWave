package com.airwave.wifianalyzer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.model.SignalSample
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors

@Composable
fun SignalHistoryChart(
    samples: List<SignalSample>,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val latestRssi = samples.lastOrNull()?.rssiDbm ?: -60
    val lineColor = semantic.colorFor(ChannelUtils.rssiToQuality(latestRssi))
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = remember(labelColor) {
        TextStyle(
            color = labelColor,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace
        )
    }
    val visibleSamples = remember(samples) {
        if (samples.isEmpty()) {
            emptyList()
        } else {
            val cutoff = samples.last().timestampMillis - 180_000L
            samples.filter { it.timestampMillis >= cutoff }
        }
    }
    val description = remember(visibleSamples) {
        if (visibleSamples.size < 2) {
            "Grafik riwayat sinyal. Menunggu sampel sinyal."
        } else {
            val first = visibleSamples.first().rssiDbm
            val last = visibleSamples.last().rssiDbm
            val lowest = visibleSamples.minOf { it.rssiDbm }
            val highest = visibleSamples.maxOf { it.rssiDbm }
            "Grafik riwayat sinyal dari ${visibleSamples.size} sampel. " +
                "Awal $first dBm, terakhir $last dBm, terendah $lowest dBm, tertinggi $highest dBm."
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(106.dp)
            .semantics { contentDescription = description }
    ) {
        val sampleTimeMeasured = textMeasurer.measure("Kini", axisStyle)
        val leftPad = 34.dp.toPx()
        val rightPad = 8.dp.toPx()
        val topPad = 6.dp.toPx()
        val bottomPad = (sampleTimeMeasured.size.height + 6.dp.toPx()).coerceAtLeast(18.dp.toPx())
        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val minDbm = -95f
        val maxDbm = -30f

        fun dbmToY(dbm: Int): Float {
            val norm = ((dbm.coerceIn(-95, -30) - minDbm) / (maxDbm - minDbm))
            return topPad + plotH * (1f - norm)
        }

        // Semantic threshold reference lines (-65 GOOD / -75 MODERATE)
        listOf(-65 to semantic.good.copy(alpha = 0.25f), -75 to semantic.weak.copy(alpha = 0.25f)).forEach { (dbm, tint) ->
            val y = dbmToY(dbm)
            drawLine(
                color = tint,
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(2f, 4f), 0f)
            )
        }

        listOf(-90, -70, -50).forEach { dbm ->
            val y = dbmToY(dbm)
            drawLine(
                color = gridColor.copy(alpha = 0.8f),
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
            )
            val measured = textMeasurer.measure("$dbm", axisStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(leftPad - measured.size.width - 4.dp.toPx(), y - measured.size.height / 2f)
            )
        }

        if (visibleSamples.size < 2) {
            val measured = textMeasurer.measure("Menunggu sampel sinyal…", axisStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    leftPad + (plotW - measured.size.width) / 2f,
                    topPad + (plotH - measured.size.height) / 2f
                )
            )
            return@Canvas
        }

        val startMs = visibleSamples.first().timestampMillis
        val endMs = visibleSamples.last().timestampMillis
        val spanMs = (endMs - startMs).coerceAtLeast(1L)

        val points = visibleSamples.mapIndexed { index, sample ->
            val fraction = if (endMs > startMs) {
                ((sample.timestampMillis - startMs).toFloat() / spanMs.toFloat()).coerceIn(0f, 1f)
            } else {
                index.toFloat() / (visibleSamples.size - 1).toFloat()
            }
            Offset(leftPad + plotW * fraction, dbmToY(sample.rssiDbm))
        }

        val linePath = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, topPad + plotH)
            lineTo(points.first().x, topPad + plotH)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.22f), Color.Transparent),
                startY = topPad,
                endY = topPad + plotH
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 1.8.dp.toPx())
        )
        drawCircle(color = lineColor, radius = 2.6.dp.toPx(), center = points.last())

        val spanSec = (spanMs / 1000L).coerceAtLeast(1L)
        val startLabel = if (spanSec >= 60L) {
            "-${(spanSec / 60L).coerceAtMost(3L)}m"
        } else {
            "-${spanSec}d"
        }
        val startMeasured = textMeasurer.measure(startLabel, axisStyle)
        val labelY = topPad + plotH + 4.dp.toPx()
        drawText(
            textLayoutResult = startMeasured,
            topLeft = Offset(leftPad, labelY)
        )
        drawText(
            textLayoutResult = sampleTimeMeasured,
            topLeft = Offset(size.width - rightPad - sampleTimeMeasured.size.width, labelY)
        )
    }
}
