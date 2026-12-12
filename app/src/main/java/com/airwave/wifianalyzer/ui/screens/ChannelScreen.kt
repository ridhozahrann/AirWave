package com.airwave.wifianalyzer.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import com.airwave.wifianalyzer.ui.components.ScanHistoryCard
import com.airwave.wifianalyzer.ui.components.SectionEyebrow
import com.airwave.wifianalyzer.ui.components.WifiDisabledCard
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors
import com.airwave.wifianalyzer.ui.theme.monoTabular
import com.airwave.wifianalyzer.ui.theme.tabular

private enum class NearbyFilter {
    ALL,
    ACTIVE_CHANNEL,
    STRONG_SIGNAL
}

private enum class NearbySort {
    RSSI_DESC,
    CHANNEL_ASC
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ChannelScreen(
    state: AirWaveUiState,
    onSelectBand: (WifiBand) -> Unit,
    onRefreshScan: () -> Unit,
    onExportCsv: () -> Unit,
    onClearScanHistory: () -> Unit,
    onExplain: (PlainExplanation) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onCopyText: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val analysis = state.selectedBandAnalysis
    val connectedChannel = state.connected?.takeIf { it.band == state.selectedBand }?.channel
    var selectedChannel by rememberSaveable(state.selectedBand) { mutableStateOf<Int?>(null) }
    var highlightedBssid by rememberSaveable(state.selectedBand) { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var nearbyFilter by rememberSaveable { mutableStateOf(NearbyFilter.ALL) }
    var nearbySort by rememberSaveable { mutableStateOf(NearbySort.RSSI_DESC) }

    val count24 = remember(state.scanResults) { state.scanResults.count { it.band == WifiBand.BAND_24_GHZ } }
    val count5 = remember(state.scanResults) { state.scanResults.count { it.band == WifiBand.BAND_5_GHZ } }
    val count6 = remember(state.scanResults) { state.scanResults.count { it.band == WifiBand.BAND_6_GHZ } }
    val show6GhzTab = state.is6GhzHardwareSupported ||
        !state.settings.hideUnsupported6Ghz ||
        count6 > 0 ||
        state.selectedBand == WifiBand.BAND_6_GHZ

    val filteredAps = remember(
        analysis.networksInBand,
        searchQuery,
        nearbyFilter,
        nearbySort,
        connectedChannel
    ) {
        val query = searchQuery.trim()
        analysis.networksInBand
            .asSequence()
            .filter { ap ->
                if (query.isBlank()) {
                    true
                } else {
                    val vendor = OuiLookup.vendorFor(ap.bssid).orEmpty()
                    ap.ssid.contains(query, ignoreCase = true) ||
                        vendor.contains(query, ignoreCase = true) ||
                        ap.channel.toString() == query
                }
            }
            .filter { ap ->
                when (nearbyFilter) {
                    NearbyFilter.ALL -> true
                    NearbyFilter.ACTIVE_CHANNEL -> connectedChannel == null || ap.channel == connectedChannel
                    NearbyFilter.STRONG_SIGNAL -> ap.rssiDbm > -70
                }
            }
            .let { seq ->
                when (nearbySort) {
                    NearbySort.RSSI_DESC -> seq.sortedByDescending { it.rssiDbm }
                    NearbySort.CHANNEL_ASC -> seq.sortedWith(
                        compareBy<ScannedWifiAp> { it.channel }.thenByDescending { it.rssiDbm }
                    )
                }
            }
            .toList()
    }

    PullToRefreshBox(
        isRefreshing = state.isScanning,
        onRefresh = onRefreshScan,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            when (state.locationPermissionLevel) {
                LocationPermissionLevel.NONE -> {
                    item(key = "perm_none") {
                        LocationPermissionCard(
                            onRequestPermission = onRequestPermission,
                            onOpenAppSettings = onOpenAppSettings
                        )
                    }
                    return@LazyColumn
                }
                LocationPermissionLevel.COARSE_ONLY -> {
                    item(key = "perm_coarse") {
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
                item(key = "loc_off") {
                    LocationServiceOffBanner(onOpenLocationSettings = onOpenLocationSettings)
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            if (!state.isWifiEnabled) {
                item(key = "wifi_off") {
                    WifiDisabledCard(onOpenWifiSettings = onOpenWifiSettings)
                }
                return@LazyColumn
            }

            item(key = "band_and_scan") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BandSwitcherBar(
                        selectedBand = state.selectedBand,
                        count24 = count24,
                        count5 = count5,
                        count6 = count6,
                        show6GhzTab = show6GhzTab,
                        onSelectBand = onSelectBand
                    )
                    ScanStatusLine(
                        lastUpdatedText = state.lastUpdatedLabel,
                        isThrottled = state.isThrottled,
                        isScanning = state.isScanning,
                        throttleNotice = state.throttleMessage,
                        onRefresh = onRefreshScan,
                        onExport = onExportCsv
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (state.selectedBand == WifiBand.BAND_6_GHZ && !state.is6GhzHardwareSupported) {
                item(key = "6ghz_unsupported") {
                    LeftAccentStrip(accentColor = LocalSemanticColors.current.moderate) {
                        Text(
                            text = "Pita 6 GHz Tidak Didukung Perangkat Keras",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Chip Wi-Fi pada HP ini tidak mendukung pita 6 GHz (Wi-Fi 6E/7), sehingga daftar jaringan 6 GHz tidak dapat dipindai.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            item(key = "rec_strip") {
                RecommendationStrip(
                    analysis = analysis,
                    onExplain = {
                        onExplain(PlainLanguageAdvisor.explainChannelRecommendation(analysis))
                    }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            analysis.roamingSuggestion?.let { suggestion ->
                item(key = "roaming") {
                    RoamingStrip(
                        suggestion = suggestion,
                        onClick = { onExplain(PlainLanguageAdvisor.explainRoaming(suggestion)) }
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            if (analysis.warnings.isNotEmpty()) {
                item(key = "warnings") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        analysis.warnings.forEach { warning ->
                            WarningStrip(warning = warning)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            // Neighbour-only security posture. The connected network's own
            // security warning already comes from analysis.warnings above.
            val securityWarnings = SecurityAnalyzer.neighbourWarnings(
                state.scanResults,
                state.connected
            )
            if (securityWarnings.isNotEmpty()) {
                item(key = "security_warnings") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        securityWarnings.forEach { warning ->
                            WarningStrip(warning = warning)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            item(key = "chart_block") {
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
                        Column(modifier = Modifier.padding(14.dp)) {
                            ChannelChartCanvas(
                                band = state.selectedBand,
                                networks = analysis.networksInBand,
                                scores = analysis.scores,
                                connected = state.connected,
                                recommendedChannel = analysis.recommendedChannel,
                                selectedChannel = selectedChannel,
                                highlightedBssid = highlightedBssid,
                                onSelectChannel = { selectedChannel = it }
                            )

                            selectedChannel?.let { ch ->
                                val score = analysis.scores.firstOrNull { it.channel == ch }
                                val directCount = analysis.networksInBand.count { it.channel == ch }
                                Spacer(modifier = Modifier.height(10.dp))
                                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Channel $ch · Kepadatan ${score?.congestionScore ?: 0}%",
                                            style = MaterialTheme.typography.titleSmall.monoTabular().copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${score?.overlappingApCount ?: 0} AP beririsan ($directCount tepat di Ch $ch)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(onClick = { selectedChannel = null }) {
                                        Text("Tutup")
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            item(key = "comparison_strip") {
                ChannelComparisonStrip(
                    band = state.selectedBand,
                    scores = analysis.scores,
                    connectedChannel = connectedChannel
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            item(key = "ap_list_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionEyebrow(
                        text = "Jaringan Sekitar · ${state.selectedBand.label} (${analysis.networksInBand.size})"
                    )
                    if (analysis.networksInBand.isNotEmpty()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it.take(32) },
                            placeholder = { Text("Cari nama Wi-Fi, merek, atau channel…") },
                            leadingIcon = {
                                Icon(
                                    imageVector = AirWaveIcons.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(
                                            imageVector = AirWaveIcons.Close,
                                            contentDescription = "Bersihkan pencarian",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Filter (what to show) and sort (how to order) are two
                        // different actions. They used to share one row of pills,
                        // which made the sort pill look like a filter. Split them
                        // into labelled rows so the difference is obvious.
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Filter:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChipPill(
                                    label = "Semua",
                                    selected = nearbyFilter == NearbyFilter.ALL,
                                    onClick = { nearbyFilter = NearbyFilter.ALL }
                                )
                                if (connectedChannel != null) {
                                    FilterChipPill(
                                        label = "Ch Aktif ($connectedChannel)",
                                        selected = nearbyFilter == NearbyFilter.ACTIVE_CHANNEL,
                                        onClick = {
                                            nearbyFilter = if (nearbyFilter == NearbyFilter.ACTIVE_CHANNEL) {
                                                NearbyFilter.ALL
                                            } else {
                                                NearbyFilter.ACTIVE_CHANNEL
                                            }
                                        }
                                    )
                                }
                                FilterChipPill(
                                    label = "Sinyal Kuat",
                                    selected = nearbyFilter == NearbyFilter.STRONG_SIGNAL,
                                    onClick = {
                                        nearbyFilter = if (nearbyFilter == NearbyFilter.STRONG_SIGNAL) {
                                            NearbyFilter.ALL
                                        } else {
                                            NearbyFilter.STRONG_SIGNAL
                                        }
                                    }
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Urutkan:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            FilterChipPill(
                                label = if (nearbySort == NearbySort.RSSI_DESC) "Sinyal terkuat dulu" else "Channel terkecil dulu",
                                selected = true,
                                onClick = {
                                    nearbySort = if (nearbySort == NearbySort.RSSI_DESC) {
                                        NearbySort.CHANNEL_ASC
                                    } else {
                                        NearbySort.RSSI_DESC
                                    }
                                }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (analysis.networksInBand.isEmpty()) {
                item(key = "ap_empty") {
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
                }
            } else if (filteredAps.isEmpty()) {
                item(key = "ap_no_match") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "Tidak ada jaringan yang cocok dengan filter pencarian saat ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = filteredAps,
                    key = { _, ap -> "${ap.bssid}_${ap.frequencyMhz}" }
                ) { idx, ap ->
                    val isExpanded = highlightedBssid != null &&
                        highlightedBssid.equals(ap.bssid, ignoreCase = true)
                    val isFirst = idx == 0
                    val isLast = idx == filteredAps.lastIndex
                    val shape = RoundedCornerShape(
                        topStart = if (isFirst) 10.dp else 0.dp,
                        topEnd = if (isFirst) 10.dp else 0.dp,
                        bottomStart = if (isLast) 10.dp else 0.dp,
                        bottomEnd = if (isLast) 10.dp else 0.dp
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = shape,
                        color = if (isExpanded) {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        NearbyApRow(
                            ap = ap,
                            isHighlighted = isExpanded,
                            onToggleHighlight = {
                                highlightedBssid = if (isExpanded) null else ap.bssid
                            },
                            onCopyBssid = { onCopyText("BSSID", ap.bssid) }
                        )
                    }
                }
            }

            if (state.scanHistory.isNotEmpty()) {
                item(key = "scan_history") {
                    ScanHistoryCard(
                        entries = state.scanHistory,
                        onClear = onClearScanHistory
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(6.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun BandSwitcherBar(
    selectedBand: WifiBand,
    count24: Int,
    count5: Int,
    count6: Int,
    show6GhzTab: Boolean,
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
            if (show6GhzTab) {
                BandTabButton(
                    label = "6G ($count6)",
                    selected = selectedBand == WifiBand.BAND_6_GHZ,
                    onClick = { onSelectBand(WifiBand.BAND_6_GHZ) },
                    modifier = Modifier.weight(1f)
                )
            }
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
                if (isScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(13.dp),
                        strokeWidth = 1.6.dp
                    )
                } else {
                    Icon(
                        imageVector = AirWaveIcons.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    if (isScanning) "Memindai…" else "Pindai",
                    style = MaterialTheme.typography.labelMedium
                )
            }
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
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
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
private fun NearbyApRow(
    ap: ScannedWifiAp,
    isHighlighted: Boolean,
    onToggleHighlight: () -> Unit,
    onCopyBssid: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val quality = ChannelUtils.rssiToQuality(ap.rssiDbm)
    val accent = semantic.colorFor(quality)
    val unlit = MaterialTheme.colorScheme.outlineVariant
    val vendor = OuiLookup.vendorFor(ap.bssid)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleHighlight)
            .padding(horizontal = 14.dp, vertical = 11.dp)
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

        AnimatedVisibility(visible = isHighlighted) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, start = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BSSID: ${ap.bssid} · ${ap.frequencyMhz} MHz",
                    style = MaterialTheme.typography.bodySmall.monoTabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onCopyBssid,
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = AirWaveIcons.Copy,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Salin BSSID", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}
