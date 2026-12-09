package com.airwave.wifianalyzer.ui.screens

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.OuiLookup
import com.airwave.wifianalyzer.domain.PlainLanguageAdvisor
import com.airwave.wifianalyzer.domain.SecurityAnalyzer
import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.ChannelScore
import com.airwave.wifianalyzer.domain.model.ConfigWarning
import com.airwave.wifianalyzer.domain.model.LocationPermissionLevel
import com.airwave.wifianalyzer.domain.model.PlainExplanation
import com.airwave.wifianalyzer.domain.model.RoamingSuggestion
import com.airwave.wifianalyzer.domain.model.ScanHistoryEntry
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.domain.model.WifiBand
import com.airwave.wifianalyzer.ui.AirWaveUiState
import com.airwave.wifianalyzer.ui.components.AirWaveIcons
import com.airwave.wifianalyzer.ui.components.ChannelChartCanvas
import com.airwave.wifianalyzer.ui.components.LeftAccentStrip
import com.airwave.wifianalyzer.ui.components.LocationPermissionCard
import com.airwave.wifianalyzer.ui.components.LocationServiceOffBanner
import com.airwave.wifianalyzer.ui.components.PreciseLocationCard
import com.airwave.wifianalyzer.ui.components.ScanHistoryTrendChart
import com.airwave.wifianalyzer.ui.components.SectionEyebrow
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors
import com.airwave.wifianalyzer.ui.theme.monoTabular
import com.airwave.wifianalyzer.ui.theme.tabular
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChannelScreen(
    state: AirWaveUiState,
    onSelectBand: (WifiBand) -> Unit,
    onRefreshScan: () -> Unit,
    onExportCsv: () -> Unit,
    onExplain: (PlainExplanation) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onClearScanHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val analysis = state.selectedBandAnalysis
    val connectedChannel = state.connected?.takeIf { it.band == state.selectedBand }?.channel

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (state.locationPermissionLevel) {
            LocationPermissionLevel.NONE -> {
                item {
                    LocationPermissionCard(
                        onRequestPermission = onRequestPermission,
                        onOpenAppSettings = onOpenAppSettings
                    )
                }
                return@LazyColumn
            }
            LocationPermissionLevel.COARSE_ONLY -> {
                item {
                    PreciseLocationCard(
                        onRequestPermission = onRequestPermission,
                        onOpenAppSettings = onOpenAppSettings
                    )
                }
                return@LazyColumn
            }
            LocationPermissionLevel.FINE -> Unit
        }

        if (!state.isLocationEnabled) {
            item {
                LocationServiceOffBanner(onOpenLocationSettings = onOpenLocationSettings)
            }
        }

        // Clean monochrome band switcher + inline scan status
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val count24 = state.scanResults.count { it.band == WifiBand.BAND_24_GHZ }
                val count5 = state.scanResults.count { it.band == WifiBand.BAND_5_GHZ }
                val count6 = state.scanResults.count { it.band == WifiBand.BAND_6_GHZ }
                BandSwitcherBar(
                    selectedBand = state.selectedBand,
                    count24 = count24,
                    count5 = count5,
                    count6 = count6,
                    onSelectBand = onSelectBand
                )
                ScanStatusLine(
                    lastUpdatedText = state.lastUpdatedLabel,
                    isAutoRefreshEnabled = state.isAutoRefreshEnabled,
                    isThrottled = state.isThrottled,
                    isScanning = state.isScanning,
                    throttleNotice = state.throttleMessage,
                    onRefresh = onRefreshScan,
                    onExport = onExportCsv
                )
            }
        }

        // Editorial recommendation strip
        item {
            RecommendationStrip(
                analysis = analysis,
                onExplain = {
                    onExplain(PlainLanguageAdvisor.explainChannelRecommendation(analysis))
                }
            )
        }

        analysis.roamingSuggestion?.let { suggestion ->
            item {
                RoamingStrip(
                    suggestion = suggestion,
                    onClick = { onExplain(PlainLanguageAdvisor.explainRoaming(suggestion)) }
                )
            }
        }

        // Security posture is band-independent, so it lives outside the
        // per-band analysis warning list.
        val securityWarnings = SecurityAnalyzer.analyze(state.scanResults, state.connected)
        if (securityWarnings.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    securityWarnings.forEach { warning ->
                        WarningStrip(warning = warning)
                    }
                }
            }
        }

        // Conditional configuration warnings
        if (analysis.warnings.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    analysis.warnings.forEach { warning ->
                        WarningStrip(warning = warning)
                    }
                }
            }
        }

        // RF Spectrum Canvas block
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionEyebrow(
                    text = when (state.selectedBand) {
                        WifiBand.BAND_24_GHZ -> "Spektrum & Overlap 2.4 GHz"
                        WifiBand.BAND_5_GHZ -> "Kepadatan Channel 5 GHz"
                        WifiBand.BAND_6_GHZ -> "Kepadatan Channel 6 GHz"
                        WifiBand.UNKNOWN -> "Kepadatan Channel"
                    }
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Box(modifier = Modifier.padding(14.dp)) {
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
        }

        // Unified channel comparison strip
        item {
            ChannelComparisonStrip(
                band = state.selectedBand,
                scores = analysis.scores,
                connectedChannel = connectedChannel
            )
        }

        // Unified flat nearby AP list
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionEyebrow(
                    text = "Jaringan Sekitar · ${state.selectedBand.label} (${analysis.networksInBand.size})"
                )
                if (analysis.networksInBand.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "Belum ada jaringan ${state.selectedBand.label} terdeteksi. Pastikan Wi-Fi & Lokasi aktif lalu tekan Pindai. Jika lokasi hanya 'Perkiraan', daftar Wi-Fi tidak akan muncul di Android.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column {
                            analysis.networksInBand.forEachIndexed { idx, ap ->
                                NearbyApRow(ap = ap)
                                if (idx < analysis.networksInBand.lastIndex) {
                                    HorizontalDivider(
                                        thickness = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.scanHistory.isNotEmpty()) {
            item {
                ScanHistoryCard(
                    entries = state.scanHistory,
                    onClear = onClearScanHistory
                )
            }
        }
    }
}

@Composable
private fun ScanHistoryCard(
    entries: List<ScanHistoryEntry>,
    onClear: () -> Unit
) {
    val formatter = remember {
        SimpleDateFormat("dd MMM · HH:mm", Locale.forLanguageTag("id-ID"))
    }
    // The store keeps up to 50 scans; show the newest 8 until the user asks
    // for the full list (the "(50)" label used to promise more than we showed).
    var showAll by rememberSaveable { mutableStateOf(false) }
    val visible = remember(entries, showAll) {
        if (showAll) entries.reversed() else entries.takeLast(8).reversed()
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionEyebrow(text = "Riwayat Pindai (${entries.size})")
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (entries.size > 8) {
                    TextButton(
                        onClick = { showAll = !showAll },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text(
                            if (showAll) "Sedikit" else "Lihat semua",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
                TextButton(
                    onClick = onClear,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Bersihkan", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column {
                if (entries.size >= 2) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = "Tren ${minOf(entries.size, 30)} pindai terakhir",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        ScanHistoryTrendChart(entries = entries)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Batang: jumlah AP terdeteksi · Garis: sinyal HP saat dipindai",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
                visible.forEachIndexed { idx, entry ->
                    ScanHistoryRow(entry = entry, formatter = formatter)
                    if (idx < visible.lastIndex) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScanHistoryRow(
    entry: ScanHistoryEntry,
    formatter: SimpleDateFormat
) {
    val semantic = LocalSemanticColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = formatter.format(Date(entry.timestampMillis)),
            style = MaterialTheme.typography.bodySmall.monoTabular(),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "${entry.apCount} AP",
            style = MaterialTheme.typography.bodySmall.monoTabular().copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = entry.connectedSsid?.let { ssid ->
                val channel = entry.connectedChannel?.takeIf { it > 0 }?.let { "Ch $it" }
                listOfNotNull(ssid, channel).joinToString(" · ")
            } ?: "Tidak terhubung",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        entry.connectedRssiDbm?.let { rssi ->
            Text(
                text = "$rssi dBm",
                style = MaterialTheme.typography.bodySmall.monoTabular().copy(
                    fontWeight = FontWeight.Medium
                ),
                color = semantic.colorFor(ChannelUtils.rssiToQuality(rssi))
            )
        }
    }
}

@Composable
private fun BandSwitcherBar(
    selectedBand: WifiBand,
    count24: Int,
    count5: Int,
    count6: Int,
    onSelectBand: (WifiBand) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BandTabButton(
                label = "2.4G ($count24)",
                selected = selectedBand == WifiBand.BAND_24_GHZ,
                onClick = { onSelectBand(WifiBand.BAND_24_GHZ) },
                modifier = Modifier.weight(1f)
            )
            BandTabButton(
                label = "5G ($count5)",
                selected = selectedBand == WifiBand.BAND_5_GHZ,
                onClick = { onSelectBand(WifiBand.BAND_5_GHZ) },
                modifier = Modifier.weight(1f)
            )
            BandTabButton(
                label = "6G ($count6)",
                selected = selectedBand == WifiBand.BAND_6_GHZ,
                onClick = { onSelectBand(WifiBand.BAND_6_GHZ) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun BandTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.monoTabular().copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun ScanStatusLine(
    lastUpdatedText: String,
    isAutoRefreshEnabled: Boolean,
    isThrottled: Boolean,
    isScanning: Boolean,
    throttleNotice: String?,
    onRefresh: () -> Unit,
    onExport: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = lastUpdatedText,
                style = MaterialTheme.typography.bodySmall.monoTabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            OutlinedButton(
                onClick = onExport,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = AirWaveIcons.Share,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("CSV", style = MaterialTheme.typography.labelMedium)
            }
            Spacer(modifier = Modifier.width(6.dp))
            OutlinedButton(
                onClick = onRefresh,
                enabled = !isScanning,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = AirWaveIcons.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text("Pindai", style = MaterialTheme.typography.labelMedium)
            }
        }
        if (isAutoRefreshEnabled) {
            Text(
                text = "Pemindaian otomatis aktif · setiap 60 detik",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isScanning || isThrottled || throttleNotice != null) {
            Text(
                text = throttleNotice ?: if (isScanning) {
                    "Sedang memindai Wi-Fi sekitar…"
                } else {
                    "Android membatasi pemindaian otomatis (maks. 4x per 2 menit) untuk hemat baterai."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (isThrottled) {
                    LocalSemanticColors.current.moderate
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

@Composable
private fun RecommendationStrip(
    analysis: ChannelAnalysisResult,
    onExplain: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val accent = if (analysis.recommendedChannel != null) {
        semantic.good
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    LeftAccentStrip(
        accentColor = accent,
        onClick = onExplain
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = analysis.recommendationTitle,
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = accent
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = analysis.recommendationReason,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = AirWaveIcons.HelpCircle,
                contentDescription = "Penjelasan Rekomendasi Channel",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun RoamingStrip(
    suggestion: RoamingSuggestion,
    onClick: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    LeftAccentStrip(
        accentColor = semantic.moderate,
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = AirWaveIcons.Route,
                contentDescription = null,
                tint = semantic.moderate,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Saran Pindah Titik Akses",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = semantic.moderate
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "HP masih menempel di ${suggestion.currentRssiDbm} dBm, padahal ada titik ${suggestion.betterBand.label} dengan SSID sama di ${suggestion.betterRssiDbm} dBm (+${suggestion.gainDb} dB).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun WarningStrip(warning: ConfigWarning) {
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

@Composable
private fun ChannelComparisonStrip(
    band: WifiBand,
    scores: List<ChannelScore>,
    connectedChannel: Int?
) {
    val keyScores = if (band == WifiBand.BAND_24_GHZ) {
        scores.filter { it.channel in listOf(1, 6, 11) }
    } else {
        val recommended = scores.firstOrNull { it.isRecommended }?.channel
        val priority = listOfNotNull(recommended, connectedChannel)
            .distinct()
            .mapNotNull { channel -> scores.firstOrNull { it.channel == channel } }
        val remainingSlots = (4 - priority.size).coerceAtLeast(0)
        val others = scores
            .filter { it.channel !in priority.map { p -> p.channel } }
            .take(remainingSlots)
        (priority + others).distinctBy { it.channel }.take(4).sortedBy { it.channel }
    }
    if (keyScores.isEmpty()) return

    val semantic = LocalSemanticColors.current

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
            keyScores.forEachIndexed { idx, score ->
                val color = semantic.colorFor(score.level)
                val isActive = score.channel == connectedChannel
                val tag = when {
                    score.isRecommended && isActive -> "AKTIF · OPTIMAL"
                    score.isRecommended -> "OPTIMAL"
                    isActive -> "AKTIF"
                    else -> "—"
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ch ${score.channel}",
                            style = MaterialTheme.typography.titleSmall.monoTabular().copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (score.isRecommended) semantic.good else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${score.congestionScore}%",
                            style = MaterialTheme.typography.bodySmall.monoTabular(),
                            color = color
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Thin 3.dp congestion bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((score.congestionScore / 100f).coerceIn(0.06f, 1f))
                                .fillMaxHeight()
                                .background(color)
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = tag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.5.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = when {
                            score.isRecommended -> semantic.good
                            isActive -> MaterialTheme.colorScheme.onSurface
                            else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (idx < keyScores.lastIndex) {
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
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
    val unlit = MaterialTheme.colorScheme.outlineVariant
    val vendor = OuiLookup.vendorFor(ap.bssid)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 11.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Micro 3-bar RF signal indicator
            Canvas(modifier = Modifier.size(width = 14.dp, height = 14.dp)) {
                val activeBars = when (quality) {
                    SignalQuality.GOOD -> 3
                    SignalQuality.MODERATE -> 2
                    SignalQuality.WEAK -> 1
                }
                val barW = 3.dp.toPx()
                val gap = 2.dp.toPx()
                for (i in 0 until 3) {
                    val h = size.height * ((i + 1) / 3f)
                    drawRoundRect(
                        color = if (i < activeBars) accent else unlit,
                        topLeft = Offset(i * (barW + gap), size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = ap.ssid,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (ap.isConnected) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = semantic.goodContainer
                        ) {
                            Text(
                                text = "ANDA",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = semantic.good,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append("Ch ${ap.channel} · ${ChannelUtils.channelWidthLabel(ap.channelWidthMhz)} · ${ap.securityType}")
                        if (vendor != null) append(" · $vendor")
                    },
                    style = MaterialTheme.typography.bodySmall.monoTabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = "${ap.rssiDbm} dBm",
            style = MaterialTheme.typography.titleSmall.monoTabular().copy(fontWeight = FontWeight.Bold),
            color = accent
        )
    }
}
