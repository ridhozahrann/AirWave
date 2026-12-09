package com.airwave.wifianalyzer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.AlertDialog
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

@Composable
fun WalkTestScreen(
    state: AirWaveUiState,
    onAddPoint: (String) -> Unit,
    onRemovePoint: (String) -> Unit,
    onClear: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val points = state.walkTestPoints
    var label by rememberSaveable { mutableStateOf("") }
    var showClearConfirm by remember { mutableStateOf(false) }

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
                    text = "Jalan pelan-pelan ke tiap ruangan, beri nama titiknya, lalu tekan Catat. Bandingkan titik terkuat dan terlemah untuk mencari posisi router yang lebih baik.",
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
                        text = "Sambungkan HP ke Wi-Fi terlebih dahulu, lalu kembali ke tab ini untuk mencatat titik walk-test.",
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
                            text = "Saat ini: ${connected.ssid} · ${connected.rssiDbm} dBm",
                            style = MaterialTheme.typography.bodySmall.monoTabular(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = label,
                            onValueChange = { label = it.take(32) },
                            label = { Text("Nama titik (mis. Kamar Utama)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                onAddPoint(label)
                                label = ""
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Catat Titik")
                        }
                    }
                }
            }
        }

        // Export / clear stay reachable without a live connection so recorded
        // points can still be saved or deleted while Wi-Fi is off.
        if (points.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportCsv,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Ekspor CSV")
                    }
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Hapus Semua")
                    }
                }
            }
        }

        if (points.isNotEmpty()) {
            val strongest = points.maxByOrNull { it.rssiDbm }
            val weakest = points.minByOrNull { it.rssiDbm }
            val average = points.map { it.rssiDbm }.average()
            // PRD B.1 asks to compare signal *and* ping per point; older points
            // recorded without a fresh latency test simply have no ping.
            val pingEntries = points.mapNotNull { point ->
                point.gatewayPingMs?.let { point.label to it }
            }
            val bestPing = pingEntries.minByOrNull { it.second }
            val worstPing = pingEntries.maxByOrNull { it.second }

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
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SummaryCell("Titik", points.size.toString())
                        SummaryCell(
                            "Terkuat",
                            strongest?.let { "${it.rssiDbm}" } ?: "—",
                            subtitle = strongest?.label
                        )
                        SummaryCell(
                            "Terlemah",
                            weakest?.let { "${it.rssiDbm}" } ?: "—",
                            subtitle = weakest?.label
                        )
                        SummaryCell(
                            "Rata-rata",
                            String.format(Locale.ROOT, "%.0f", average),
                            subtitle = "dBm"
                        )
                    }

                    if (bestPing != null && worstPing != null) {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "PING TERBAIK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${String.format(Locale.ROOT, "%.0f", bestPing.second)} ms · ${bestPing.first}",
                                    style = MaterialTheme.typography.bodySmall.monoTabular(),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "PING TERBURUK",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${String.format(Locale.ROOT, "%.0f", worstPing.second)} ms · ${worstPing.first}",
                                    style = MaterialTheme.typography.bodySmall.monoTabular(),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionEyebrow(text = "Titik Tercatat (${points.size})")
            }

            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column {
                        points.sortedByDescending { it.rssiDbm }.forEachIndexed { idx, point ->
                            WalkPointRow(point = point, onRemove = { onRemovePoint(point.id) })
                            if (idx < points.lastIndex) {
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
                        text = "Contoh alur: catat 'Dekat Router', lalu 'Kamar Tengah', lalu 'Kamar Belakang'. Titik dengan dBm paling rendah adalah area yang perlu repeater atau perpindahan router.",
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
private fun SummaryCell(
    label: String,
    value: String,
    subtitle: String? = null
) {
    Column(horizontalAlignment = Alignment.Start) {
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = point.label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = point.gatewayPingMs?.let { ping ->
                    "${point.ssid} · Ch ${point.channel} · $time · " +
                        "${String.format(Locale.ROOT, "%.0f", ping)} ms"
                } ?: "${point.ssid} · Ch ${point.channel} · $time",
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
