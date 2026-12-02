package com.airwave.wifianalyzer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.PlainLanguageAdvisor
import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.ChannelScore
import com.airwave.wifianalyzer.domain.model.ConfigWarning
import com.airwave.wifianalyzer.domain.model.PlainExplanation
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.WifiBand
import com.airwave.wifianalyzer.ui.AirWaveUiState
import com.airwave.wifianalyzer.ui.components.AirWaveIcons
import com.airwave.wifianalyzer.ui.components.ChannelChartCanvas
import com.airwave.wifianalyzer.ui.components.LocationPermissionCard
import com.airwave.wifianalyzer.ui.components.LocationServiceOffBanner
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors
import com.airwave.wifianalyzer.ui.theme.tabular

@Composable
fun ChannelScreen(
    state: AirWaveUiState,
    onSelectBand: (WifiBand) -> Unit,
    onRefreshScan: () -> Unit,
    onExplain: (PlainExplanation) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val analysis = state.selectedBandAnalysis

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!state.hasLocationPermission) {
            item {
                LocationPermissionCard(
                    onRequestPermission = onRequestPermission,
                    onOpenAppSettings = onOpenAppSettings
                )
            }
            return@LazyColumn
        }

        if (!state.isLocationEnabled) {
            item {
                LocationServiceOffBanner(onOpenLocationSettings = onOpenLocationSettings)
            }
        }

        // Top scan status + manual refresh
        item {
            ScanStatusStrip(
                lastUpdatedText = state.lastUpdatedLabel,
                isThrottled = state.isThrottled,
                throttleNotice = state.throttleMessage,
                onRefresh = onRefreshScan
            )
        }

        // Band toggle: 2.4 GHz | 5 GHz
        item {
            val count24 = state.scanResults.count { it.band == WifiBand.BAND_24_GHZ }
            val count5 = state.scanResults.count { it.band == WifiBand.BAND_5_GHZ }
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = state.selectedBand == WifiBand.BAND_24_GHZ,
                    onClick = { onSelectBand(WifiBand.BAND_24_GHZ) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2)
                ) {
                    Text("2.4 GHz ($count24)", style = MaterialTheme.typography.labelMedium.tabular())
                }
                SegmentedButton(
                    selected = state.selectedBand == WifiBand.BAND_5_GHZ,
                    onClick = { onSelectBand(WifiBand.BAND_5_GHZ) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2)
                ) {
                    Text("5 GHz ($count5)", style = MaterialTheme.typography.labelMedium.tabular())
                }
            }
        }

        // Recommendation Banner
        item {
            RecommendationBanner(
                analysis = analysis,
                onExplain = {
                    onExplain(PlainLanguageAdvisor.explainChannelRecommendation(analysis))
                }
            )
        }

        // Configuration Warnings (e.g. 40 MHz on 2.4 GHz)
        items(analysis.warnings) { warning ->
            WarningCard(warning = warning)
        }

        // Channel Chart Canvas
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (state.selectedBand == WifiBand.BAND_24_GHZ) {
                            "Peta Overlap Channel 2.4 GHz"
                        } else {
                            "Tingkat Kepadatan Channel 5 GHz"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ChannelChartCanvas(
                        band = state.selectedBand,
                        networks = analysis.networksInBand,
                        scores = analysis.scores,
                        connected = state.connected,
                        recommendedChannel = analysis.recommendedChannel
                    )
                }
            }
        }

        // Key channel score summary
        item {
            KeyScoresRow(
                band = state.selectedBand,
                scores = analysis.scores,
                connectedChannel = state.connected?.takeIf { it.band == state.selectedBand }?.channel
            )
        }

        // Nearby AP List Header
        item {
            Text(
                text = "Wi-Fi Sekitar di ${state.selectedBand.label} (${analysis.networksInBand.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (analysis.networksInBand.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Text(
                        text = "Belum ada jaringan ${state.selectedBand.label} terdeteksi. Pastikan Wi-Fi & Lokasi aktif lalu tekan Pindai Ulang.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        } else {
            items(
                items = analysis.networksInBand,
                key = { "${it.bssid}_${it.frequencyMhz}" }
            ) { ap ->
                NearbyApRow(ap = ap)
            }
        }
    }
}

@Composable
private fun ScanStatusStrip(
    lastUpdatedText: String,
    isThrottled: Boolean,
    throttleNotice: String?,
    onRefresh: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = lastUpdatedText,
                    style = MaterialTheme.typography.bodySmall.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onRefresh,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = AirWaveIcons.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pindai Ulang")
                }
            }
            if (isThrottled || throttleNotice != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = throttleNotice ?: "Android membatasi pemindaian Wi-Fi otomatis (maks. 4 kali per 2 menit) untuk menghemat baterai.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalSemanticColors.current.moderate
                )
            }
        }
    }
}

@Composable
private fun RecommendationBanner(
    analysis: ChannelAnalysisResult,
    onExplain: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { onExplain() },
        shape = RoundedCornerShape(12.dp),
        color = semantic.goodContainer.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, semantic.good.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = analysis.recommendationTitle,
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = semantic.good
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = analysis.recommendationReason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = AirWaveIcons.HelpCircle,
                contentDescription = "Penjelasan Rekomendasi Channel",
                tint = semantic.good,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun WarningCard(warning: ConfigWarning) {
    val semantic = LocalSemanticColors.current
    val tint = semantic.colorFor(warning.severity)
    val bg = semantic.containerFor(warning.severity)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = bg.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = AirWaveIcons.Warning,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = warning.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = tint
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = warning.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun KeyScoresRow(
    band: WifiBand,
    scores: List<ChannelScore>,
    connectedChannel: Int?
) {
    val keyScores = if (band == WifiBand.BAND_24_GHZ) {
        scores.filter { it.channel in listOf(1, 6, 11) }
    } else {
        scores.filter { !it.isDfs }.take(4)
    }
    if (keyScores.isEmpty()) return

    val semantic = LocalSemanticColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        keyScores.forEach { score ->
            val color = semantic.colorFor(score.level)
            val isActive = score.channel == connectedChannel
            val borderColor = when {
                score.isRecommended -> semantic.good
                isActive -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outlineVariant
            }
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = if (score.isRecommended || isActive) 1.5.dp else 1.dp,
                    color = borderColor
                )
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (score.isRecommended) "★ Ch ${score.channel}" else "Ch ${score.channel}",
                        style = MaterialTheme.typography.labelMedium.tabular().copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (score.isRecommended) semantic.good else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isActive) "Padat ${score.congestionScore}% · Aktif" else "Padat ${score.congestionScore}%",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = if (isActive && !score.isRecommended) MaterialTheme.colorScheme.primary else color
                    )
                }
            }
        }
    }
}

@Composable
private fun NearbyApRow(ap: ScannedWifiAp) {
    val semantic = LocalSemanticColors.current
    val quality = ChannelUtils.rssiToQuality(ap.rssiDbm)
    val accent = semantic.colorFor(quality)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (ap.isConnected) 1.5.dp else 1.dp,
            color = if (ap.isConnected) semantic.good else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = ap.ssid,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        if (ap.isConnected) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = semantic.goodContainer
                            ) {
                                Text(
                                    text = "Anda",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.good,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Ch ${ap.channel} · ${ap.channelWidthMhz} MHz · ${ap.securityType}",
                        style = MaterialTheme.typography.bodySmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "${ap.rssiDbm} dBm",
                    style = MaterialTheme.typography.titleSmall.tabular().copy(fontWeight = FontWeight.Bold),
                    color = accent
                )
            }
        }
    }
}
