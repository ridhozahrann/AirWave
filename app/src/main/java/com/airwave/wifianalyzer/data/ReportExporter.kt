package com.airwave.wifianalyzer.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.airwave.wifianalyzer.domain.OuiLookup
import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.ScanHistoryEntry
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.SpeedTestResult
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
        walkTestPoints: List<WalkTestPoint>,
        latencyResult: LatencyProbeResult? = null,
        speedTestResult: SpeedTestResult? = null,
        scanHistory: List<ScanHistoryEntry> = emptyList()
    ): Uri {
        val now = System.currentTimeMillis()
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date(now))
        val readableTime = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date(now))
        // UTF-8 BOM so Excel on Windows detects the encoding and renders
        // Indonesian characters correctly.
        val builder = StringBuilder("\uFEFF")

        fun row(vararg cells: Any?) {
            builder.append(
                cells.joinToString(",") { cell ->
                    when (cell) {
                        null -> ""
                        is Number, is Boolean -> cell.toString()
                        else -> escapeCell(cell.toString())
                    }
                }
            )
            builder.append("\r\n")
        }

        row("AirWave Wi-Fi Report")
        row("Generated", readableTime)
        row("App version", appVersion)
        row()

        row("CONNECTED NETWORK")
        row("SSID", "BSSID", "RSSI (dBm)", "Band", "Channel", "Width (MHz)", "Link speed (Mbps)", "Standard", "Security", "Gateway", "IP")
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
                connected.wifiStandard.orEmpty(),
                connected.securityType,
                connected.gatewayIp.orEmpty(),
                connected.ipAddress.orEmpty()
            )
        }
        row()

        if (latencyResult != null) {
            row("CONNECTION HEALTH TEST")
            row("Target", "Gateway ping (ms)", "Gateway jitter (ms)", "Gateway loss", "Internet ping (ms)", "Internet jitter (ms)", "Internet loss (%)", "DNS lookup (ms)", "Summary")
            row(
                latencyResult.dnsTarget,
                latencyResult.gatewayPingMs?.let { String.format(Locale.ROOT, "%.1f", it) }
                    ?: if (latencyResult.gatewayBlockedProbes) "Blocked/Inconclusive" else "Failed",
                latencyResult.gatewayJitterMs?.let { String.format(Locale.ROOT, "%.1f", it) }.orEmpty(),
                if (latencyResult.gatewayBlockedProbes) "Blocked" else "${latencyResult.gatewayLossPercent}%",
                latencyResult.internetPingMs?.let { String.format(Locale.ROOT, "%.1f", it) } ?: "Failed",
                latencyResult.internetJitterMs?.let { String.format(Locale.ROOT, "%.1f", it) }.orEmpty(),
                latencyResult.internetLossPercent,
                latencyResult.dnsLookupMs?.let { String.format(Locale.ROOT, "%.1f", it) }.orEmpty(),
                latencyResult.summary
            )
            row()
        }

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

        if (speedTestResult != null) {
            row("SPEED TEST")
            row("Download (Mbps)", "Upload (Mbps)", "Latency to resolver (ms)")
            row(
                String.format(Locale.ROOT, "%.1f", speedTestResult.downloadMbps),
                String.format(Locale.ROOT, "%.1f", speedTestResult.uploadMbps),
                speedTestResult.latencyMs?.let { String.format(Locale.ROOT, "%.1f", it) }
                    ?: "Tidak terukur"
            )
            row()
        }

        if (scanHistory.isNotEmpty()) {
            row("SCAN HISTORY")
            row("Scanned at", "Access points", "Connected SSID", "RSSI (dBm)", "Channel")
            val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
            scanHistory.forEach { entry ->
                row(
                    timeFormat.format(Date(entry.timestampMillis)),
                    entry.apCount,
                    entry.connectedSsid.orEmpty(),
                    entry.connectedRssiDbm ?: "",
                    entry.connectedChannel ?: ""
                )
            }
            row()
        }

        row("SCANNED NETWORKS (ALL BANDS)")
        row("Band", "SSID", "BSSID", "Vendor hint", "RSSI (dBm)", "Channel", "Width (MHz)", "Security", "Connected")
        val allApsSorted = scanResults.sortedWith(
            compareBy<ScannedWifiAp> { it.band.ordinal }
                .thenByDescending { it.rssiDbm }
        )
        allApsSorted.forEach { ap ->
            row(
                ap.band.label,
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
        row("Total scan results", allApsSorted.size)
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
        pruneOldExports(dir, keepCount = 4)
        val file = File(dir, "AirWave-report-$stamp.csv")
        file.writeText(builder.toString(), Charsets.UTF_8)

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    private fun pruneOldExports(dir: File, keepCount: Int) {
        val existing = dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".csv", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        existing.drop(keepCount).forEach { runCatching { it.delete() } }
    }

    /**
     * Neutralises spreadsheet formula injection. SSIDs and BSSIDs are attacker
     * controlled, so a value such as `=HYPERLINK(...)` (even with leading spaces)
     * must never be interpreted as a formula when the report is opened in Excel or Google Sheets.
     *
     * Numeric cells are written without this guard by [exportCsv], so negative
     * dBm values stay numeric.
     */
    internal fun escapeCell(value: String): String {
        val trimmedStart = value.trimStart()
        val needsGuard = (value.isNotEmpty() && value[0] in FORMULA_PREFIXES) ||
            (trimmedStart.isNotEmpty() && trimmedStart[0] in FORMULA_PREFIXES)
        val neutralized = if (needsGuard) "'$value" else value
        val needsQuotes = neutralized.contains(',') || neutralized.contains('"') ||
            neutralized.contains('\n') || neutralized.contains('\r')
        val escaped = neutralized.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    private val FORMULA_PREFIXES = charArrayOf('=', '+', '-', '@', '\t', '\r')
}
