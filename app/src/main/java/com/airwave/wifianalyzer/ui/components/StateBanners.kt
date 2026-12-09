package com.airwave.wifianalyzer.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airwave.wifianalyzer.ui.theme.LocalSemanticColors

@Composable
fun LocationPermissionCard(
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AirWaveIcons.LocationPin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Izin Lokasi Diperlukan untuk Memindai Wi-Fi",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Sistem Android mewajibkan izin Lokasi agar aplikasi bisa membaca nama SSID dan daftar channel Wi-Fi di sekitar Anda. AirWave bekerja sepenuhnya di perangkat—tidak menyimpan atau mengirim lokasi Anda ke mana pun.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Di Android 13 ke atas, Android juga meminta izin \"Perangkat di sekitar\" untuk membaca Wi-Fi. AirWave menandai izin itu dengan \"tidak dipakai untuk lokasi\".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Berikan Izin Lokasi")
                }
                OutlinedButton(
                    onClick = onOpenAppSettings,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Pengaturan")
                }
            }
        }
    }
}

@Composable
fun PreciseLocationCard(
    onRequestPermission: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, semantic.moderate.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AirWaveIcons.LocationPin,
                    contentDescription = null,
                    tint = semantic.moderate,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Izin Lokasi Masih 'Perkiraan'",
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Android hanya mengizinkan daftar Wi-Fi di sekitar dibaca dengan izin lokasi presisi (Fine), bukan perkiraan (Coarse). Pilih 'Presisi' saat dialog izin muncul, atau ubah lewat Pengaturan aplikasi.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Minta Izin Presisi")
                }
                OutlinedButton(
                    onClick = onOpenAppSettings,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Buka Pengaturan")
                }
            }
        }
    }
}

@Composable
fun LocationServiceOffBanner(
    onOpenLocationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalSemanticColors.current
    LeftAccentStrip(
        accentColor = semantic.moderate,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Lokasi (GPS) Sistem Sedang Mati",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Aktifkan Lokasi agar Android dapat menampilkan daftar Wi-Fi sekitar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            OutlinedButton(
                onClick = onOpenLocationSettings,
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("Aktifkan")
            }
        }
    }
}

@Composable
fun WifiDisabledCard(
    onOpenWifiSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Wi-Fi Belum Aktif / Belum Terhubung",
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Nyalakan Wi-Fi dan sambungkan ke router Anda untuk melihat kekuatan sinyal, kecepatan jalur, dan uji kesehatan koneksi.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))
            OutlinedButton(
                onClick = onOpenWifiSettings,
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("Buka Pengaturan Wi-Fi")
            }
        }
    }
}
