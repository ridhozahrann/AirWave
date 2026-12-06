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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airwave.wifianalyzer.domain.model.ChannelScore
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.WifiBand
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors
import kotlin.math.abs

// Curated RF spectrum colors — muted, legible on both light stone & dark carbon
private val NeighborSpectrumPalette = listOf(
    Color(0xFF475569), // Steel Slate
    Color(0xFF6D28D9), // Deep Violet
    Color(0xFFD97706), // RF Amber
    Color(0xFF0F766E), // Teal
    Color(0xFFBE185D), // Rose
    Color(0xFF2563EB)  // Cobalt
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
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val surfaceColor = MaterialTheme.colorScheme.surface
    val primaryColor = MaterialTheme.colorScheme.primary
    val goodColor = semantic.good
    val textMeasurer = rememberTextMeasurer()
    val chartDescription = remember(band, networks, scores, connected, recommendedChannel) {
        buildChartDescription(band, networks, scores, connected, recommendedChannel)
    }

    val axisStyle = remember(labelColor) {
        TextStyle(
            color = labelColor,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontFeatureSettings = "tnum"
        )
    }
    val highlightAxisStyle = remember(goodColor) {
        TextStyle(
            color = goodColor,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontFeatureSettings = "tnum"
        )
    }
    val dfsMicroStyle = remember(labelColor) {
        TextStyle(
            color = labelColor.copy(alpha = 0.7f),
            fontSize = 8.sp,
            fontFamily = FontFamily.Monospace
        )
    }

    Column(modifier = modifier.fillMaxWidth()) {
        if (band == WifiBand.BAND_24_GHZ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(205.dp)
                    .semantics { contentDescription = chartDescription }
            ) {
                val leftPad = 30.dp.toPx()
                val rightPad = 10.dp.toPx()
                val topPad = 20.dp.toPx()
                val bottomPad = 24.dp.toPx()
                val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                val minCh = -1f
                val maxCh = 15f
                fun chToX(ch: Float): Float = leftPad + ((ch - minCh) / (maxCh - minCh)) * plotW
                fun dbmToY(dbm: Int): Float {
                    val norm = ((dbm.coerceIn(-100, -28) + 100) / 72f)
                    return topPad + plotH * (1f - norm)
                }

                val baseY = topPad + plotH
                val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)

                // Horizontal dBm gridlines
                listOf(-30, -50, -70, -90).forEach { dbm ->
                    val y = dbmToY(dbm)
                    drawLine(
                        color = gridColor.copy(alpha = 0.75f),
                        start = Offset(leftPad, y),
                        end = Offset(size.width - rightPad, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dash
                    )
                    val measured = textMeasurer.measure("$dbm", axisStyle)
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(leftPad - measured.size.width - 5.dp.toPx(), y - measured.size.height / 2f)
                    )
                }

                // Recommended channel vertical lane highlight
                if (recommendedChannel != null) {
                    val rxLeft = chToX(recommendedChannel - 0.65f)
                    val rxRight = chToX(recommendedChannel + 0.65f)
                    val rxCenter = chToX(recommendedChannel.toFloat())
                    drawRect(
                        color = goodColor.copy(alpha = 0.08f),
                        topLeft = Offset(rxLeft, topPad),
                        size = Size((rxRight - rxLeft).coerceAtLeast(1f), plotH)
                    )
                    drawLine(
                        color = goodColor.copy(alpha = 0.45f),
                        start = Offset(rxCenter, topPad),
                        end = Offset(rxCenter, baseY),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = dash
                    )
                }

                // Baseline
                drawLine(
                    color = gridColor,
                    start = Offset(leftPad, baseY),
                    end = Offset(size.width - rightPad, baseY),
                    strokeWidth = 1.dp.toPx()
                )

                // Draw up to top 10 strongest APs; draw neighbors first, connected AP last on top
                val displayedAps = networks.take(10).sortedBy {
                    it.isConnected || (connected?.bssid != null && it.bssid.equals(connected.bssid, ignoreCase = true))
                }

                val labeledPositions = mutableListOf<Pair<Float, Float>>()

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
                        NeighborSpectrumPalette[index % NeighborSpectrumPalette.size]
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
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                strokeColor.copy(alpha = if (isOwn) 0.28f else 0.14f),
                                Color.Transparent
                            ),
                            startY = peakY,
                            endY = baseY
                        )
                    )
                    drawPath(
                        path = curve,
                        color = strokeColor,
                        style = Stroke(width = if (isOwn) 2.2.dp.toPx() else 1.3.dp.toPx())
                    )

                    // Inline peak SSID labels for own AP + up to 2 strongest non-overlapping neighbors
                    val shouldLabel = isOwn || labeledPositions.size < 3
                    if (shouldLabel && !ap.ssid.startsWith("(SSID")) {
                        val shortName = if (ap.ssid.length > 10) ap.ssid.take(9) + "…" else ap.ssid
                        val tagStyle = TextStyle(
                            color = if (isOwn) goodColor else onSurfaceColor.copy(alpha = 0.78f),
                            fontSize = 9.5.sp,
                            fontWeight = if (isOwn) FontWeight.Bold else FontWeight.Medium
                        )
                        val measured = textMeasurer.measure(shortName, tagStyle)
                        val labelX = (centerX - measured.size.width / 2f)
                            .coerceIn(leftPad, size.width - rightPad - measured.size.width)
                        val labelY = (peakY - measured.size.height - 3.dp.toPx()).coerceAtLeast(2.dp.toPx())

                        val collides = labeledPositions.any { (lx, ly) ->
                            abs(lx - labelX) < 56.dp.toPx() && abs(ly - labelY) < 14.dp.toPx()
                        }
                        if (!collides || isOwn) {
                            labeledPositions += labelX to labelY
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(labelX, labelY)
                            )
                        }
                    }
                }

                // Channel X-axis numbers 1..13
                for (ch in 1..13) {
                    val x = chToX(ch.toFloat())
                    val isRec = ch == recommendedChannel
                    val label = "$ch"
                    val style = if (isRec) highlightAxisStyle else axisStyle
                    val measured = textMeasurer.measure(label, style)
                    val labelTop = baseY + 5.dp.toPx()

                    if (isRec) {
                        val pillW = (measured.size.width + 8.dp.toPx()).coerceAtLeast(16.dp.toPx())
                        val pillH = measured.size.height + 3.dp.toPx()
                        drawRoundRect(
                            color = goodColor.copy(alpha = 0.14f),
                            topLeft = Offset(x - pillW / 2f, labelTop - 1.5.dp.toPx()),
                            size = Size(pillW, pillH),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                    }
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(x - measured.size.width / 2f, labelTop)
                    )
                }
            }
        } else {
            // 5 GHz Spectrum Congestion Bars
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp)
                    .semantics { contentDescription = chartDescription }
            ) {
                val leftPad = 30.dp.toPx()
                val rightPad = 8.dp.toPx()
                val topPad = 14.dp.toPx()
                val bottomPad = 28.dp.toPx()
                val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val baseY = topPad + plotH
                val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 5f), 0f)

                // Horizontal congestion gridlines (0%, 50%, 100%)
                listOf(100, 50, 0).forEach { pct ->
                    val y = topPad + plotH * (1f - pct / 100f)
                    drawLine(
                        color = gridColor.copy(alpha = 0.75f),
                        start = Offset(leftPad, y),
                        end = Offset(size.width - rightPad, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (pct == 0) null else dash
                    )
                    val measured = textMeasurer.measure("$pct%", axisStyle)
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(leftPad - measured.size.width - 4.dp.toPx(), y - measured.size.height / 2f)
                    )
                }

                val itemCount = scores.size.coerceAtLeast(1)
                val slotW = plotW / itemCount
                val barW = (slotW * 0.52f).coerceIn(8.dp.toPx(), 24.dp.toPx())
                // 5 GHz has 25+ channels and 6 GHz even more. On a phone-width
                // canvas, labelling every bar makes the numbers unreadable, so
                // thin them out while always keeping the recommended and
                // connected channels visible.
                val labelStep = if (scores.size > 12) {
                    kotlin.math.ceil(scores.size / 8f).toInt().coerceAtLeast(1)
                } else {
                    1
                }

                scores.forEachIndexed { idx, score ->
                    val cx = leftPad + slotW * idx + slotW / 2f
                    val barH = ((score.congestionScore.coerceAtLeast(5)) / 100f) * plotH
                    val isCurrent = score.channel == connected?.channel && connected?.band == band
                    val barColor = when {
                        score.isRecommended -> goodColor
                        isCurrent -> primaryColor
                        else -> semantic.colorFor(score.level).copy(alpha = 0.75f)
                    }

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(cx - barW / 2f, baseY - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )

                    val showLabel = score.isRecommended || isCurrent ||
                        idx % labelStep == 0 || idx == scores.lastIndex
                    if (showLabel) {
                        val label = "${score.channel}"
                        val style = if (score.isRecommended) highlightAxisStyle else axisStyle
                        val measured = textMeasurer.measure(label, style)
                        val labelTop = baseY + 4.dp.toPx()

                        if (score.isRecommended) {
                            val pillW = (measured.size.width + 6.dp.toPx()).coerceAtLeast(18.dp.toPx())
                            val pillH = measured.size.height + 2.dp.toPx()
                            drawRoundRect(
                                color = goodColor.copy(alpha = 0.14f),
                                topLeft = Offset(cx - pillW / 2f, labelTop - 1.dp.toPx()),
                                size = Size(pillW, pillH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }

                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(cx - measured.size.width / 2f, labelTop)
                        )

                        if (score.isDfs && band == WifiBand.BAND_5_GHZ) {
                            val dfsMeasured = textMeasurer.measure("DFS", dfsMicroStyle)
                            drawText(
                                textLayoutResult = dfsMeasured,
                                topLeft = Offset(cx - dfsMeasured.size.width / 2f, labelTop + measured.size.height)
                            )
                        }
                    }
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
            LegendDot(
                color = goodColor,
                label = if (band == WifiBand.BAND_24_GHZ) "Wi-Fi Anda & Jalur Rekomendasi" else "Channel Rekomendasi"
            )
            Spacer(modifier = Modifier.width(14.dp))
            LegendDot(
                color = if (band == WifiBand.BAND_24_GHZ) NeighborSpectrumPalette[0] else surfaceColor.copy(alpha = 0f),
                ringColor = if (band == WifiBand.BAND_24_GHZ) null else labelColor,
                label = if (band == WifiBand.BAND_24_GHZ) {
                    "Wi-Fi Tetangga"
                } else {
                    "Kepadatan (%)"
                }
            )
        }
    }
}

@Composable
private fun LegendDot(
    color: Color,
    label: String,
    ringColor: Color? = null
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(modifier = Modifier.size(7.dp)) {
            if (ringColor != null) {
                drawCircle(color = ringColor, style = Stroke(width = 1.5.dp.toPx()))
            } else {
                drawCircle(color = color)
            }
        }
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun buildChartDescription(
    band: WifiBand,
    networks: List<ScannedWifiAp>,
    scores: List<ChannelScore>,
    connected: ConnectedWifiInfo?,
    recommendedChannel: Int?
): String {
    val own = connected?.let { info ->
        "Jaringan Anda di kanal ${info.channel} pada ${info.band.label} dengan ${info.rssiDbm} dBm."
    } ?: "Tidak ada jaringan yang terhubung."
    val recommendation = recommendedChannel?.let { channel ->
        "Kanal yang direkomendasikan adalah $channel."
    } ?: "Belum ada kanal rekomendasi."
    val busiest = scores.maxByOrNull { it.congestionScore }?.let { score ->
        "Kanal terpadat ${score.channel} dengan skor kepadatan ${score.congestionScore} persen."
    }.orEmpty()
    return "Grafik spektrum ${band.label}. $own $recommendation $busiest " +
        "Terlihat ${networks.size} access point."
}
