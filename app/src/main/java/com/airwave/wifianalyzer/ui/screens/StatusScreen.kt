package com.airwave.wifianalyzer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airwave.wifianalyzer.data.LatencyTestProgress
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.PlainLanguageAdvisor
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.PlainExplanation
import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.ui.AirWaveUiState
import com.airwave.wifianalyzer.ui.components.LocationPermissionCard
import com.airwave.wifianalyzer.ui.components.LocationServiceOffBanner
import com.airwave.wifianalyzer.ui.components.MetricWithPlainInfo
import com.airwave.wifianalyzer.ui.components.WifiDisabledCard
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors
import com.airwave.wifianalyzer.ui.theme.tabular

@Composable
fun StatusScreen(
    state: AirWaveUiState,
    onRunLatencyTest: () -> Unit,
    onCancelLatencyTest: () -> Unit,
    onExplain: (PlainExplanation) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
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
        } else if (!state.isLocationEnabled) {
            item {
                LocationServiceOffBanner(onOpenLocationSettings = onOpenLocationSettings)
            }
        }

        val connected = state.connected
        if (!state.isWifiEnabled || connected == null) {
            item {
                WifiDisabledCard(onOpenWifiSettings = onOpenWifiSettings)
            }
        } else {
            item {
                ConnectionHeaderCard(connected = connected)
            }
            item {
                SignalHeroCard(
                    connected = connected,
                    onExplain = onExplain
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricWithPlainInfo(
                        label = "Link Speed & Frekuensi",
                        technicalValue = "${connected.linkSpeedMbps} Mbps · ${connected.frequencyMhz} MHz",
                        plainSummary = if (connected.linkSpeedMbps >= 100) {
                            "Jalur udara ke router lega."
                        } else {
                            "Jalur udara agak terbatas."
                        },
                        explanation = PlainLanguageAdvisor.explainLinkSpeed(connected),
                        onExplain = onExplain,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (connected.channelWidthMhz != null) {
                item {
                    val isWide24 = connected.band.label == "2.4 GHz" && connected.channelWidthMhz >= 40
                    MetricWithPlainInfo(
                        label = "Lebar Jalur (Channel Width)",
                        technicalValue = "${connected.channelWidthMhz} MHz (${connected.band.label})",
                        plainSummary = if (isWide24) {
                            "Terlalu lebar untuk 2.4 GHz—rawan tabrakan dengan Wi-Fi tetangga."
                        } else {
                            "Ukuran jalur data aktif di router Anda."
                        },
                        quality = if (isWide24) SignalQuality.MODERATE else SignalQuality.GOOD,
                        explanation = PlainLanguageAdvisor.explainChannelWidth(
                            widthMhz = connected.channelWidthMhz,
                            band = connected.band
                        ),
                        onExplain = onExplain
                    )
                }
            }
            item {
                HealthTestPanel(
                    isRunning = state.isTestingLatency,
                    progress = state.latencyProgress,
                    result = state.latencyResult,
                    gatewayIp = connected.gatewayIp,
                    onRunTest = onRunLatencyTest,
                    onCancelTest = onCancelLatencyTest,
                    onExplain = onExplain
                )
            }
        }
    }
}

@Composable
private fun ConnectionHeaderCard(connected: ConnectedWifiInfo) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TERHUBUNG KE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = connected.ssid,
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = connected.band.label,
                        style = MaterialTheme.typography.labelMedium.tabular().copy(
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HeaderChip(label = "Channel", value = if (connected.channel > 0) "Ch ${connected.channel}" else "—")
                HeaderChip(label = "Keamanan", value = connected.securityType)
                HeaderChip(label = "Router IP", value = connected.gatewayIp ?: "—")
            }
        }
    }
}

@Composable
private fun HeaderChip(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.tabular().copy(fontWeight = FontWeight.Medium)
        )
    }
}

@Composable
private fun SignalHeroCard(
    connected: ConnectedWifiInfo,
    onExplain: (PlainExplanation) -> Unit
) {
    val semantic = LocalSemanticColors.current
    val quality = ChannelUtils.rssiToQuality(connected.rssiDbm)
    val percent = ChannelUtils.rssiToPercent(connected.rssiDbm)
    val accent = semantic.colorFor(quality)
    val badgeBg = semantic.containerFor(quality)
    val qualityText = PlainLanguageAdvisor.signalQualityLabel(quality)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column {
                    Text(
                        text = "Kekuatan Sinyal",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${connected.rssiDbm} dBm",
                            style = MaterialTheme.typography.displaySmall.tabular(),
                            color = accent
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "($percent%)",
                            style = MaterialTheme.typography.titleMedium.tabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = qualityText,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Clean segmented bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val activeSegments = ((percent + 19) / 20).coerceIn(1, 5)
                for (i in 1..5) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(7.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (i <= activeSegments) accent
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            MetricWithPlainInfo(
                label = "Arti Kondisi Sinyal Ini",
                technicalValue = "${connected.rssiDbm} dBm · ${connected.linkSpeedMbps} Mbps",
                plainSummary = PlainLanguageAdvisor.signalPlainSummary(connected.rssiDbm),
                quality = quality,
                explanation = PlainLanguageAdvisor.explainSignal(connected.rssiDbm),
                onExplain = onExplain
            )
        }
    }
}

@Composable
private fun HealthTestPanel(
    isRunning: Boolean,
    progress: LatencyTestProgress?,
    result: LatencyProbeResult?,
    gatewayIp: String?,
    onRunTest: () -> Unit,
    onCancelTest: () -> Unit,
    onExplain: (PlainExplanation) -> Unit
) {
    val semantic = LocalSemanticColors.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cek Kesehatan Koneksi",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Uji ping ke router (${gatewayIp ?: "otomatis"}) & DNS publik",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (isRunning) {
                    OutlinedButton(onClick = onCancelTest) {
                        Text("Batalkan")
                    }
                } else {
                    Button(onClick = onRunTest) {
                        Text(if (result == null) "Tes Koneksi" else "Tes Ulang")
                    }
                }
            }

            if (isRunning && progress != null) {
                Spacer(modifier = Modifier.height(12.dp))
                val fraction = (progress.completedSteps.toFloat() / progress.totalSteps.coerceAtLeast(1).toFloat())
                    .coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = progress.stepLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (result != null) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(12.dp))

                // Conclusion banner
                val statusColor = semantic.colorFor(result.status)
                val statusBg = semantic.containerFor(result.status)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(statusBg.copy(alpha = 0.55f))
                        .padding(12.dp)
                ) {
                    Column {
                        Text(
                            text = result.summary,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = statusColor
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = result.detailAdvice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricWithPlainInfo(
                            label = "Ping Router",
                            technicalValue = result.gatewayPingMs?.let { "${"%.1f".format(it)} ms" } ?: "Gagal",
                            plainSummary = if (result.gatewayPingMs != null && result.gatewayPingMs <= 20.0) {
                                "Jalur lokal lancar."
                            } else {
                                "Lokal agak terhambat."
                            },
                            quality = when {
                                result.gatewayPingMs == null -> SignalQuality.WEAK
                                result.gatewayPingMs <= 15.0 -> SignalQuality.GOOD
                                result.gatewayPingMs <= 30.0 -> SignalQuality.MODERATE
                                else -> SignalQuality.WEAK
                            },
                            explanation = PlainLanguageAdvisor.explainGatewayPing(result),
                            onExplain = onExplain,
                            modifier = Modifier.weight(1f)
                        )
                        MetricWithPlainInfo(
                            label = "Ping Internet",
                            technicalValue = result.internetPingMs?.let { "${"%.0f".format(it)} ms" } ?: "Gagal",
                            plainSummary = "Target DNS ${result.dnsTarget}.",
                            quality = when {
                                result.internetPingMs == null -> SignalQuality.WEAK
                                result.internetPingMs <= 50.0 -> SignalQuality.GOOD
                                result.internetPingMs <= 90.0 -> SignalQuality.MODERATE
                                else -> SignalQuality.WEAK
                            },
                            explanation = PlainLanguageAdvisor.explainInternetPing(result),
                            onExplain = onExplain,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricWithPlainInfo(
                            label = "Jitter",
                            technicalValue = result.internetJitterMs?.let { "${"%.1f".format(it)} ms" } ?: "—",
                            plainSummary = if ((result.internetJitterMs ?: 99.0) <= 12.0) {
                                "Jeda paket rata."
                            } else {
                                "Jeda naik-turun."
                            },
                            quality = when {
                                result.internetJitterMs == null -> SignalQuality.WEAK
                                result.internetJitterMs <= 10.0 -> SignalQuality.GOOD
                                result.internetJitterMs <= 22.0 -> SignalQuality.MODERATE
                                else -> SignalQuality.WEAK
                            },
                            explanation = PlainLanguageAdvisor.explainJitter(result),
                            onExplain = onExplain,
                            modifier = Modifier.weight(1f)
                        )
                        val maxLoss = maxOf(result.gatewayLossPercent, result.internetLossPercent)
                        MetricWithPlainInfo(
                            label = "Packet Loss",
                            technicalValue = "$maxLoss%",
                            plainSummary = if (maxLoss == 0) "Tidak ada data hilang." else "Ada paket gagal sampai.",
                            quality = when {
                                maxLoss == 0 -> SignalQuality.GOOD
                                maxLoss < 15 -> SignalQuality.MODERATE
                                else -> SignalQuality.WEAK
                            },
                            explanation = PlainLanguageAdvisor.explainPacketLoss(result),
                            onExplain = onExplain,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
