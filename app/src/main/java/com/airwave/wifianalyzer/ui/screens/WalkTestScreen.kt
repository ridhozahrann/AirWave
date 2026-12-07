package com.airwave.wifianalyzer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airwave.wifianalyzer.domain.ChannelUtils
import com.airwave.wifianalyzer.domain.model.WalkTestPoint
import com.airwave.wifianalyzer.ui.AirWaveUiState
import com.airwave.wifianalyzer.ui.components.AirWaveIcons
import com.airwave.wifianalyzer.ui.components.LeftAccentStrip
import com.airwave.wifianalyzer.ui.components.SectionEyebrow
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors
import com.airwave.wifianalyzer.ui.theme.monoTabular
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val RoomPresets = listOf(
    "Dekat Router",
    "Ruang Tamu",
    "Kamar Utama",
    "Kamar Belakang",
    "Lantai 2",
    "Teras"
)

private enum class WalkSortMode {
    RSSI,
    TIME
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalkTestScreen(
    state: AirWaveUiState,
    onAddPoint: (String, Boolean) -> Unit,
    onRemovePoint: (String) -> Unit,
    onClear: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val points = state.walkTestPoints
    var label by rememberSaveable { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }
    var selectedSsidFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var sortMode by rememberSaveable { mutableStateOf(WalkSortMode.RSSI) }

    val uniqueSsids = remember(points) { points.map { it.ssid }.distinct() }
    val activeFilter = selectedSsidFilter?.takeIf { it in uniqueSsids }
    val filteredPoints = remember(points, activeFilter, sortMode) {
        val base = if (activeFilter == null) points else points.filter { it.ssid == activeFilter }
        when (sortMode) {
            WalkSortMode.RSSI -> base.sortedByDescending { it.rssiDbm }
            WalkSortMode.TIME -> base.sortedByDescending { it.timestampMillis }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionEyebrow(text = "Walk-Test Ruangan")
                Text(
                    text = "Ukur Sinyal per Titik",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Jalan pelan-pelan ke tiap ruangan, pilih atau tulis nama titiknya, lalu tekan Catat. Bandingkan titik terkuat dan terlemah untuk mencari posisi router yang lebih baik.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        val connected = state.connected
        if (connected == null) {
            item {
                LeftAccentStrip(accentColor = LocalSemanticColors.current.moderate) {
                    Text(
                        text = "Belum ada Wi-Fi terhubung",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Sambungkan HP ke Wi-Fi terlebih dahulu untuk mencatat titik baru. Data yang sudah tersimpan di bawah tetap bisa diekspor atau dihapus.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Saat ini: ${connected.ssid} · ${connected.rssiDbm} dBm (${connected.band.label})",
                            style = MaterialTheme.typography.bodySmall.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            RoomPresets.forEach { preset ->
                                val isChosen = label.equals(preset, ignoreCase = true)
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { label = preset },
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (isChosen) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ) {
                                    Text(
                                        text = preset,
                                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.2.sp),
                                        color = if (isChosen) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it.take(32) },
                            label = { Text("Nama titik (mis. Kamar Utama)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onAddPoint(label, false)
                                    label = ""
                                },
                                enabled = !state.isRecordingWalkPoint,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Catat Titik")
                            }
                            OutlinedButton(
                                onClick = {
                                    onAddPoint(label, true)
                                    label = ""
                                },
                                enabled = !state.isRecordingWalkPoint && !connected.gatewayIp.isNullOrBlank(),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (state.isRecordingWalkPoint) "Menguji…" else "Catat + Ping")
                            }
                        }
                    }
                }
            }
        }

        if (points.isNotEmpty()) {
            val summarySource = if (filteredPoints.isNotEmpty()) filteredPoints else points
            val strongest = summarySource.maxByOrNull { it.rssiDbm }
            val weakest = summarySource.minByOrNull { it.rssiDbm }
            val average = summarySource.map { it.rssiDbm }.average()

            item {
                SectionEyebrow(text = "Ringkasan")
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryCell(
                            label = "Titik",
                            value = summarySource.size.toString(),
                            modifier = Modifier.weight(1f)
                        )
                        SummaryCell(
                            label = "Terkuat",
                            value = strongest?.let { "${it.rssiDbm}" } ?: "—",
                            subtitle = strongest?.label,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryCell(
                            label = "Terlemah",
                            value = weakest?.let { "${it.rssiDbm}" } ?: "—",
                            subtitle = weakest?.label,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryCell(
                            label = "Rata-rata",
                            value = String.format(Locale.ROOT, "%.0f", average),
                            subtitle = "dBm",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (strongest != null && weakest != null && summarySource.size >= 2) {
                val dropDb = strongest.rssiDbm - weakest.rssiDbm
                val needsBoost = weakest.rssiDbm < -75 || dropDb >= 20
                item {
                    val semantic = LocalSemanticColors.current
                    val accent = if (needsBoost) semantic.moderate else semantic.good
                    LeftAccentStrip(accentColor = accent) {
                        Text(
                            text = if (needsBoost) {
                                "Area '${weakest.label}' Perlu Penguatan Sinyal"
                            } else {
                                "Jangkauan Wi-Fi Cukup Merata"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accent
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = if (needsBoost) {
                                "Selisih sinyal dari '${strongest.label}' (${strongest.rssiDbm} dBm) ke '${weakest.label}' (${weakest.rssiDbm} dBm) mencapai $dropDb dB. Pertimbangkan menggeser router ke tengah atau memasang repeater/mesh di dekat area tersebut."
                            } else {
                                "Selisih titik terkuat dan terlemah hanya $dropDb dB (${weakest.rssiDbm} dBm di '${weakest.label}'). Posisi router saat ini sudah menjangkau area uji dengan baik."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionEyebrow(text = "Titik Tercatat (${filteredPoints.size})")
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = onExportCsv,
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Ekspor CSV", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = { showClearConfirm = true },
                                shape = RoundedCornerShape(8.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Hapus", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FlowRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (uniqueSsids.size > 1) {
                                WalkChip(
                                    label = "Semua SSID",
                                    selected = activeFilter == null,
                                    onClick = { selectedSsidFilter = null }
                                )
                                uniqueSsids.forEach { ssid ->
                                    WalkChip(
                                        label = ssid,
                                        selected = activeFilter == ssid,
                                        onClick = { selectedSsidFilter = ssid }
                                    )
                                }
                            }
                        }
                        WalkChip(
                            label = if (sortMode == WalkSortMode.RSSI) "Urut: Sinyal" else "Urut: Waktu",
                            selected = false,
                            onClick = {
                                sortMode = if (sortMode == WalkSortMode.RSSI) {
                                    WalkSortMode.TIME
                                } else {
                                    WalkSortMode.RSSI
                                }
                            }
                        )
                    }
                }
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column {
                        filteredPoints.forEachIndexed { idx, point ->
                            WalkPointRow(point = point, onRemove = { onRemovePoint(point.id) })
                            if (idx < filteredPoints.lastIndex) {
                                HorizontalDivider(
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant
                                )
                            }
                        }
                    }
                }
            }
        } else {
            item {
                LeftAccentStrip(accentColor = LocalSemanticColors.current.good) {
                    Text(
                        text = "Belum ada titik tercatat",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Contoh alur: catat 'Dekat Router', lalu 'Ruang Tamu', lalu 'Kamar Belakang'. Titik dengan dBm paling rendah adalah area yang perlu repeater atau perpindahan router.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Hapus semua titik walk-test?") },
            text = {
                Text(
                    "Sebanyak ${points.size} titik akan dihapus permanen dan tidak bisa dikembalikan."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirm = false
                        onClear()
                    }
                ) {
                    Text("Hapus Semua")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun WalkChip(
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun SummaryCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start
    ) {
        Text(
            text = label.uppercase(Locale.ROOT),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.monoTabular().copy(fontWeight = FontWeight.Bold)
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WalkPointRow(
    point: WalkTestPoint,
    onRemove: () -> Unit
) {
    val semantic = LocalSemanticColors.current
    val quality = ChannelUtils.rssiToQuality(point.rssiDbm)
    val accent = semantic.colorFor(quality)
    val time = remember(point.timestampMillis) {
        SimpleDateFormat("HH:mm", Locale.ROOT).format(Date(point.timestampMillis))
    }
    val chLabel = if (point.channel > 0) "Ch ${point.channel}" else "Ch —"
    val pingSuffix = point.gatewayPingMs?.let {
        " · ${String.format(Locale.ROOT, "%.1f", it)} ms"
    }.orEmpty()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = point.label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (point.rssiDbm < -75) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = semantic.weakContainer
                    ) {
                        Text(
                            text = "Lemah",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = semantic.weak,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${point.ssid} · ${point.band.label} · $chLabel$pingSuffix · $time",
                style = MaterialTheme.typography.bodySmall.monoTabular(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((ChannelUtils.rssiToPercent(point.rssiDbm) / 100f).coerceIn(0.04f, 1f))
                        .fillMaxHeight()
                        .background(accent)
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = "${point.rssiDbm} dBm",
            style = MaterialTheme.typography.titleSmall.monoTabular().copy(fontWeight = FontWeight.Bold),
            color = accent
        )
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = AirWaveIcons.Trash,
                contentDescription = "Hapus titik ${point.label}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
