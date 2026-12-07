package com.airwave.wifianalyzer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.model.ChannelScore
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.WifiBand
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors
import kotlin.math.abs
import kotlin.math.roundToInt

// Curated RF spectrum colors — muted, legible on both light stone & dark carbon
private val NeighborSpectrumPalette = listOf(
    Color(0xFF475569), // Steel Slate
    Color(0xFF6D28D9), // Deep Violet
    Color(0xFFD97706), // RF Amber
    Color(0xFF0F766E), // Teal
    Color(0xFFBE185D), // Rose
    Color(0xFF2563EB)  // Cobalt
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChannelChartCanvas(
    band: WifiBand,
    networks: List<ScannedWifiAp>,
    scores: List<ChannelScore>,
    connected: ConnectedWifiInfo?,
    recommendedChannel: Int?,
    modifier: Modifier = Modifier,
    selectedChannel: Int? = null,
    highlightedBssid: String? = null,
    onSelectChannel: ((Int?) -> Unit)? = null
) {
    val semantic = LocalSemanticColors.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val primaryColor = MaterialTheme.colorScheme.primary
    val goodColor = semantic.good
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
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
    val selectedAxisStyle = remember(onSurfaceColor) {
        TextStyle(
            color = onSurfaceColor,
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
            val max24Channel = remember(networks, connected, scores) {
                if (networks.any { it.channel == 14 } ||
                    (connected?.band == WifiBand.BAND_24_GHZ && connected.channel == 14) ||
                    scores.any { it.channel == 14 }
                ) 14 else 13
            }
            val axisBottomHeightPx = remember(axisStyle) {
                textMeasurer.measure("13", axisStyle).size.height
            }
            val bottomPadDp = with(density) { (axisBottomHeightPx.toDp() + 10.dp).coerceAtLeast(24.dp) }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .pointerInput(onSelectChannel, selectedChannel, max24Channel) {
                        if (onSelectChannel == null) return@pointerInput
                        detectTapGestures { offset ->
                            val leftPad = 30.dp.toPx()
                            val rightPad = 10.dp.toPx()
                            val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                            val minCh = -1f
                            val maxCh = (max24Channel + 2).toFloat()
                            val rawCh = (minCh + ((offset.x - leftPad) / plotW) * (maxCh - minCh)).roundToInt()
                            if (rawCh in 1..max24Channel) {
                                onSelectChannel(if (rawCh == selectedChannel) null else rawCh)
                            }
                        }
                    }
                    .semantics { contentDescription = chartDescription }
            ) {
                val leftPad = 30.dp.toPx()
                val rightPad = 10.dp.toPx()
                val topPad = 20.dp.toPx()
                val bottomPad = bottomPadDp.toPx()
                val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                val minCh = -1f
                val maxCh = (max24Channel + 2).toFloat()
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

                // Selected channel lane highlight
                if (selectedChannel != null && selectedChannel in 1..max24Channel) {
                    val selLeft = chToX(selectedChannel - 0.55f)
                    val selRight = chToX(selectedChannel + 0.55f)
                    drawRect(
                        color = primaryColor.copy(alpha = 0.08f),
                        topLeft = Offset(selLeft, topPad),
                        size = Size((selRight - selLeft).coerceAtLeast(1f), plotH)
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

                // Always keep own connected AP + highlighted AP even in dense areas
                val ownAp = networks.firstOrNull {
                    it.isConnected || (connected?.bssid != null && it.bssid.equals(connected.bssid, ignoreCase = true))
                }
                val highlightedAp = highlightedBssid?.let { bssid ->
                    networks.firstOrNull { it.bssid.equals(bssid, ignoreCase = true) }
                }
                val pinnedAps = listOfNotNull(ownAp, highlightedAp).distinctBy { it.bssid.lowercase() }
                val remainingSlots = (10 - pinnedAps.size).coerceAtLeast(0)
                val otherNeighbors = networks
                    .filter { ap -> pinnedAps.none { it.bssid.equals(ap.bssid, ignoreCase = true) } }
                    .take(remainingSlots)
                val displayedAps = (otherNeighbors + pinnedAps).sortedWith(
                    compareBy<ScannedWifiAp> {
                        it.isConnected || (connected?.bssid != null && it.bssid.equals(connected.bssid, ignoreCase = true))
                    }.thenBy {
                        highlightedBssid != null && it.bssid.equals(highlightedBssid, ignoreCase = true)
                    }
                )

                val labeledPositions = mutableListOf<Pair<Float, Float>>()

                displayedAps.forEachIndexed { index, ap ->
                    val centerChannel = if (ap.channelWidthMhz >= 40) {
                        ChannelUtils.centerChannelFromFreq(ap.centerFreq0Mhz, ap.channel, WifiBand.BAND_24_GHZ)
                    } else {
                        ap.channel.toFloat()
                    }
                    val halfSpan = if (ap.channelWidthMhz >= 40) 4f else 2f
                    val centerX = chToX(centerChannel)
                    val leftX = chToX(centerChannel - halfSpan)
                    val rightX = chToX(centerChannel + halfSpan)
                    val peakY = dbmToY(ap.rssiDbm)

                    val isOwn = ap.isConnected || (connected?.bssid != null && ap.bssid.equals(connected.bssid, ignoreCase = true))
                    val isHighlighted = highlightedBssid != null && ap.bssid.equals(highlightedBssid, ignoreCase = true)
                    val dimFactor = if (highlightedBssid != null && !isHighlighted && !isOwn) 0.30f else 1f
                    val baseStrokeColor = if (isOwn) {
                        goodColor
                    } else {
                        NeighborSpectrumPalette[index % NeighborSpectrumPalette.size]
                    }
                    val strokeColor = baseStrokeColor.copy(alpha = baseStrokeColor.alpha * dimFactor)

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
                                baseStrokeColor.copy(
                                    alpha = when {
                                        isOwn -> 0.28f
                                        isHighlighted -> 0.24f
                                        else -> 0.14f * dimFactor
                                    }
                                ),
                                Color.Transparent
                            ),
                            startY = peakY,
                            endY = baseY
                        )
                    )
                    drawPath(
                        path = curve,
                        color = strokeColor,
                        style = Stroke(
                            width = when {
                                isOwn || isHighlighted -> 2.4.dp.toPx()
                                else -> 1.3.dp.toPx()
                            }
                        )
                    )

                    val shouldLabel = isOwn || isHighlighted || labeledPositions.size < 3
                    if (shouldLabel && !ap.ssid.startsWith("(SSID")) {
                        val shortName = if (ap.ssid.length > 10) ap.ssid.take(9) + "…" else ap.ssid
                        val tagStyle = TextStyle(
                            color = when {
                                isOwn -> goodColor
                                isHighlighted -> onSurfaceColor
                                else -> onSurfaceColor.copy(alpha = 0.78f * dimFactor)
                            },
                            fontSize = 9.5.sp,
                            fontWeight = if (isOwn || isHighlighted) FontWeight.Bold else FontWeight.Medium
                        )
                        val measured = textMeasurer.measure(shortName, tagStyle)
                        val labelX = (centerX - measured.size.width / 2f)
                            .coerceIn(leftPad, size.width - rightPad - measured.size.width)
                        val labelY = (peakY - measured.size.height - 3.dp.toPx()).coerceAtLeast(2.dp.toPx())

                        val collides = labeledPositions.any { (lx, ly) ->
                            abs(lx - labelX) < 56.dp.toPx() && abs(ly - labelY) < 14.dp.toPx()
                        }
                        if (!collides || isOwn || isHighlighted) {
                            labeledPositions += labelX to labelY
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(labelX, labelY)
                            )
                        }
                    }
                }

                // Channel X-axis numbers 1..13 (or 14)
                for (ch in 1..max24Channel) {
                    val x = chToX(ch.toFloat())
                    val isRec = ch == recommendedChannel
                    val isSel = ch == selectedChannel
                    val label = "$ch"
                    val style = when {
                        isRec -> highlightAxisStyle
                        isSel -> selectedAxisStyle
                        else -> axisStyle
                    }
                    val measured = textMeasurer.measure(label, style)
                    val labelTop = baseY + 5.dp.toPx()

                    if (isRec || isSel) {
                        val pillW = (measured.size.width + 8.dp.toPx()).coerceAtLeast(16.dp.toPx())
                        val pillH = measured.size.height + 3.dp.toPx()
                        drawRoundRect(
                            color = if (isRec) goodColor.copy(alpha = 0.14f) else primaryColor.copy(alpha = 0.12f),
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
            // 5 GHz / 6 GHz Spectrum Congestion Bars
            val axisHeightPx = remember(axisStyle) { textMeasurer.measure("165", axisStyle).size.height }
            val dfsHeightPx = remember(dfsMicroStyle) { textMeasurer.measure("DFS", dfsMicroStyle).size.height }
            val dynamicBottomPadDp = with(density) {
                (axisHeightPx + dfsHeightPx).toDp() + 10.dp
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(198.dp)
                    .pointerInput(onSelectChannel, selectedChannel, scores) {
                        if (onSelectChannel == null || scores.isEmpty()) return@pointerInput
                        detectTapGestures { offset ->
                            val leftPad = 30.dp.toPx()
                            val rightPad = 8.dp.toPx()
                            val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                            if (offset.x in leftPad..(size.width - rightPad)) {
                                val slotW = plotW / scores.size.coerceAtLeast(1)
                                val idx = ((offset.x - leftPad) / slotW).toInt().coerceIn(0, scores.lastIndex)
                                val tappedCh = scores[idx].channel
                                onSelectChannel(if (tappedCh == selectedChannel) null else tappedCh)
                            }
                        }
                    }
                    .semantics { contentDescription = chartDescription }
            ) {
                val leftPad = 30.dp.toPx()
                val rightPad = 8.dp.toPx()
                val topPad = 14.dp.toPx()
                val bottomPad = dynamicBottomPadDp.toPx()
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
                val minGapPx = 4.dp.toPx()

                // Precompute priority labels (recommended, connected, selected) so non-priority
                // labels never collide with them or with previously drawn labels.
                val priorityRanges = mutableListOf<Pair<Float, Float>>()
                scores.forEachIndexed { idx, score ->
                    val isCurrent = score.channel == connected?.channel && connected?.band == band
                    val isSelected = score.channel == selectedChannel
                    if (score.isRecommended || isCurrent || isSelected) {
                        val cx = leftPad + slotW * idx + slotW / 2f
                        val style = if (score.isRecommended) highlightAxisStyle else selectedAxisStyle
                        val w = textMeasurer.measure("${score.channel}", style).size.width
                        priorityRanges += (cx - w / 2f - minGapPx) to (cx + w / 2f + minGapPx)
                    }
                }

                var lastLabelRightPx = Float.NEGATIVE_INFINITY

                scores.forEachIndexed { idx, score ->
                    val cx = leftPad + slotW * idx + slotW / 2f
                    val barH = ((score.congestionScore.coerceAtLeast(5)) / 100f) * plotH
                    val isCurrent = score.channel == connected?.channel && connected?.band == band
                    val isSelected = score.channel == selectedChannel
                    val barColor = when {
                        score.isRecommended -> goodColor
                        isCurrent -> primaryColor
                        else -> semantic.colorFor(score.level).copy(alpha = 0.75f)
                    }

                    if (isSelected) {
                        drawRoundRect(
                            color = primaryColor.copy(alpha = 0.12f),
                            topLeft = Offset(cx - slotW / 2f, topPad),
                            size = Size(slotW, plotH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }

                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(cx - barW / 2f, baseY - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )

                    if (isSelected) {
                        drawRoundRect(
                            color = primaryColor,
                            topLeft = Offset(cx - barW / 2f, baseY - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }

                    val isPriority = score.isRecommended || isCurrent || isSelected
                    val label = "${score.channel}"
                    val style = when {
                        score.isRecommended -> highlightAxisStyle
                        isSelected || isCurrent -> selectedAxisStyle
                        else -> axisStyle
                    }
                    val measured = textMeasurer.measure(label, style)
                    val labelLeft = cx - measured.size.width / 2f
                    val labelRight = cx + measured.size.width / 2f
                    val collidesWithPriority = !isPriority && priorityRanges.any { (pStart, pEnd) ->
                        labelRight > pStart && labelLeft < pEnd
                    }
                    val fitsAfterPrevious = isPriority || (labelLeft >= lastLabelRightPx + minGapPx)

                    if (fitsAfterPrevious && !collidesWithPriority) {
                        lastLabelRightPx = labelRight
                        val labelTop = baseY + 4.dp.toPx()

                        if (score.isRecommended || isSelected) {
                            val pillW = (measured.size.width + 6.dp.toPx()).coerceAtLeast(18.dp.toPx())
                            val pillH = measured.size.height + 2.dp.toPx()
                            drawRoundRect(
                                color = if (score.isRecommended) {
                                    goodColor.copy(alpha = 0.14f)
                                } else {
                                    primaryColor.copy(alpha = 0.12f)
                                },
                                topLeft = Offset(cx - pillW / 2f, labelTop - 1.dp.toPx()),
                                size = Size(pillW, pillH),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }

                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(labelLeft, labelTop)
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
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (band == WifiBand.BAND_24_GHZ) {
                LegendDot(color = goodColor, label = "Wi-Fi Anda")
                LegendDot(color = Color.Transparent, ringColor = goodColor, label = "Rekomendasi")
                LegendDot(color = NeighborSpectrumPalette[0], label = "Tetangga")
            } else {
                LegendDot(color = goodColor, label = "Rekomendasi")
                LegendDot(color = primaryColor, label = "Channel Aktif")
                LegendDot(color = semantic.weak.copy(alpha = 0.75f), label = "Padat")
            }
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
