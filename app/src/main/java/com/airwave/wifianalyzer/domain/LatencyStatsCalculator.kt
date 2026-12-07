package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.SignalQuality
import kotlin.math.abs
import kotlin.math.roundToInt

object LatencyStatsCalculator {

    fun computeSummary(
        gatewaySamplesMs: List<Double?>,
        internetSamplesMs: List<Double?>,
        dnsTarget: String,
        timestampMillis: Long,
        dnsLookupMs: Double? = null
    ): LatencyProbeResult {
        val gwSuccess = gatewaySamplesMs.filterNotNull()
        val gwAvg = gwSuccess.takeIf { it.isNotEmpty() }?.average()
        val gwJitter = calculateJitter(gwSuccess)
        val gwLoss = lossPercent(gatewaySamplesMs.size, gwSuccess.size)

        val inetSuccess = internetSamplesMs.filterNotNull()
        val inetAvg = inetSuccess.takeIf { it.isNotEmpty() }?.average()
        val inetJitter = calculateJitter(inetSuccess)
        val inetLoss = lossPercent(internetSamplesMs.size, inetSuccess.size)

        val gwUnavailable = gatewaySamplesMs.isEmpty()
        val gwAllFailed = gatewaySamplesMs.isNotEmpty() && gwSuccess.isEmpty()
        val gwBlockedProbes = gwAllFailed && inetAvg != null && inetLoss < 60

        val (status, summary, baseAdvice) = diagnose(
            gwUnavailable = gwUnavailable,
            gwAllFailed = gwAllFailed,
            gwAvg = gwAvg,
            gwLoss = gwLoss,
            inetAvg = inetAvg,
            inetJitter = inetJitter,
            inetLoss = inetLoss
        )

        val detailAdvice = if (
            dnsLookupMs != null &&
            dnsLookupMs > LatencyThresholds.DNS_MODERATE_MAX_MS &&
            inetAvg != null &&
            status != SignalQuality.WEAK
        ) {
            "$baseAdvice Catatan: resolusi DNS agak lambat (${dnsLookupMs.roundToInt()} ms); coba pakai DNS 1.1.1.1 atau 9.9.9.9 di setelan router."
        } else {
            baseAdvice
        }

        return LatencyProbeResult(
            gatewayPingMs = gwAvg,
            gatewayLossPercent = gwLoss,
            internetPingMs = inetAvg,
            internetJitterMs = inetJitter,
            internetLossPercent = inetLoss,
            dnsTarget = dnsTarget,
            status = status,
            summary = summary,
            detailAdvice = detailAdvice,
            timestampMillis = timestampMillis,
            gatewayJitterMs = gwJitter,
            gatewayBlockedProbes = gwBlockedProbes,
            dnsLookupMs = dnsLookupMs
        )
    }

    internal fun calculateJitter(samples: List<Double>): Double? {
        if (samples.size < 2) return if (samples.size == 1) 0.0 else null
        var sumDiff = 0.0
        for (i in 1 until samples.size) {
            sumDiff += abs(samples[i] - samples[i - 1])
        }
        return sumDiff / (samples.size - 1)
    }

    private fun lossPercent(total: Int, success: Int): Int {
        if (total <= 0) return 0
        return (((total - success).toDouble() / total.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
    }

    private fun diagnose(
        gwUnavailable: Boolean,
        gwAllFailed: Boolean,
        gwAvg: Double?,
        gwLoss: Int,
        inetAvg: Double?,
        inetJitter: Double?,
        inetLoss: Int
    ): Triple<SignalQuality, String, String> {
        // Some routers (and guest networks / AP isolation) silently drop ICMP ping and
        // common TCP probe ports. Evaluate internet health honestly without blaming local Wi-Fi.
        if (gwAllFailed) {
            if (inetAvg == null || inetLoss >= 60) {
                return Triple(
                    SignalQuality.WEAK,
                    "Router tidak menjawab uji, dan koneksi internet juga terputus.",
                    "Pastikan HP masih terhubung ke Wi-Fi router ini, lalu coba restart router. Jika internet benar-benar mati, hubungi penyedia internet."
                )
            }
            if (inetLoss >= 40) {
                return Triple(
                    SignalQuality.WEAK,
                    "Router memblokir uji ping, dan koneksi internet banyak kehilangan paket.",
                    "Banyak router memblokir ping sebagai pengamanan. Namun jalur internet luar kehilangan banyak paket—periksa modem atau hubungi ISP."
                )
            }
            if (inetLoss > 0 ||
                inetAvg > LatencyThresholds.INTERNET_MODERATE_MAX_MS ||
                (inetJitter ?: 0.0) > LatencyThresholds.JITTER_MODERATE_MAX_MS
            ) {
                return Triple(
                    SignalQuality.MODERATE,
                    "Router memblokir uji ping, dan internet sedang melambat atau kurang stabil.",
                    "Banyak router memblokir ping sebagai pengamanan. Namun respon internet luar sedang tinggi/tidak rata—kemungkinan jalur ISP sedang padat atau ada unduhan besar."
                )
            }
            if (inetAvg > LatencyThresholds.INTERNET_GOOD_MAX_MS ||
                (inetJitter ?: 0.0) > LatencyThresholds.JITTER_GOOD_MAX_MS
            ) {
                return Triple(
                    SignalQuality.MODERATE,
                    "Router tidak menjawab uji ping, respon internet cukup stabil.",
                    "Banyak router memblokir ping/port tertentu sebagai pengamanan. Internet cukup aman untuk browsing dan streaming."
                )
            }
            return Triple(
                SignalQuality.MODERATE,
                "Router tidak menjawab uji ping, tetapi internet tetap lancar.",
                "Banyak router memblokir ping/port tertentu sebagai pengamanan. Karena akses internet masih jalan, ini kemungkinan bukan masalah sinyal Wi-Fi."
            )
        }

        // 1. Local Wi-Fi to router issue
        if (!gwUnavailable && (gwAvg == null || gwLoss >= 40)) {
            return Triple(
                SignalQuality.WEAK,
                "Koneksi dari HP ke router bermasalah (paket hilang ke router).",
                "Masalah ada di jaringan Wi-Fi lokal Anda, bukan di internet luar. Coba dekati router atau kurangi halangan tembok."
            )
        }
        if (!gwUnavailable && gwAvg != null && (gwAvg > LatencyThresholds.GATEWAY_MODERATE_MAX_MS || gwLoss > 0)) {
            return Triple(
                SignalQuality.MODERATE,
                "Jalur Wi-Fi ke router agak tersendat (ping lokal tinggi/tidak rata).",
                "Sinyal Wi-Fi kemungkinan terkena interferensi Wi-Fi tetangga atau jarak terlalu jauh. Cek tab Channel untuk pindah ke channel yang lebih sepi."
            )
        }

        // 2. Router okay, check internet / ISP
        if (inetAvg == null || inetLoss >= 40) {
            return Triple(
                SignalQuality.WEAK,
                "Wi-Fi ke router aman, tapi koneksi internet putus atau tidak merespons.",
                "Jalur Wi-Fi di ruangan Anda sehat, namun sambungan dari router ke penyedia internet (ISP) sedang bermasalah."
            )
        }

        if (inetLoss > 0 ||
            inetAvg > LatencyThresholds.INTERNET_MODERATE_MAX_MS ||
            (inetJitter ?: 0.0) > LatencyThresholds.JITTER_MODERATE_MAX_MS
        ) {
            return Triple(
                SignalQuality.MODERATE,
                "Wi-Fi ke router lancar, tapi internet sedang melambat atau kurang stabil.",
                "Sinyal Wi-Fi Anda sebenarnya bagus. Keterlambatan berasal dari jalur internet/ISP atau ada perangkat lain yang sedang mengunduh besar."
            )
        }

        if (inetAvg > LatencyThresholds.INTERNET_GOOD_MAX_MS ||
            (inetJitter ?: 0.0) > LatencyThresholds.JITTER_GOOD_MAX_MS
        ) {
            return Triple(
                SignalQuality.MODERATE,
                "Wi-Fi ke router lancar, respon internet cukup stabil.",
                "Masih nyaman untuk browsing dan streaming. Untuk game kompetitif, pastikan tidak ada perangkat lain yang sedang mengunduh penuh."
            )
        }

        // 3. Healthy local & internet
        return Triple(
            SignalQuality.GOOD,
            "Wi-Fi ke router lancar, koneksi internet stabil.",
            "Ping rendah dan jitter kecil. Kondisi ini ideal untuk video call, streaming HD, dan bermain game online tanpa lag."
        )
    }
}
