package com.airwave.wifianalyzer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airwave.wifianalyzer.domain.model.ChannelScore
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.WifiBand
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors

private val NeighborPalette = listOf(
    Color(0xFF0284C7),
    Color(0xFFD97706),
    Color(0xFF9333EA),
    Color(0xFFDB2777),
    Color(0xFF0D9488),
    Color(0xFFEA580C)
)

@Composable
fun ChannelChartCanvas(
    band: WifiBand,
    networks: List<ScannedWifiAp>,
    scores: List<ChannelScore>,
    connected: ConnectedWifiInfo?,
    recommendedChannel: Int?,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    val goodColor = semantic.good
    val textMeasurer = rememberTextMeasurer()

    val axisStyle = remember(labelColor) {
        TextStyle(
            color = labelColor,
            fontSize = 10.sp,
            fontFeatureSettings = "tnum"
        )
    }
    val highlightStyle = remember(goodColor) {
        TextStyle(
            color = goodColor,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum"
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (band == WifiBand.BAND_24_GHZ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
            ) {
                val leftPad = 32.dp.toPx()
                val rightPad = 12.dp.toPx()
                val topPad = 14.dp.toPx()
                val bottomPad = 24.dp.toPx()
                val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                val minCh = -1f
                val maxCh = 15f
                fun chToX(ch: Float): Float = leftPad + ((ch - minCh) / (maxCh - minCh)) * plotW
                fun dbmToY(dbm: Int): Float {
                    val norm = ((dbm.coerceIn(-100, -30) + 100) / 70f)
                    return topPad + plotH * (1f - norm)
                }

                // Horizontal dBm grid lines
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                listOf(-40, -65, -85).forEach { dbm ->
                    val y = dbmToY(dbm)
                    drawLine(
                        color = gridColor,
                        start = Offset(leftPad, y),
                        end = Offset(size.width - rightPad, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dash
                    )
                    drawText(
                        textMeasurer = textMeasurer,
                        text = "$dbm",
                        topLeft = Offset(2.dp.toPx(), y - 6.dp.toPx()),
                        style = axisStyle
                    )
                }

                // Baseline
                val baseY = topPad + plotH
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, baseY),
                    end = Offset(size.width - rightPad, baseY),
                    strokeWidth = 1.dp.toPx()
                )

                // Highlight recommended channel column gently
                if (recommendedChannel != null) {
                    val rx = chToX(recommendedChannel.toFloat())
                    drawLine(
                        color = goodColor.copy(alpha = 0.35f),
                        start = Offset(rx, topPad),
                        end = Offset(rx, baseY),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = dash
                    )
                }

                // Draw up to top 10 strongest APs for readability
                val displayedAps = networks.take(10).sortedBy { it.isConnected }
                displayedAps.forEachIndexed { index, ap ->
                    val halfSpan = if (ap.channelWidthMhz >= 40) 4f else 2f
                    val centerX = chToX(ap.channel.toFloat())
                    val leftX = chToX(ap.channel - halfSpan)
                    val rightX = chToX(ap.channel + halfSpan)
                    val peakY = dbmToY(ap.rssiDbm)

                    val isOwn = ap.isConnected || (connected?.bssid != null && ap.bssid.equals(connected.bssid, ignoreCase = true))
                    val strokeColor = if (isOwn) {
                        goodColor
                    } else {
                        NeighborPalette[index % NeighborPalette.size]
                    }

                    val curve = Path().apply {
                        moveTo(leftX, baseY)
                        cubicTo(
                            leftX + (centerX - leftX) * 0.45f,
                            baseY,
                            centerX - (centerX - leftX) * 0.45f,
                            peakY,
                            centerX,
                            peakY
                        )
                        cubicTo(
                            centerX + (rightX - centerX) * 0.45f,
                            peakY,
                            rightX - (rightX - centerX) * 0.45f,
                            baseY,
                            rightX,
                            baseY
                        )
                    }

                    drawPath(
                        path = curve,
                        color = strokeColor.copy(alpha = if (isOwn) 0.22f else 0.11f)
                    )
                    drawPath(
                        path = curve,
                        color = strokeColor,
                        style = Stroke(width = if (isOwn) 2.5.dp.toPx() else 1.5.dp.toPx())
                    )
                }

                // Channel X-axis labels (1..13)
                for (ch in 1..13) {
                    val x = chToX(ch.toFloat())
                    val isRec = ch == recommendedChannel
                    val style = if (isRec) highlightStyle else axisStyle
                    val label = if (isRec) "★$ch" else "$ch"
                    val measured = textMeasurer.measure(label, style)
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(x - measured.size.width / 2f, baseY + 4.dp.toPx())
                    )
                }
            }
        } else {
            // 5 GHz Bar Chart
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
            ) {
                val leftPad = 28.dp.toPx()
                val rightPad = 8.dp.toPx()
                val topPad = 14.dp.toPx()
                val bottomPad = 24.dp.toPx()
                val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val baseY = topPad + plotH

                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, baseY),
                    end = Offset(size.width - rightPad, baseY),
                    strokeWidth = 1.dp.toPx()
                )

                val itemCount = scores.size.coerceAtLeast(1)
                val slotW = plotW / itemCount
                val barW = (slotW * 0.56f).coerceIn(8.dp.toPx(), 26.dp.toPx())

                scores.forEachIndexed { idx, score ->
                    val cx = leftPad + slotW * idx + slotW / 2f
                    val barH = ((score.congestionScore.coerceAtLeast(6)) / 100f) * plotH
                    val barColor = when {
                        score.isRecommended -> goodColor
                        score.channel == connected?.channel && connected.band == WifiBand.BAND_5_GHZ -> primaryColor
                        else -> semantic.colorFor(score.level).copy(alpha = 0.78f)
                    }

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(cx - barW / 2f, baseY - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )

                    val label = if (score.isRecommended) "★${score.channel}" else "${score.channel}"
                    val style = if (score.isRecommended) highlightStyle else axisStyle
                    val measured = textMeasurer.measure(label, style)
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(cx - measured.size.width / 2f, baseY + 4.dp.toPx())
                    )
                }
            }
        }

        // Compact legend row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(color = goodColor, label = if (band == WifiBand.BAND_24_GHZ) "Wi-Fi Anda / ★ Rekomendasi" else "★ Rekomendasi Terbaik")
            Spacer(modifier = Modifier.width(12.dp))
            LegendDot(color = NeighborPalette[0], label = "Wi-Fi Sekitar")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(8.dp)) {
            drawCircle(color = color)
        }
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
