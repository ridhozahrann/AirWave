package com.airwave.wifianalyzer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.model.ScanHistoryEntry
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors

/**
 * Sparkline over the stored scan history: bars show how many access points
 * were visible, the line follows the connected network's signal. Unlike the
 * three-minute signal chart on the Status screen this one spans many scans,
 * so a gradually worsening spot becomes obvious.
 */
@Composable
fun ScanHistoryTrendChart(
    entries: List<ScanHistoryEntry>,
    modifier: Modifier = Modifier
) {
    if (entries.size < 2) return

    val semantic = LocalSemanticColors.current
    val points = remember(entries) { entries.takeLast(30) }
    val latestRssi = points.lastOrNull { it.connectedRssiDbm != null }?.connectedRssiDbm ?: -100
    val lineColor = semantic.colorFor(ChannelUtils.rssiToQuality(latestRssi))
    val barColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    val dotColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val maxAp = points.maxOf { it.apCount }.coerceAtLeast(1)

    val description = remember(points) {
        val newest = points.last()
        val apCounts = points.map { it.apCount }
        val rssiValues = points.mapNotNull { it.connectedRssiDbm }
        buildString {
            append("Tren ${points.size} pemindaian terakhir. ")
            append("Jumlah AP antara ${apCounts.min()} dan ${apCounts.max()}, terakhir ${newest.apCount}. ")
            if (rssiValues.size >= 2) {
                append("Sinyal HP antara ${rssiValues.min()} dan ${rssiValues.max()} dBm, ")
                append("terakhir ${rssiValues.last()} dBm.")
            } else {
                append("Sinyal HP belum cukup sampel.")
            }
        }
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .semantics { contentDescription = description }
    ) {
        val topPad = 6.dp.toPx()
        val bottomPad = 6.dp.toPx()
        val plotW = size.width.coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val barAreaH = plotH * 0.42f
        val bottom = topPad + plotH
        val baselineY = bottom

        // Signal line uses the same dBm window as the Status screen chart.
        fun dbmToY(dbm: Int): Float {
            val norm = (dbm.coerceIn(-95, -30) + 95f) / 65f
            return topPad + plotH * (1f - norm)
        }

        // Thin baseline so an empty-looking chart still reads as a chart.
        drawLine(
            color = gridColor,
            start = Offset(0f, baselineY),
            end = Offset(plotW, baselineY),
            strokeWidth = 1.dp.toPx()
        )

        val slot = plotW / points.size
        val barWidth = (slot * 0.55f).coerceAtLeast(2.dp.toPx())
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        points.forEachIndexed { index, entry ->
            val cx = slot * (index + 0.5f)
            val barH = barAreaH * (entry.apCount.toFloat() / maxAp)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(cx - barWidth / 2f, baselineY - barH),
                size = Size(barWidth, barH),
                cornerRadius = radius
            )
        }

        // Build one path per unbroken run of RSSI samples: a null reading (for
        // example while the phone was disconnected) must not fake a drop.
        val runs = mutableListOf<MutableList<Offset>>()
        var current = mutableListOf<Offset>()
        points.forEachIndexed { index, entry ->
            val rssi = entry.connectedRssiDbm
            val cx = slot * (index + 0.5f)
            if (rssi == null) {
                if (current.isNotEmpty()) runs += current
                current = mutableListOf()
            } else {
                current += Offset(cx, dbmToY(rssi))
            }
        }
        if (current.isNotEmpty()) runs += current

        runs.forEach { run ->
            if (run.size >= 2) {
                val path = Path().apply {
                    moveTo(run.first().x, run.first().y)
                    run.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(path = path, color = lineColor, style = Stroke(width = 1.8.dp.toPx()))
            }
            run.forEach { drawCircle(color = dotColor, radius = 2.dp.toPx(), center = it) }
        }
    }
}
