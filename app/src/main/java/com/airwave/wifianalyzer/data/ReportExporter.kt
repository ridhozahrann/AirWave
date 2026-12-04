package com.airwave.wifianalyzer.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.airwave.wifianalyzer.domain.OuiLookup
import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.WalkTestPoint
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {

    fun exportCsv(
        context: Context,
        appVersion: String,
        connected: ConnectedWifiInfo?,
        scanResults: List<ScannedWifiAp>,
        analysis: ChannelAnalysisResult,
        walkTestPoints: List<WalkTestPoint>
    ): Uri {
        val now = System.currentTimeMillis()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date(now))
        val readableTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date(now))
        val builder = StringBuilder()

        fun row(vararg cells: Any?) {
            builder.append(cells.joinToString(",") { escape(it?.toString().orEmpty()) })
            builder.append("\r\n")
        }

        row("AirWave Wi-Fi Report")
        row("Generated", readableTime)
        row("App version", appVersion)
        row()

        row("CONNECTED NETWORK")
        row("SSID", "BSSID", "RSSI (dBm)", "Band", "Channel", "Width (MHz)", "Link speed (Mbps)", "Security", "Gateway", "IP")
        if (connected == null) {
            row("Tidak terhubung ke Wi-Fi")
        } else {
            row(
                connected.ssid,
                connected.bssid.orEmpty(),
                connected.rssiDbm,
                connected.band.label,
                connected.channel,
                connected.channelWidthMhz ?: "",
                connected.linkSpeedMbps,
                connected.securityType,
                connected.gatewayIp.orEmpty(),
                connected.ipAddress.orEmpty()
            )
        }
        row()

        row("CHANNEL ANALYSIS")
        row("Band", analysis.band.label)
        row("Recommended channel", analysis.recommendedChannel ?: "Belum ada data")
        row("Reason", analysis.recommendationReason)
        row("Channel", "Congestion score", "Overlapping APs", "Direct APs", "DFS", "Recommended")
        analysis.scores.forEach { score ->
            row(
                score.channel,
                score.congestionScore,
                score.overlappingApCount,
                score.directApCount,
                if (score.isDfs) "yes" else "no",
                if (score.isRecommended) "yes" else "no"
            )
        }
        row()

        row("SCANNED NETWORKS (${analysis.band.label})")
        row("SSID", "BSSID", "Vendor hint", "RSSI (dBm)", "Channel", "Width (MHz)", "Security", "Connected")
        analysis.networksInBand.forEach { ap ->
            row(
                ap.ssid,
                ap.bssid,
                OuiLookup.vendorFor(ap.bssid).orEmpty(),
                ap.rssiDbm,
                ap.channel,
                ap.channelWidthMhz,
                ap.securityType,
                if (ap.isConnected) "yes" else "no"
            )
        }
        row("Total scan results", scanResults.size)
        row()

        row("WALK-TEST POINTS")
        row("Label", "SSID", "RSSI (dBm)", "Band", "Channel", "Gateway ping (ms)", "Recorded at")
        walkTestPoints.forEach { point ->
            row(
                point.label,
                point.ssid,
                point.rssiDbm,
                point.band.label,
                point.channel,
                point.gatewayPingMs?.let { String.format(Locale.ROOT, "%.1f", it) }.orEmpty(),
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
                    .format(Date(point.timestampMillis))
            )
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "AirWave-report-$stamp.csv")
        file.writeText(builder.toString(), Charsets.UTF_8)

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    private fun escape(value: String): String {
        val needsQuotes = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }
}
