package com.airwave.wifianalyzer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.airwave.wifianalyzer.data.LatencyTestProgress
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.LatencyThresholds
import com.airwave.wifianalyzer.domain.OuiLookup
import com.airwave.wifianalyzer.domain.PlainLanguageAdvisor
import com.airwave.wifianalyzer.domain.SecurityAnalyzer
import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.ConfigWarning
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.LocationPermissionLevel
import com.airwave.wifianalyzer.domain.model.OptimizationSnapshot
import com.airwave.wifianalyzer.domain.model.PlainExplanation
import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.domain.model.SpeedTestProgress
import com.airwave.wifianalyzer.domain.model.SpeedTestResult
import com.airwave.wifianalyzer.domain.model.SignalSample
import com.airwave.wifianalyzer.domain.model.UnifiedDiagnosis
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
    onCopyText: (String, String) -> Unit,
    onShareTextSummary: () -> Unit,
    onSaveBeforeSnapshot: () -> Unit,
    onClearBeforeSnapshot: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onCancelUpdateDownload: () -> Unit,
    onOpenReleasePage: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    var showSignalFinder by remember { mutableStateOf(false) }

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
                        progressPercent = state.downloadProgressPercent,
                        message = state.updateMessage,
                        onDownload = onDownloadUpdate,
                        onCancelDownload = onCancelUpdateDownload,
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

                state.unifiedDiagnosis?.let { diag ->
                    item {
                        UnifiedDiagnosisCard(diagnosis = diag)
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
                    BeforeAfterCard(
                        connected = connected,
                        analysis = state.selectedBandAnalysis,
                        scanResults = state.scanResults,
                        latencyResult = state.latencyResult,
                        before = state.beforeSnapshot,
                        onSaveBefore = onSaveBeforeSnapshot,
                        onClearBefore = onClearBeforeSnapshot
                    )
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionEyebrow(text = "Telemetri Jaringan")
                        NetworkTelemetryGrid(
                            connected = connected,
                            onExplain = onExplain,
                            onCopyText = onCopyText
                        )
                    }
                }

                item {
                    QuickActionsRow(
                        hasGatewayIp = !connected.gatewayIp.isNullOrBlank(),
                        onOpenRouterAdmin = onOpenRouterAdmin,
                        onCopyGatewayIp = {
                            connected.gatewayIp?.let { onCopyText("IP Router", it) }
                        },
                        onOpenSignalFinder = { showSignalFinder = true },
                        onShareTextSummary = onShareTextSummary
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
                            customTarget = state.settings.customPingHost,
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
        }
    }

    val connectedForFinder = state.connected
    if (showSignalFinder && connectedForFinder != null) {
        SignalFinderModal(
            connected = connectedForFinder,
            signalHistory = state.signalHistory,
            onDismiss = { showSignalFinder = false }
        )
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
    val channelTag = if (connected.channel > 0) "Ch ${connected.channel}" else "Ch —"
    val speedText = if (connected.linkSpeedMbps > 0) "${connected.linkSpeedMbps} Mbps" else "—"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top identity strip with secondary metadata line so long security labels never crush SSID
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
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
                    connected.wifiStandard?.let { std ->
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = std,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${connected.band.label} · $channelTag · ${connected.securityType}",
                        style = MaterialTheme.typography.bodySmall.monoTabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (connected.hasCaptivePortal) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = semantic.moderateContainer
                        ) {
                            Text(
                                text = "Perlu Login Portal",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = semantic.moderate,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (connected.hasValidatedInternet == false) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = semantic.weakContainer
                        ) {
                            Text(
                                text = "Tanpa Internet",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                color = semantic.weak,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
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
                            style = MaterialTheme.typography.displayLarge,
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
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun UnifiedDiagnosisCard(diagnosis: UnifiedDiagnosis) {
    val semantic = LocalSemanticColors.current
    val tint = semantic.colorFor(diagnosis.overallStatus)
    var expanded by rememberSaveable(diagnosis.headline) {
        mutableStateOf(diagnosis.overallStatus != SignalQuality.GOOD)
    }

    LeftAccentStrip(
        accentColor = tint,
        onClick = { expanded = !expanded }
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SectionEyebrow(text = "Diagnosis Cepat")
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = diagnosis.headline,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = tint
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = if (expanded) AirWaveIcons.ChevronUp else AirWaveIcons.ChevronDown,
                contentDescription = if (expanded) "Tutup langkah" else "Lihat langkah",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = diagnosis.rootCause,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        AnimatedVisibility(visible = expanded && diagnosis.prioritySteps.isNotEmpty()) {
            Column(modifier = Modifier.padding(top = 8.dp)) {
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(6.dp))
                diagnosis.prioritySteps.forEachIndexed { idx, step ->
                    Row(
                        modifier = Modifier.padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${idx + 1}.",
                            style = MaterialTheme.typography.bodySmall.monoTabular().copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = tint
                        )
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BeforeAfterCard(
    connected: ConnectedWifiInfo,
    analysis: ChannelAnalysisResult,
    scanResults: List<com.airwave.wifianalyzer.domain.model.ScannedWifiAp>,
    latencyResult: LatencyProbeResult?,
    before: OptimizationSnapshot?,
    onSaveBefore: () -> Unit,
    onClearBefore: () -> Unit
) {
    val semantic = LocalSemanticColors.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionEyebrow(text = "Pelacak Sebelum & Sesudah")
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            if (before == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Simpan Kondisi Awal",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Catat sinyal & ping sebelum mengganti channel atau memindah router.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedButton(
                        onClick = onSaveBefore,
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text("Tandai Awal", style = MaterialTheme.typography.labelMedium)
                    }
                }
            } else {
                val currentBandAnalysis = if (connected.band == analysis.band) {
                    analysis
                } else {
                    com.airwave.wifianalyzer.domain.ChannelAnalyzer.analyze(
                        networks = scanResults,
                        band = connected.band,
                        connected = connected
                    )
                }
                val currentCongestion = currentBandAnalysis.scores
                    .firstOrNull { it.channel == connected.channel }
                    ?.congestionScore

                val rssiDelta = connected.rssiDbm - before.rssiDbm
                val congestionDelta = if (before.congestionScore != null && currentCongestion != null) {
                    currentCongestion - before.congestionScore
                } else {
                    null
                }
                val pingBefore = before.internetPingMs ?: before.gatewayPingMs
                val pingNow = latencyResult?.internetPingMs ?: latencyResult?.gatewayPingMs
                val pingDelta = if (pingBefore != null && pingNow != null) {
                    (pingNow - pingBefore).toInt()
                } else {
                    null
                }

                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Perbandingan · ${before.ssid}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = onSaveBefore,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Perbarui", style = MaterialTheme.typography.labelSmall)
                            }
                            TextButton(
                                onClick = onClearBefore,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text("Reset", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DeltaChip(
                            label = "Sinyal",
                            comparison = "${before.rssiDbm} → ${connected.rssiDbm} dBm",
                            deltaText = if (rssiDelta >= 0) "+$rssiDelta dB" else "$rssiDelta dB",
                            color = when {
                                rssiDelta > 0 -> semantic.good
                                rssiDelta < 0 -> semantic.weak
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f)
                        )

                        DeltaChip(
                            label = "Kepadatan",
                            comparison = if (before.congestionScore != null && currentCongestion != null) {
                                "${before.congestionScore}% → $currentCongestion%"
                            } else {
                                "Ch ${before.channel} → ${connected.channel}"
                            },
                            deltaText = congestionDelta?.let { d ->
                                if (d > 0) "+$d%" else "$d%"
                            } ?: "—",
                            color = when {
                                congestionDelta == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                congestionDelta < 0 -> semantic.good
                                congestionDelta > 0 -> semantic.weak
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f)
                        )

                        DeltaChip(
                            label = "Ping",
                            comparison = if (pingBefore != null && pingNow != null) {
                                "${pingBefore.toInt()} → ${pingNow.toInt()} ms"
                            } else {
                                "Jalankan tes"
                            },
                            deltaText = pingDelta?.let { d ->
                                if (d > 0) "+$d ms" else "$d ms"
                            } ?: "—",
                            color = when {
                                pingDelta == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                pingDelta < 0 -> semantic.good
                                pingDelta > 0 -> semantic.weak
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeltaChip(
    label: String,
    comparison: String,
    deltaText: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = label.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = comparison,
            style = MaterialTheme.typography.bodySmall.monoTabular().copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = deltaText,
            style = MaterialTheme.typography.labelSmall.monoTabular(),
            color = color
        )
    }
}

@Composable
private fun QuickActionsRow(
    hasGatewayIp: Boolean,
    onOpenRouterAdmin: () -> Unit,
    onCopyGatewayIp: () -> Unit,
    onOpenSignalFinder: () -> Unit,
    onShareTextSummary: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionEyebrow(text = "Aksi Cepat")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenRouterAdmin,
                enabled = hasGatewayIp,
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
                onClick = onCopyGatewayIp,
                enabled = hasGatewayIp,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = AirWaveIcons.Copy,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Salin IP", style = MaterialTheme.typography.labelMedium)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onOpenSignalFinder,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = AirWaveIcons.Radar,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Pencari Sinyal", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onShareTextSummary,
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
                Text("Ringkasan WA", style = MaterialTheme.typography.labelMedium)
            }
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
    val density = LocalDensity.current
    val scaleStyle = remember(labelColor) {
        TextStyle(
            color = labelColor,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontFeatureSettings = "tnum"
        )
    }
    val labelHeightPx = remember(scaleStyle) {
        textMeasurer.measure("-90", scaleStyle).size.height
    }
    val totalHeightDp = with(density) { 20.dp + 6.dp + labelHeightPx.toDp() }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(totalHeightDp)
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
    onExplain: (PlainExplanation) -> Unit,
    onCopyText: (String, String) -> Unit
) {
    var showDetails by rememberSaveable { mutableStateOf(false) }
    val isWide24 = connected.band == WifiBand.BAND_24_GHZ && (connected.channelWidthMhz ?: 20) >= 40
    val widthValue = connected.channelWidthMhz?.let { ChannelUtils.channelWidthLabel(it) } ?: "—"
    val widthQuality = when {
        connected.channelWidthMhz == null -> null
        isWide24 -> SignalQuality.MODERATE
        else -> SignalQuality.GOOD
    }
    val freqText = if (connected.frequencyMhz > 0) "${connected.frequencyMhz} MHz" else "—"
    val channelText = if (connected.channel > 0) "Ch ${connected.channel}" else "Ch —"
    val freqPlain = if (connected.frequencyMhz > 0) {
        "Pita ${connected.band.label}, $channelText."
    } else {
        "Frekuensi belum terbaca."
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
                    technicalValue = freqText,
                    plainSummary = freqPlain,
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
                    plainSummary = if (isWide24) "Rawan tabrakan di 2.4 GHz." else "Lebar spektrum aktif.",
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

            // Collapsible Technical Details footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showDetails = !showDetails }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Detail Teknis (Standar, IP Lokal, BSSID, DNS)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    imageVector = if (showDetails) AirWaveIcons.ChevronUp else AirWaveIcons.ChevronDown,
                    contentDescription = if (showDetails) "Tutup detail teknis" else "Buka detail teknis",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }

            AnimatedVisibility(visible = showDetails) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(6.dp))

                    DetailRow(
                        label = "Generasi Wi-Fi",
                        value = connected.wifiStandard ?: "Tidak terdeteksi",
                        onClick = { onExplain(PlainLanguageAdvisor.explainWifiStandard(connected.wifiStandard)) }
                    )

                    if (connected.txLinkSpeedMbps != null || connected.rxLinkSpeedMbps != null) {
                        DetailRow(
                            label = "Tx / Rx Link",
                            value = "${connected.txLinkSpeedMbps ?: "—"} / ${connected.rxLinkSpeedMbps ?: "—"} Mbps"
                        )
                    }

                    DetailRow(
                        label = "IP Lokal HP",
                        value = connected.ipAddress ?: "—",
                        copyValue = connected.ipAddress,
                        onCopy = { ip -> onCopyText("IP Lokal", ip) },
                        onClick = { onExplain(PlainLanguageAdvisor.explainLocalAddress(connected)) }
                    )

                    val vendor = OuiLookup.vendorFor(connected.bssid)
                    val bssidDisplay = when {
                        connected.bssid != null && vendor != null -> "${connected.bssid} ($vendor)"
                        connected.bssid != null -> connected.bssid
                        else -> "—"
                    }
                    DetailRow(
                        label = "BSSID Router",
                        value = bssidDisplay,
                        copyValue = connected.bssid,
                        onCopy = { mac -> onCopyText("BSSID Router", mac) }
                    )

                    DetailRow(
                        label = "Server DNS",
                        value = connected.dnsServers.joinToString(", ").ifBlank { "—" },
                        onClick = { onExplain(PlainLanguageAdvisor.explainDns(connected)) }
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
    copyValue: String? = null,
    onCopy: ((String) -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall.monoTabular(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (copyValue != null && onCopy != null) {
                IconButton(
                    onClick = { onCopy(copyValue) },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = AirWaveIcons.Copy,
                        contentDescription = "Salin $label",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                }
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
    customTarget: String,
    onRunTest: () -> Unit,
    onCancelTest: () -> Unit,
    onExplain: (PlainExplanation) -> Unit
) {
    val semantic = LocalSemanticColors.current
    val targetLabel = customTarget.trim().ifBlank { "DNS publik" }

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
                            text = if (result != null && resultAge != null) {
                                "Terakhir tes: $resultAge · Router ${gatewayIp ?: "otomatis"}"
                            } else {
                                "Router ${gatewayIp ?: "otomatis"} vs $targetLabel"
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
                        val gwQuality = LatencyThresholds.gatewayPingQuality(
                            result.gatewayPingMs,
                            result.internetPingMs
                        )
                        MetricWithPlainInfo(
                            label = "Ping Router",
                            technicalValue = result.gatewayPingMs?.let {
                                "${"%.1f".format(Locale.ROOT, it)} ms"
                            } ?: "Tidak menjawab",
                            plainSummary = when {
                                result.gatewayPingMs != null &&
                                    result.gatewayPingMs <= LatencyThresholds.GATEWAY_GOOD_MAX_MS ->
                                    "Jalur lokal lancar."
                                result.gatewayPingMs != null &&
                                    result.gatewayPingMs <= LatencyThresholds.GATEWAY_MODERATE_MAX_MS ->
                                    "Jalur lokal cukup baik."
                                result.gatewayPingMs != null -> "Lokal agak terhambat."
                                result.internetPingMs != null -> "Router blokir ping (bisa normal)."
                                else -> "Tidak merespons."
                            },
                            quality = gwQuality,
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
                            plainSummary = "Target ${result.dnsTarget}.",
                            quality = LatencyThresholds.internetPingQuality(result.internetPingMs),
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
                        val jitterQuality = LatencyThresholds.jitterQuality(result.internetJitterMs)
                        MetricWithPlainInfo(
                            label = "Jitter",
                            technicalValue = result.internetJitterMs?.let {
                                "${"%.1f".format(Locale.ROOT, it)} ms"
                            } ?: "—",
                            plainSummary = when {
                                result.internetJitterMs == null -> "Belum ada sampel."
                                result.internetJitterMs <= LatencyThresholds.JITTER_GOOD_MAX_MS -> "Jeda paket rata."
                                result.internetJitterMs <= LatencyThresholds.JITTER_MODERATE_MAX_MS -> "Jeda cukup rata."
                                else -> "Jeda naik-turun."
                            },
                            quality = jitterQuality,
                            explanation = PlainLanguageAdvisor.explainJitter(result),
                            onExplain = onExplain,
                            modifier = Modifier.weight(1f)
                        )
                        VerticalDivider(
                            modifier = Modifier.fillMaxHeight(),
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        val effectiveLoss = LatencyThresholds.effectivePacketLoss(result)
                        val lossQuality = LatencyThresholds.packetLossQuality(result)
                        MetricWithPlainInfo(
                            label = "Packet Loss",
                            technicalValue = "$effectiveLoss%",
                            plainSummary = when {
                                result.gatewayBlockedProbes && effectiveLoss == 0 ->
                                    "Router blokir ping; internet utuh."
                                result.gatewayBlockedProbes ->
                                    "Paket internet hilang (lokal diabaikan)."
                                effectiveLoss == 0 -> "Utuh tanpa hilang."
                                else -> "Ada paket hilang."
                            },
                            quality = lossQuality,
                            explanation = PlainLanguageAdvisor.explainPacketLoss(result),
                            onExplain = onExplain,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (result.gatewayJitterMs != null || result.dnsLookupMs != null) {
                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                        ) {
                            MetricWithPlainInfo(
                                label = "Jitter Router",
                                technicalValue = result.gatewayJitterMs?.let {
                                    "${"%.1f".format(Locale.ROOT, it)} ms"
                                } ?: "—",
                                plainSummary = if (result.gatewayJitterMs != null &&
                                    result.gatewayJitterMs <= LatencyThresholds.JITTER_GOOD_MAX_MS
                                ) {
                                    "Sinyal lokal stabil."
                                } else if (result.gatewayJitterMs != null) {
                                    "Jeda lokal berfluktuasi."
                                } else {
                                    "Belum terukur."
                                },
                                quality = result.gatewayJitterMs?.let { LatencyThresholds.jitterQuality(it) },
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
                                label = "Kecepatan DNS",
                                technicalValue = result.dnsLookupMs?.let {
                                    "${"%.0f".format(Locale.ROOT, it)} ms"
                                } ?: "—",
                                plainSummary = when {
                                    result.dnsLookupMs == null -> "Belum terukur."
                                    result.dnsLookupMs <= LatencyThresholds.DNS_GOOD_MAX_MS -> "Resolusi nama cepat."
                                    result.dnsLookupMs <= LatencyThresholds.DNS_MODERATE_MAX_MS -> "Resolusi DNS wajar."
                                    else -> "Resolusi DNS lambat."
                                },
                                quality = result.dnsLookupMs?.let { LatencyThresholds.dnsLookupQuality(it) },
                                explanation = PlainLanguageAdvisor.explainDnsLookup(result.dnsLookupMs),
                                onExplain = onExplain,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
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
    // A test moves about 29 MB, so never start it from a single tap.
    var showCostDialog by remember { mutableStateOf(false) }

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
                            onClick = { showCostDialog = true },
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

        if (showCostDialog) {
            AlertDialog(
                onDismissRequest = { showCostDialog = false },
                title = { Text("Jalankan tes kecepatan?") },
                text = {
                    Text(
                        "Tes ini mengunduh ±25 MB dan mengunggah ±4 MB, total ±29 MB. " +
                            "Kalau HP memakai paket data, kuotamu berkurang sebanyak itu. " +
                            "Tes berjalan ±15 detik dan bisa dibatalkan."
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showCostDialog = false
                            onRunTest()
                        }
                    ) {
                        Text("Jalankan")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCostDialog = false }) { Text("Batal") }
                }
            )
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
                        plainSummary = when (downQuality) {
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SignalFinderModal(
    connected: ConnectedWifiInfo,
    signalHistory: List<SignalSample>,
    onDismiss: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val haptic = LocalHapticFeedback.current
    val quality = ChannelUtils.rssiToQuality(connected.rssiDbm)
    val accent = semantic.colorFor(quality)
    val percent = ChannelUtils.rssiToPercent(connected.rssiDbm)
    var previousQuality by remember { mutableStateOf(quality) }

    LaunchedEffect(quality) {
        if (quality == SignalQuality.GOOD && previousQuality != SignalQuality.GOOD) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        previousQuality = quality
    }

    val now = System.currentTimeMillis()
    val refSample = signalHistory.lastOrNull { now - it.timestampMillis >= 4_000L }
        ?: signalHistory.firstOrNull()
    val deltaDb = refSample?.let { connected.rssiDbm - it.rssiDbm } ?: 0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionEyebrow(text = "Pencari Sinyal Real-Time")
            Text(
                text = "Cari Titik Sinyal Terbaik · ${connected.ssid}",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Bawa HP berjalan pelan untuk mencari titik terkuat bagi router atau repeater. HP akan bergetar halus saat masuk zona Hijau (> -65 dBm).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = "${connected.rssiDbm}",
                                style = MaterialTheme.typography.displayLarge,
                                color = accent
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "dBm",
                                style = MaterialTheme.typography.titleMedium.monoTabular(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = PlainLanguageAdvisor.signalQualityLabel(quality),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                            Text(
                                text = when {
                                    deltaDb > 0 -> "+$deltaDb dB membaik"
                                    deltaDb < 0 -> "$deltaDb dB melemah"
                                    else -> "Stabil"
                                },
                                style = MaterialTheme.typography.bodySmall.monoTabular(),
                                color = when {
                                    deltaDb > 0 -> semantic.good
                                    deltaDb < 0 -> semantic.weak
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((percent / 100f).coerceIn(0.04f, 1f))
                                .fillMaxHeight()
                                .background(accent)
                        )
                    }

                    Text(
                        text = PlainLanguageAdvisor.signalPlainSummary(connected.rssiDbm),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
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
