package com.airwave.wifianalyzer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airwave.wifianalyzer.BuildConfig
import com.airwave.wifianalyzer.data.LatencyTestProgress
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.PlainLanguageAdvisor
import com.airwave.wifianalyzer.domain.SecurityAnalyzer
import com.airwave.wifianalyzer.domain.model.ConfigWarning
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.LocationPermissionLevel
import com.airwave.wifianalyzer.domain.model.PlainExplanation
import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.domain.model.SpeedTestProgress
import com.airwave.wifianalyzer.domain.model.SpeedTestResult
import com.airwave.wifianalyzer.domain.model.WifiBand
import com.airwave.wifianalyzer.ui.AirWaveUiState
import com.airwave.wifianalyzer.ui.components.AirWaveIcons
import com.airwave.wifianalyzer.ui.components.LeftAccentStrip
import com.airwave.wifianalyzer.ui.components.LocationPermissionCard
import com.airwave.wifianalyzer.ui.components.LocationServiceOffBanner
import com.airwave.wifianalyzer.ui.components.MetricWithPlainInfo
import com.airwave.wifianalyzer.ui.components.PreciseLocationCard
import com.airwave.wifianalyzer.ui.components.SectionEyebrow
import com.airwave.wifianalyzer.ui.components.SignalHistoryChart
import com.airwave.wifianalyzer.ui.components.UpdateAvailableBanner
import com.airwave.wifianalyzer.ui.components.UpdateCheckCard
import com.airwave.wifianalyzer.ui.components.WifiDisabledCard
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors
import com.airwave.wifianalyzer.ui.theme.monoTabular
import com.airwave.wifianalyzer.ui.theme.tabular
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusScreen(
    state: AirWaveUiState,
    onRunLatencyTest: () -> Unit,
    onCancelLatencyTest: () -> Unit,
    onRunSpeedTest: () -> Unit,
    onCancelSpeedTest: () -> Unit,
    onExplain: (PlainExplanation) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenRouterAdmin: () -> Unit,
    onExportCsv: () -> Unit,
    onOpenWalkTest: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onOpenReleasePage: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current

    PullToRefreshBox(
        isRefreshing = state.isScanning,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
        when (state.locationPermissionLevel) {
            LocationPermissionLevel.NONE -> item {
                LocationPermissionCard(
                    onRequestPermission = onRequestPermission,
                    onOpenAppSettings = onOpenAppSettings
                )
            }
            LocationPermissionLevel.COARSE_ONLY -> item {
                PreciseLocationCard(
                    onRequestPermission = onRequestPermission,
                    onOpenAppSettings = onOpenAppSettings
                )
            }
            LocationPermissionLevel.FINE -> {
                if (!state.isLocationEnabled) {
                    item {
                        LocationServiceOffBanner(onOpenLocationSettings = onOpenLocationSettings)
                    }
                }
            }
        }

        state.updateInfo?.let { info ->
            item {
                UpdateAvailableBanner(
                    info = info,
                    isDownloading = state.isDownloadingUpdate,
                    message = state.updateMessage,
                    onDownload = onDownloadUpdate,
                    onOpenRelease = onOpenReleasePage
                )
            }
        }

        val connected = state.connected
        if (!state.isWifiEnabled) {
            item {
                WifiDisabledCard(onOpenWifiSettings = onOpenWifiSettings)
            }
        } else if (connected == null) {
            item {
                LeftAccentStrip(accentColor = semantic.moderate) {
                    Text(
                        text = "Wi-Fi aktif, detail jaringan belum terbaca",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (state.locationPermissionLevel != LocationPermissionLevel.FINE) {
                            "Android membutuhkan izin lokasi presisi untuk membaca SSID dan kekuatan sinyal. Aktifkan izin presisi lalu coba lagi."
                        } else {
                            "Pastikan HP sudah terhubung ke salah satu jaringan Wi-Fi, lalu tarik halaman ini ke bawah atau buka Pengaturan Wi-Fi."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = if (state.locationPermissionLevel != LocationPermissionLevel.FINE) {
                                onRequestPermission
                            } else {
                                onOpenWifiSettings
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                if (state.locationPermissionLevel != LocationPermissionLevel.FINE) {
                                    "Aktifkan Izin"
                                } else {
                                    "Buka Wi-Fi"
                                }
                            )
                        }
                    }
                }
            }
        } else {
            item {
                SignalHeroStage(
                    connected = connected,
                    onExplain = onExplain
                )
            }

            val securityWarnings = SecurityAnalyzer.connectedWarnings(connected)
            if (securityWarnings.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        securityWarnings.forEach { warning ->
                            ConnectedSecurityStrip(warning = warning)
                        }
                    }
                }
            }

            if (state.signalHistory.size >= 2) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionEyebrow(text = "Riwayat Sinyal · 3 Menit Terakhir")
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                SignalHistoryChart(samples = state.signalHistory)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Garis turun tajam berarti sinyal melemah saat Anda berpindah posisi.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionEyebrow(text = "Telemetri Jaringan")
                    NetworkTelemetryGrid(
                        connected = connected,
                        onExplain = onExplain
                    )
                }
            }

            item {
                QuickActionsRow(
                    walkTestCount = state.walkTestPoints.size,
                    onOpenRouterAdmin = onOpenRouterAdmin,
                    onExportCsv = onExportCsv,
                    onOpenWalkTest = onOpenWalkTest
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionEyebrow(text = "Kesehatan Koneksi")
                    HealthTestPanel(
                        isRunning = state.isTestingLatency,
                        progress = state.latencyProgress,
                        result = state.latencyResult,
                        resultAge = state.latencyResultAge,
                        gatewayIp = connected.gatewayIp,
                        onRunTest = onRunLatencyTest,
                        onCancelTest = onCancelLatencyTest,
                        onExplain = onExplain
                    )
                    SectionEyebrow(text = "Kecepatan Internet")
                    SpeedTestPanel(
                        isRunning = state.isTestingSpeed,
                        progress = state.speedProgress,
                        result = state.speedResult,
                        resultAge = state.speedResultAge,
                        onRunTest = onRunSpeedTest,
                        onCancelTest = onCancelSpeedTest,
                        onExplain = onExplain
                    )
                }
            }
        }

            item {
                UpdateCheckCard(
                    versionName = BuildConfig.VERSION_NAME,
                    message = if (state.updateInfo == null) state.updateMessage else null,
                    isChecking = state.isCheckingUpdate,
                    onCheck = onCheckForUpdates
                )
            }
        }
    }
}

@Composable
private fun SignalHeroStage(
    connected: ConnectedWifiInfo,
    onExplain: (PlainExplanation) -> Unit
) {
    val semantic = LocalSemanticColors.current
    val quality = ChannelUtils.rssiToQuality(connected.rssiDbm)
    val percent = ChannelUtils.rssiToPercent(connected.rssiDbm)
    val accent = semantic.colorFor(quality)
    val qualityText = PlainLanguageAdvisor.signalQualityLabel(quality)
    val channelTag = if (connected.channel > 0) "Ch ${connected.channel}" else "—"
    val speedText = if (connected.linkSpeedMbps > 0) "${connected.linkSpeedMbps} Mbps" else "—"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top identity strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Canvas(modifier = Modifier.size(8.dp)) {
                        drawCircle(color = accent)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = connected.ssid,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${connected.band.label} · $channelTag · ${connected.securityType}",
                    style = MaterialTheme.typography.bodySmall.monoTabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

            // Hero dBm readout + precision RF meter
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${connected.rssiDbm}",
                            style = MaterialTheme.typography.displayLarge.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "dBm",
                            style = MaterialTheme.typography.titleMedium.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Text(
                            text = "Sinyal $qualityText",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent
                        )
                        Text(
                            text = "$percent% · $speedText",
                            style = MaterialTheme.typography.bodySmall.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                SignalMeterCanvas(
                    percent = percent,
                    accentColor = accent
                )
            }

            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

            // Direct plain-language summary row (tappable for modal sheet)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onExplain(PlainLanguageAdvisor.explainSignal(connected.rssiDbm)) }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = PlainLanguageAdvisor.signalPlainSummary(connected.rssiDbm),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = AirWaveIcons.HelpCircle,
                    contentDescription = "Penjelasan Kekuatan Sinyal",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickActionsRow(
    walkTestCount: Int,
    onOpenRouterAdmin: () -> Unit,
    onExportCsv: () -> Unit,
    onOpenWalkTest: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionEyebrow(text = "Aksi Cepat")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenRouterAdmin,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = AirWaveIcons.Globe,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Admin Router", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onExportCsv,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = AirWaveIcons.Share,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Ekspor CSV", style = MaterialTheme.typography.labelMedium)
            }
        }
        OutlinedButton(
            onClick = onOpenWalkTest,
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = AirWaveIcons.Route,
                contentDescription = null,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = if (walkTestCount == 0) {
                    "Mulai Walk-Test Ruangan"
                } else {
                    "Walk-Test · $walkTestCount titik tercatat"
                },
                style = MaterialTheme.typography.labelMedium
            )
        }
    }
}

@Composable
private fun SignalMeterCanvas(
    percent: Int,
    accentColor: Color
) {
    val unlitColor = MaterialTheme.colorScheme.outlineVariant
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val scaleStyle = remember(labelColor) {
        TextStyle(
            color = labelColor,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontFeatureSettings = "tnum"
        )
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .semantics {
                contentDescription = "Meter kekuatan sinyal $percent persen"
            }
    ) {
        val tickCount = 28
        val tickAreaH = 20.dp.toPx()
        val gap = 3.dp.toPx()
        val tickW = ((size.width - gap * (tickCount - 1)) / tickCount).coerceAtLeast(2.dp.toPx())
        val activeTicks = if (percent <= 0) {
            0
        } else {
            ((percent / 100f) * tickCount).toInt().coerceIn(1, tickCount)
        }

        // Major ticks align roughly with -90, -75, -65, -50, -35 dBm
        val majorIndices = mapOf(
            3 to "-90",
            10 to "-75",
            15 to "-65",
            21 to "-50",
            27 to "-35"
        )

        for (i in 0 until tickCount) {
            val isMajor = i in majorIndices
            val barH = if (isMajor) tickAreaH else tickAreaH * 0.65f
            val x = i * (tickW + gap)
            val y = tickAreaH - barH
            val color = if (i < activeTicks) accentColor else unlitColor

            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(tickW, barH),
                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
            )

            majorIndices[i]?.let { label ->
                val measured = textMeasurer.measure(label, scaleStyle)
                val labelX = (x + tickW / 2f - measured.size.width / 2f)
                    .coerceIn(0f, size.width - measured.size.width)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(labelX, tickAreaH + 4.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun NetworkTelemetryGrid(
    connected: ConnectedWifiInfo,
    onExplain: (PlainExplanation) -> Unit
) {
    val isWide24 = connected.band == WifiBand.BAND_24_GHZ && (connected.channelWidthMhz ?: 20) >= 40
    val widthValue = connected.channelWidthMhz?.let { ChannelUtils.channelWidthLabel(it) } ?: "—"
    val widthQuality = when {
        connected.channelWidthMhz == null -> null
        isWide24 -> SignalQuality.MODERATE
        else -> SignalQuality.GOOD
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                MetricWithPlainInfo(
                    label = "Link Speed",
                    technicalValue = if (connected.linkSpeedMbps > 0) "${connected.linkSpeedMbps} Mbps" else "—",
                    plainSummary = if (connected.linkSpeedMbps >= 100) "Jalur udara ke router lega." else "Jalur udara terbatas.",
                    explanation = PlainLanguageAdvisor.explainLinkSpeed(connected),
                    onExplain = onExplain,
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                MetricWithPlainInfo(
                    label = "Frekuensi",
                    technicalValue = if (connected.frequencyMhz > 0) {
                        "${connected.frequencyMhz} MHz"
                    } else {
                        "—"
                    },
                    plainSummary = if (connected.frequencyMhz > 0) {
                        "Pita ${connected.band.label}, Ch ${connected.channel}."
                    } else {
                        "Belum terbaca dari sistem."
                    },
                    explanation = PlainLanguageAdvisor.explainFrequency(connected),
                    onExplain = onExplain,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                MetricWithPlainInfo(
                    label = "Lebar Jalur",
                    technicalValue = widthValue,
                    plainSummary = when {
                        connected.channelWidthMhz == null ->
                            "Belum terbaca; muncul setelah pindai berhasil."
                        isWide24 -> "Rawan tabrakan di 2.4 GHz."
                        else -> "Lebar spektrum aktif."
                    },
                    quality = widthQuality,
                    explanation = PlainLanguageAdvisor.explainChannelWidth(
                        widthMhz = connected.channelWidthMhz,
                        band = connected.band
                    ),
                    onExplain = onExplain,
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                MetricWithPlainInfo(
                    label = "Router IP",
                    technicalValue = connected.gatewayIp ?: "—",
                    plainSummary = "Alamat admin router lokal.",
                    explanation = PlainLanguageAdvisor.explainGatewayAddress(connected),
                    onExplain = onExplain,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                MetricWithPlainInfo(
                    label = "IP Lokal",
                    technicalValue = connected.ipAddress ?: "—",
                    plainSummary = if (connected.ipAddress != null) {
                        "Alamat HP di jaringan ini."
                    } else {
                        "Belum terbaca dari sistem."
                    },
                    explanation = PlainLanguageAdvisor.explainLocalAddress(connected),
                    onExplain = onExplain,
                    modifier = Modifier.weight(1f)
                )
                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                MetricWithPlainInfo(
                    label = "DNS",
                    technicalValue = connected.dnsServers.firstOrNull() ?: "—",
                    plainSummary = if (connected.dnsServers.isNotEmpty()) {
                        "Penerjemah nama situs."
                    } else {
                        "Belum terbaca dari router."
                    },
                    explanation = PlainLanguageAdvisor.explainDns(connected),
                    onExplain = onExplain,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HealthTestPanel(
    isRunning: Boolean,
    progress: LatencyTestProgress?,
    result: LatencyProbeResult?,
    resultAge: String?,
    gatewayIp: String?,
    onRunTest: () -> Unit,
    onCancelTest: () -> Unit,
    onExplain: (PlainExplanation) -> Unit
) {
    val semantic = LocalSemanticColors.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Control bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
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
                            text = "Uji Latensi Lokal & Internet",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Router ${gatewayIp ?: "otomatis"} vs DNS publik",
                            style = MaterialTheme.typography.bodySmall.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // Age of the last result so a stale reading is never
                        // mistaken for a fresh one.
                        if (result != null && resultAge != null) {
                            Text(
                                text = "Terakhir tes: $resultAge",
                                style = MaterialTheme.typography.bodySmall.monoTabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    if (isRunning) {
                        OutlinedButton(
                            onClick = onCancelTest,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Batalkan")
                        }
                    } else {
                        Button(
                            onClick = onRunTest,
                            shape = RoundedCornerShape(8.dp)
                        ) {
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = progress.stepLabel,
                        style = MaterialTheme.typography.bodySmall.monoTabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (result != null) {
            val statusColor = semantic.colorFor(result.status)
            LeftAccentStrip(accentColor = statusColor) {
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

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        MetricWithPlainInfo(
                            label = "Ping Router",
                            technicalValue = result.gatewayPingMs?.let {
                                "${"%.1f".format(Locale.ROOT, it)} ms"
                            } ?: "Tidak menjawab",
                            plainSummary = when {
                                result.gatewayPingMs != null && result.gatewayPingMs <= 20.0 ->
                                    "Jalur lokal lancar."
                                result.gatewayPingMs != null -> "Lokal agak terhambat."
                                result.internetPingMs != null -> "Router blokir ping (bisa normal)."
                                else -> "Tidak merespons."
                            },
                            quality = when {
                                result.gatewayPingMs == null && result.internetPingMs != null ->
                                    SignalQuality.MODERATE
                                result.gatewayPingMs == null -> SignalQuality.WEAK
                                result.gatewayPingMs <= 15.0 -> SignalQuality.GOOD
                                result.gatewayPingMs <= 30.0 -> SignalQuality.MODERATE
                                else -> SignalQuality.WEAK
                            },
                            explanation = PlainLanguageAdvisor.explainGatewayPing(result),
                            onExplain = onExplain,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        MetricWithPlainInfo(
                            label = "Ping Internet",
                            technicalValue = result.internetPingMs?.let {
                                "${"%.0f".format(Locale.ROOT, it)} ms"
                            } ?: "Gagal",
                            plainSummary = "DNS ${result.dnsTarget}.",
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

                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                    ) {
                        MetricWithPlainInfo(
                            label = "Jitter",
                            technicalValue = result.internetJitterMs?.let {
                                "${"%.1f".format(Locale.ROOT, it)} ms"
                            } ?: "—",
                            plainSummary = when {
                                result.internetJitterMs == null -> "Belum ada sampel."
                                result.internetJitterMs <= 12.0 -> "Jeda paket rata."
                                else -> "Jeda naik-turun."
                            },
                            quality = when {
                                result.internetJitterMs == null -> SignalQuality.MODERATE
                                result.internetJitterMs <= 10.0 -> SignalQuality.GOOD
                                result.internetJitterMs <= 22.0 -> SignalQuality.MODERATE
                                else -> SignalQuality.WEAK
                            },
                            explanation = PlainLanguageAdvisor.explainJitter(result),
                            onExplain = onExplain,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        val maxLoss = maxOf(result.gatewayLossPercent, result.internetLossPercent)
                        MetricWithPlainInfo(
                            label = "Packet Loss",
                            technicalValue = "$maxLoss%",
                            plainSummary = if (maxLoss == 0) "Utuh tanpa hilang." else "Ada paket hilang.",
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

@Composable
private fun SpeedTestPanel(
    isRunning: Boolean,
    progress: SpeedTestProgress?,
    result: SpeedTestResult?,
    resultAge: String?,
    onRunTest: () -> Unit,
    onCancelTest: () -> Unit,
    onExplain: (PlainExplanation) -> Unit
) {
    val semantic = LocalSemanticColors.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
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
                            text = "Tes Kecepatan Unduh & Unggah",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (result != null && resultAge != null) {
                                "Terakhir tes: $resultAge"
                            } else {
                                "Server Cloudflare · ±29 MB per tes"
                            },
                            style = MaterialTheme.typography.bodySmall.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    if (isRunning) {
                        OutlinedButton(
                            onClick = onCancelTest,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Batalkan")
                        }
                    } else {
                        Button(
                            onClick = onRunTest,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(if (result == null) "Mulai Tes" else "Tes Ulang")
                        }
                    }
                }

                if (isRunning && progress != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { progress.fraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = progress.phase,
                        style = MaterialTheme.typography.bodySmall.monoTabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (result == null) {
                    // Be honest about the cost up front: the probe moves ~29 MB.
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Mengunduh ±25 MB dan mengunggah ±4 MB. Jalankan lewat Wi-Fi, bukan paket data.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (result != null) {
            val downQuality = ChannelUtils.downloadToQuality(result.downloadMbps)
            LeftAccentStrip(accentColor = semantic.colorFor(downQuality)) {
                Text(
                    text = speedVerdict(result.downloadMbps),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = semantic.colorFor(downQuality)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Terakhir diukur ${resultAge ?: "baru saja"} · ±29 MB data terpakai.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    MetricWithPlainInfo(
                        label = "Unduh",
                        technicalValue = "%.1f Mbps".format(Locale.ROOT, result.downloadMbps),
                        plainSummary = when (ChannelUtils.downloadToQuality(result.downloadMbps)) {
                            SignalQuality.GOOD -> "Lancar untuk 4K."
                            SignalQuality.MODERATE -> "Cukup untuk HD."
                            SignalQuality.WEAK -> "Lambat untuk HD."
                        },
                        quality = downQuality,
                        explanation = PlainLanguageAdvisor.explainDownloadSpeed(result),
                        onExplain = onExplain,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    MetricWithPlainInfo(
                        label = "Unggah",
                        technicalValue = "%.1f Mbps".format(Locale.ROOT, result.uploadMbps),
                        plainSummary = when (ChannelUtils.uploadToQuality(result.uploadMbps)) {
                            SignalQuality.GOOD -> "Video call lancar."
                            SignalQuality.MODERATE -> "Video call cukup."
                            SignalQuality.WEAK -> "Video call tersendat."
                        },
                        quality = ChannelUtils.uploadToQuality(result.uploadMbps),
                        explanation = PlainLanguageAdvisor.explainUploadSpeed(result),
                        onExplain = onExplain,
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    MetricWithPlainInfo(
                        label = "Latensi",
                        technicalValue = result.latencyMs?.let {
                            "%.0f ms".format(Locale.ROOT, it)
                        } ?: "—",
                        plainSummary = when {
                            result.latencyMs == null -> "Server tidak terjangkau."
                            result.latencyMs <= 40.0 -> "Respon cepat."
                            result.latencyMs <= 90.0 -> "Respon sedang."
                            else -> "Respon lambat."
                        },
                        quality = ChannelUtils.tcpLatencyToQuality(result.latencyMs),
                        explanation = PlainLanguageAdvisor.explainSpeedLatency(result),
                        onExplain = onExplain,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private fun speedVerdict(downloadMbps: Double): String = when {
    downloadMbps >= 25.0 -> "Unduh sangat lega — siap untuk 4K dan unduhan besar"
    downloadMbps >= 10.0 -> "Unduh cukup untuk streaming HD dan kerja daring"
    downloadMbps >= 1.0 -> "Unduh lambat — nonton HD bisa tersendat"
    else -> "Unduh nyaris gagal — coba ulangi dekat router"
}

/** Compact security notice for the network the phone is currently joined to. */
@Composable
private fun ConnectedSecurityStrip(warning: ConfigWarning) {
    val semantic = LocalSemanticColors.current
    val tint = semantic.colorFor(warning.severity)
    LeftAccentStrip(accentColor = tint) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = AirWaveIcons.Warning,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = warning.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = tint
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = warning.message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
