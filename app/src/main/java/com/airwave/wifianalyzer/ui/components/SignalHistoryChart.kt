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
    // Colour follows the semantic system: a weak signal draws red instead of
    // always-green, matching every other readout in the app.
    val lineColor = semantic.colorFor(
        ChannelUtils.rssiToQuality(samples.lastOrNull()?.rssiDbm ?: -100)
    )
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = remember(labelColor) {
        TextStyle(
            color = labelColor,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace
        )
    }
    val description = remember(samples) {
        if (samples.size < 2) {
            "Grafik riwayat sinyal. Menunggu sampel sinyal."
        } else {
            val first = samples.first().rssiDbm
            val last = samples.last().rssiDbm
            val lowest = samples.minOf { it.rssiDbm }
            val highest = samples.maxOf { it.rssiDbm }
            "Grafik riwayat sinyal dari ${samples.size} sampel. " +
                "Awal $first dBm, terakhir $last dBm, terendah $lowest dBm, tertinggi $highest dBm."
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .semantics { contentDescription = description }
    ) {
        val leftPad = 34.dp.toPx()
        val rightPad = 8.dp.toPx()
        val topPad = 6.dp.toPx()
        val bottomPad = 6.dp.toPx()
        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val minDbm = -95f
        val maxDbm = -30f

        fun dbmToY(dbm: Int): Float {
            val norm = ((dbm.coerceIn(-95, -30) - minDbm) / (maxDbm - minDbm))
            return topPad + plotH * (1f - norm)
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

        if (samples.size < 2) {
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

        val stepX = plotW / (samples.size - 1).toFloat()
        val points = samples.mapIndexed { index, sample ->
            Offset(leftPad + stepX * index, dbmToY(sample.rssiDbm))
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
    }
}
