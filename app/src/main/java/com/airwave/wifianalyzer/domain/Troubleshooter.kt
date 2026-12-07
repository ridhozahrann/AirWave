package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.CongestionLevel
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.domain.model.UnifiedDiagnosis
import com.airwave.wifianalyzer.domain.model.WalkTestPoint
import com.airwave.wifianalyzer.domain.model.WifiBand
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Synthesizes signal telemetry, channel congestion, roaming opportunity,
 * and latency probe metrics into a single actionable diagnosis and shareable summary.
 */
object Troubleshooter {

    fun diagnose(
        connected: ConnectedWifiInfo?,
        analysis: ChannelAnalysisResult,
        latencyResult: LatencyProbeResult?
    ): UnifiedDiagnosis? {
        if (connected == null) return null

        val quality = ChannelUtils.rssiToQuality(connected.rssiDbm)
        val currentScore = analysis.scores.firstOrNull { it.channel == connected.channel }
        val recommendedChannel = analysis.recommendedChannel
        val isWide24 = connected.band == WifiBand.BAND_24_GHZ && (connected.channelWidthMhz ?: 20) >= 40
        val roaming = analysis.roamingSuggestion

        // 1. Captive portal / offline Wi-Fi
        if (connected.hasCaptivePortal) {
            return UnifiedDiagnosis(
                overallStatus = SignalQuality.MODERATE,
                headline = "Perlu Login Portal Wi-Fi",
                rootCause = "HP tersambung ke Wi-Fi, tetapi jaringan meminta login atau persetujuan di halaman portal sebelum internet bisa dipakai.",
                prioritySteps = listOf(
                    "Buka browser lalu selesaikan login pada halaman portal Wi-Fi.",
                    "Jika halaman login tidak muncul otomatis, ketuk notifikasi sistem 'Masuk ke jaringan Wi-Fi'."
                )
            )
        }

        if (connected.hasValidatedInternet == false && latencyResult == null) {
            return UnifiedDiagnosis(
                overallStatus = SignalQuality.WEAK,
                headline = "Wi-Fi Tersambung Tanpa Akses Internet",
                rootCause = "Android mendeteksi Wi-Fi ini belum bisa menjangkau internet luar.",
                prioritySteps = listOf(
                    "Tekan 'Tes Koneksi' di bawah untuk memastikan apakah masalahnya di Wi-Fi lokal atau ISP.",
                    "Cek kabel fiber/modem ISP atau coba restart router Anda."
                )
            )
        }

        // 2. Latency test found an explicit failure
        if (latencyResult != null) {
            val gwQuality = LatencyThresholds.gatewayPingQuality(latencyResult.gatewayPingMs, latencyResult.internetPingMs)
            val inetQuality = LatencyThresholds.internetPingQuality(latencyResult.internetPingMs)
            val jitterQuality = LatencyThresholds.jitterQuality(latencyResult.internetJitterMs)
            val lossQuality = LatencyThresholds.packetLossQuality(latencyResult)

            if (!latencyResult.gatewayBlockedProbes &&
                (latencyResult.gatewayPingMs == null || latencyResult.gatewayLossPercent >= 40 || gwQuality == SignalQuality.WEAK)
            ) {
                val steps = buildList {
                    add("Jalur antara HP dan router lambat/putus—dekatkan posisi ke router atau kurangi halangan tembok.")
                    if (recommendedChannel != null && recommendedChannel != connected.channel) {
                        add("Pindahkan router ke Channel $recommendedChannel di tab Channel untuk mengurangi interferensi.")
                    }
                    if (roaming != null) {
                        add("Matikan lalu nyalakan Wi-Fi HP agar berpindah ke titik akses ${roaming.betterBand.label} (${roaming.betterRssiDbm} dBm).")
                    }
                }
                return UnifiedDiagnosis(
                    overallStatus = SignalQuality.WEAK,
                    headline = "Masalah Utama di Sinyal Wi-Fi Lokal",
                    rootCause = "Ping/paket ke router lokal bermasalah sebelum data sempat keluar ke internet.",
                    prioritySteps = steps
                )
            }

            if (latencyResult.internetPingMs == null || latencyResult.internetLossPercent >= 40) {
                return UnifiedDiagnosis(
                    overallStatus = SignalQuality.WEAK,
                    headline = "Masalah Utama di Koneksi ISP / Internet",
                    rootCause = "Koneksi dari HP ke router aman, tetapi sambungan dari router ke internet luar terputus.",
                    prioritySteps = listOf(
                        "Periksa lampu indikator internet/LOS di modem ISP Anda.",
                        "Restart modem/router selama 30 detik lalu jalankan tes ulang.",
                        "Jika tetap putus, hubungi CS penyedia internet (ISP)."
                    )
                )
            }

            if (inetQuality == SignalQuality.WEAK || jitterQuality == SignalQuality.WEAK || lossQuality == SignalQuality.WEAK) {
                val steps = mutableListOf(
                    "Koneksi dari HP ke router sehat, namun jalur internet luar sedang lambat atau berfluktuasi.",
                    "Cek apakah ada perangkat lain yang sedang mengunduh besar, backup cloud, atau update game."
                )
                if (latencyResult.dnsLookupMs != null && latencyResult.dnsLookupMs > LatencyThresholds.DNS_MODERATE_MAX_MS) {
                    steps += "Resolusi DNS lambat (${latencyResult.dnsLookupMs.roundToInt()} ms); coba ubah DNS router ke 1.1.1.1 atau 8.8.8.8."
                }
                return UnifiedDiagnosis(
                    overallStatus = SignalQuality.MODERATE,
                    headline = "Internet ISP Sedang Padat / Tidak Stabil",
                    rootCause = "Ping internet (${latencyResult.internetPingMs.roundToInt()} ms) atau jitter tinggi berasal dari jalur luar/ISP.",
                    prioritySteps = steps
                )
            }
        }

        // 3. Sticky-AP / Roaming issue
        if (roaming != null) {
            return UnifiedDiagnosis(
                overallStatus = SignalQuality.MODERATE,
                headline = "HP Masih Menempel di Titik Akses Lemah",
                rootCause = "HP bertahan di ${roaming.currentRssiDbm} dBm padahal tersedia titik ${roaming.betterBand.label} yang ${roaming.gainDb} dB lebih kuat (${roaming.betterRssiDbm} dBm).",
                prioritySteps = listOf(
                    "Matikan lalu nyalakan Wi-Fi di HP untuk memaksa pindah ke AP yang lebih dekat.",
                    "Jika memakai mesh Wi-Fi, aktifkan 802.11k/v roaming di pengaturan router."
                )
            )
        }

        // 4. Weak local signal
        if (quality == SignalQuality.WEAK) {
            val steps = mutableListOf(
                "Geser mendekat ke router atau pindahkan router ke area terbuka yang lebih tinggi.",
                "Jika berada di pita ${connected.band.label} dan terhalang tembok tebal, coba sambungkan ke Wi-Fi 2.4 GHz."
            )
            if (isWide24) {
                steps += "Ubah lebar jalur 2.4 GHz dari 40 MHz ke 20 MHz agar jangkauan dan kestabilan membaik."
            }
            return UnifiedDiagnosis(
                overallStatus = SignalQuality.WEAK,
                headline = "Sinyal Wi-Fi Lemah (${connected.rssiDbm} dBm)",
                rootCause = "Jarak terlalu jauh atau terhalang tembok tebal sehingga kecepatan turun drastis.",
                prioritySteps = steps
            )
        }

        // 5. Severe channel congestion or 40 MHz on 2.4 GHz
        if (isWide24 || (currentScore != null && currentScore.level == CongestionLevel.CROWDED)) {
            val steps = mutableListOf<String>()
            if (recommendedChannel != null && recommendedChannel != connected.channel) {
                steps += "Ganti channel router dari Ch ${connected.channel} ke Ch $recommendedChannel (buka Admin Router)."
            }
            if (isWide24) {
                steps += "Turunkan lebar jalur 2.4 GHz dari ${connected.channelWidthMhz} MHz ke 20 MHz."
            }
            if (connected.band == WifiBand.BAND_24_GHZ) {
                steps += "Jika router mendukung dual-band, gunakan pita 5 GHz saat berada di dekat router."
            }
            return UnifiedDiagnosis(
                overallStatus = SignalQuality.MODERATE,
                headline = "Jalur Udara Wi-Fi Sedang Ramai",
                rootCause = buildString {
                    if (currentScore != null) {
                        append("Channel ${connected.channel} mengalami kepadatan ${currentScore.congestionScore}% (${currentScore.overlappingApCount} jaringan beririsan).")
                    } else {
                        append("Lebar jalur 40 MHz di 2.4 GHz rentan tabrakan dengan Wi-Fi tetangga.")
                    }
                },
                prioritySteps = steps.ifEmpty {
                    listOf("Pantau kepadatan di tab Channel dan pilih channel paling sepi.")
                }
            )
        }

        // 6. Slow DNS even when latency/signal are otherwise good
        val dnsMs = latencyResult?.dnsLookupMs
        if (dnsMs != null && dnsMs > LatencyThresholds.DNS_MODERATE_MAX_MS) {
            return UnifiedDiagnosis(
                overallStatus = SignalQuality.MODERATE,
                headline = "Resolusi DNS Terasa Lambat (${dnsMs.roundToInt()} ms)",
                rootCause = "Sinyal Wi-Fi dan ping bagus, namun pencarian alamat situs (DNS) memakan waktu lama.",
                prioritySteps = listOf(
                    "Ganti DNS di router atau DNS Pribadi Android ke 1.1.1.1 atau 8.8.8.8."
                )
            )
        }

        // 7. Everything looks healthy
        val steps = mutableListOf<String>()
        if (quality == SignalQuality.MODERATE) {
            steps += "Sinyal cukup baik (${connected.rssiDbm} dBm). Mendekat sedikit ke router akan meningkatkan kecepatan maksimal."
        }
        if (latencyResult == null) {
            steps += "Jalankan 'Tes Koneksi' bila ingin memverifikasi ping router, ping internet, dan DNS."
        } else {
            steps += "Semua metrik sinyal, channel, dan latensi dalam kondisi sehat."
        }
        return UnifiedDiagnosis(
            overallStatus = if (quality == SignalQuality.GOOD && latencyResult?.status != SignalQuality.MODERATE) {
                SignalQuality.GOOD
            } else {
                SignalQuality.MODERATE
            },
            headline = if (quality == SignalQuality.GOOD) {
                "Koneksi Wi-Fi dalam Kondisi Prima"
            } else {
                "Koneksi Cukup Baik & Layak Pakai"
            },
            rootCause = "Tidak ditemukan gangguan berat pada sinyal, channel, maupun latensi yang terukur.",
            prioritySteps = steps
        )
    }

    fun formatShareableText(
        appVersion: String,
        connected: ConnectedWifiInfo?,
        analysis: ChannelAnalysisResult,
        latencyResult: LatencyProbeResult?,
        walkTestPoints: List<WalkTestPoint>
    ): String = buildString {
        appendLine("*Laporan Diagnostik AirWave v$appVersion*")
        appendLine()
        if (connected == null) {
            appendLine("Status: Tidak terhubung ke Wi-Fi")
        } else {
            val quality = PlainLanguageAdvisor.signalQualityLabel(ChannelUtils.rssiToQuality(connected.rssiDbm))
            val chText = if (connected.channel > 0) "Ch ${connected.channel}" else "Ch -"
            val widthText = connected.channelWidthMhz?.let { "${it} MHz" } ?: "-"
            appendLine("Wi-Fi: ${connected.ssid} (${connected.band.label}, $chText, $widthText)")
            append("Sinyal: ${connected.rssiDbm} dBm ($quality)")
            if (connected.linkSpeedMbps > 0) append(" · Link ${connected.linkSpeedMbps} Mbps")
            if (!connected.wifiStandard.isNullOrBlank()) append(" · ${connected.wifiStandard}")
            appendLine()
            appendLine("Keamanan: ${connected.securityType} · Router: ${connected.gatewayIp ?: "-"}")
            if (connected.hasCaptivePortal) {
                appendLine("Catatan: Jaringan meminta login Captive Portal")
            }
        }

        val rec = analysis.recommendedChannel
        if (rec != null) {
            val currentScore = connected?.let { c ->
                analysis.scores.firstOrNull { it.channel == c.channel }
            }
            appendLine()
            append("Analisis Channel (${analysis.band.label}): ")
            if (currentScore != null) {
                append("Ch ${currentScore.channel} padat ${currentScore.congestionScore}%, ")
            }
            appendLine("Rekomendasi Ch $rec")
        }

        if (latencyResult != null) {
            appendLine()
            val gwPing = latencyResult.gatewayPingMs?.let { String.format(Locale.ROOT, "%.1f ms", it) }
                ?: if (latencyResult.gatewayBlockedProbes) "Diblokir router" else "Gagal"
            val inetPing = latencyResult.internetPingMs?.let { String.format(Locale.ROOT, "%.0f ms", it) } ?: "Gagal"
            val jitter = latencyResult.internetJitterMs?.let { String.format(Locale.ROOT, "%.1f ms", it) } ?: "-"
            val loss = LatencyThresholds.effectivePacketLoss(latencyResult)
            appendLine("Tes Koneksi (${latencyResult.dnsTarget}):")
            appendLine("- Ping Router: $gwPing | Ping Internet: $inetPing")
            appendLine("- Jitter: $jitter | Packet Loss: $loss%")
            latencyResult.dnsLookupMs?.let {
                appendLine("- DNS Lookup: ${String.format(Locale.ROOT, "%.0f ms", it)}")
            }
            appendLine("Kesimpulan: ${latencyResult.summary}")
        }

        if (walkTestPoints.isNotEmpty()) {
            val strongest = walkTestPoints.maxByOrNull { it.rssiDbm }
            val weakest = walkTestPoints.minByOrNull { it.rssiDbm }
            appendLine()
            appendLine("Walk-Test (${walkTestPoints.size} titik):")
            if (strongest != null && weakest != null) {
                appendLine("- Terkuat: ${strongest.label} (${strongest.rssiDbm} dBm)")
                appendLine("- Terlemah: ${weakest.label} (${weakest.rssiDbm} dBm)")
            }
        }

        diagnose(connected, analysis, latencyResult)?.let { diag ->
            appendLine()
            appendLine("Diagnosis: ${diag.headline}")
            diag.prioritySteps.firstOrNull()?.let { firstStep ->
                appendLine("Saran #1: $firstStep")
            }
        }
    }.trim()
}
