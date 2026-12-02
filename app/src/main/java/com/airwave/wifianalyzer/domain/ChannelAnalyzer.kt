package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.ChannelScore
import com.airwave.wifianalyzer.domain.model.ConfigWarning
import com.airwave.wifianalyzer.domain.model.CongestionLevel
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.domain.model.WifiBand
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

object ChannelAnalyzer {

    private val channels24Ghz = (1..13).toList()
    private val preferredNonOverlapping24Ghz = listOf(1, 6, 11)
    private val standardNonDfs5Ghz = listOf(36, 40, 44, 48, 149, 153, 157, 161, 165)

    fun analyze(
        networks: List<ScannedWifiAp>,
        band: WifiBand,
        connected: ConnectedWifiInfo?
    ): ChannelAnalysisResult {
        val networksInBand = networks
            .filter { it.band == band && it.channel > 0 }
            .sortedByDescending { it.rssiDbm }

        val connectedBssid = connected?.bssid?.lowercase()
        val interferingNetworks = networksInBand.filter { ap ->
            connectedBssid == null || ap.bssid.lowercase() != connectedBssid
        }

        return when (band) {
            WifiBand.BAND_24_GHZ -> analyze24Ghz(networksInBand, interferingNetworks, connected)
            WifiBand.BAND_5_GHZ -> analyze5Ghz(networksInBand, interferingNetworks, connected)
            else -> ChannelAnalysisResult(
                band = band,
                scores = emptyList(),
                recommendedChannel = null,
                recommendationTitle = "Pita ${band.label} belum didukung penuh",
                recommendationReason = "Analisis channel difokuskan pada pita 2.4 GHz dan 5 GHz yang paling umum digunakan router rumah.",
                warnings = emptyList(),
                networksInBand = networksInBand
            )
        }
    }

    private fun analyze24Ghz(
        networksInBand: List<ScannedWifiAp>,
        interferingNetworks: List<ScannedWifiAp>,
        connected: ConnectedWifiInfo?
    ): ChannelAnalysisResult {
        val rawScores = channels24Ghz.map { targetChannel ->
            var load = 0.0
            var overlappingCount = 0
            var directCount = 0

            for (ap in interferingNetworks) {
                val factor = overlapFactor24Ghz(
                    targetChannel = targetChannel,
                    apChannel = ap.channel,
                    apWidthMhz = ap.channelWidthMhz
                )
                if (factor > 0.0) {
                    overlappingCount++
                    if (ap.channel == targetChannel) {
                        directCount++
                    }
                    load += rssiWeight(ap.rssiDbm) * factor
                }
            }

            val normalizedScore = (load * 42.0).roundToInt().coerceIn(0, 100)
            Triple(targetChannel, normalizedScore, Pair(overlappingCount, directCount))
        }

        val candidatePool = rawScores.filter { it.first in preferredNonOverlapping24Ghz }
        val connectedInBand = connected?.takeIf { it.band == WifiBand.BAND_24_GHZ }
        val bestCandidate = candidatePool.minWithOrNull(
            compareBy<Triple<Int, Int, Pair<Int, Int>>> { it.second }
                .thenBy { it.third.first }
                .thenByDescending { it.first == connectedInBand?.channel }
                .thenBy { it.first }
        )
        val recommendedChannel = bestCandidate?.first ?: 1

        val scores = rawScores.map { (channel, score, counts) ->
            ChannelScore(
                channel = channel,
                congestionScore = score,
                level = congestionLevel(score),
                overlappingApCount = counts.first,
                directApCount = counts.second,
                isRecommended = channel == recommendedChannel,
                isDfs = false
            )
        }

        val bestScoreObj = scores.first { it.channel == recommendedChannel }
        val neighborTotal = interferingNetworks.size
        val recommendationTitle = "Saran Terbaik: Gunakan Channel $recommendedChannel"
        val recommendationReason = build24GhzReason(
            recommendedChannel = recommendedChannel,
            bestScore = bestScoreObj,
            neighborTotal = neighborTotal,
            connectedInBand = connectedInBand
        )

        val warnings = buildWarnings(
            band = WifiBand.BAND_24_GHZ,
            scores = scores,
            recommendedChannel = recommendedChannel,
            connected = connectedInBand
        )

        return ChannelAnalysisResult(
            band = WifiBand.BAND_24_GHZ,
            scores = scores,
            recommendedChannel = recommendedChannel,
            recommendationTitle = recommendationTitle,
            recommendationReason = recommendationReason,
            warnings = warnings,
            networksInBand = networksInBand
        )
    }

    private fun analyze5Ghz(
        networksInBand: List<ScannedWifiAp>,
        interferingNetworks: List<ScannedWifiAp>,
        connected: ConnectedWifiInfo?
    ): ChannelAnalysisResult {
        val detectedChannels = networksInBand.map { it.channel }.distinct()
        val connectedInBand = connected?.takeIf { it.band == WifiBand.BAND_5_GHZ }
        val channelList = (standardNonDfs5Ghz + detectedChannels + listOfNotNull(connectedInBand?.channel))
            .filter { it > 0 }
            .distinct()
            .sorted()

        val rawScores = channelList.map { targetChannel ->
            var load = 0.0
            var overlappingCount = 0
            var directCount = 0

            for (ap in interferingNetworks) {
                val factor = overlapFactor5Ghz(
                    targetChannel = targetChannel,
                    apChannel = ap.channel,
                    apWidthMhz = ap.channelWidthMhz
                )
                if (factor > 0.0) {
                    overlappingCount++
                    if (ap.channel == targetChannel) {
                        directCount++
                    }
                    load += rssiWeight(ap.rssiDbm) * factor
                }
            }

            val normalizedScore = (load * 45.0).roundToInt().coerceIn(0, 100)
            Triple(targetChannel, normalizedScore, Pair(overlappingCount, directCount))
        }

        val nonDfsPool = rawScores.filter { !ChannelUtils.isDfs5GhzChannel(it.first) }
        val pool = nonDfsPool.ifEmpty { rawScores }
        val bestCandidate = pool.minWithOrNull(
            compareBy<Triple<Int, Int, Pair<Int, Int>>> { it.second }
                .thenBy { it.third.first }
                .thenByDescending { it.first == connectedInBand?.channel }
                .thenBy { it.first }
        )
        val recommendedChannel = bestCandidate?.first

        val scores = rawScores.map { (channel, score, counts) ->
            ChannelScore(
                channel = channel,
                congestionScore = score,
                level = congestionLevel(score),
                overlappingApCount = counts.first,
                directApCount = counts.second,
                isRecommended = channel == recommendedChannel,
                isDfs = ChannelUtils.isDfs5GhzChannel(channel)
            )
        }

        val bestScoreObj = scores.firstOrNull { it.channel == recommendedChannel }
        val recommendationTitle = if (recommendedChannel != null) {
            "Saran Terbaik: Gunakan Channel $recommendedChannel"
        } else {
            "Belum ada data channel 5 GHz"
        }
        val recommendationReason = when {
            recommendedChannel == null || bestScoreObj == null ->
                "Pindai ulang jaringan untuk melihat kepadatan 5 GHz di sekitar Anda."
            interferingNetworks.isEmpty() ->
                "Tidak ada Wi-Fi 5 GHz tetangga yang terdeteksi. Channel $recommendedChannel (non-DFS) sangat lega."
            connectedInBand?.channel == recommendedChannel ->
                "Wi-Fi Anda sudah di Channel $recommendedChannel yang paling sepi (${bestScoreObj.overlappingApCount} jaringan tumpang tindih dari ${interferingNetworks.size} AP 5 GHz sekitar)."
            else ->
                "Channel $recommendedChannel paling sedikit bertabrakan dengan ${interferingNetworks.size} Wi-Fi 5 GHz di sekitar Anda dan aman tanpa batasan radar DFS."
        }

        val warnings = buildWarnings(
            band = WifiBand.BAND_5_GHZ,
            scores = scores,
            recommendedChannel = recommendedChannel,
            connected = connectedInBand
        )

        return ChannelAnalysisResult(
            band = WifiBand.BAND_5_GHZ,
            scores = scores,
            recommendedChannel = recommendedChannel,
            recommendationTitle = recommendationTitle,
            recommendationReason = recommendationReason,
            warnings = warnings,
            networksInBand = networksInBand
        )
    }

    private fun build24GhzReason(
        recommendedChannel: Int,
        bestScore: ChannelScore,
        neighborTotal: Int,
        connectedInBand: ConnectedWifiInfo?
    ): String {
        if (neighborTotal == 0) {
            return "Belum ada Wi-Fi 2.4 GHz tetangga yang terdeteksi. Channel $recommendedChannel aman digunakan."
        }
        if (connectedInBand?.channel == recommendedChannel) {
            return "Wi-Fi Anda sudah di Channel $recommendedChannel yang paling optimal (${bestScore.overlappingApCount} jaringan bertabrakan dari $neighborTotal Wi-Fi sekitar)."
        }
        return if (bestScore.overlappingApCount == 0) {
            "Bebas tabrakan langsung dari $neighborTotal Wi-Fi 2.4 GHz di sekitar Anda."
        } else {
            "Paling sedikit bertabrakan (${bestScore.overlappingApCount} jaringan beririsan dari $neighborTotal Wi-Fi di sekitar Anda)."
        }
    }

    private fun buildWarnings(
        band: WifiBand,
        scores: List<ChannelScore>,
        recommendedChannel: Int?,
        connected: ConnectedWifiInfo?
    ): List<ConfigWarning> {
        if (connected == null) return emptyList()
        val warnings = mutableListOf<ConfigWarning>()

        if (band == WifiBand.BAND_24_GHZ && (connected.channelWidthMhz ?: 20) >= 40) {
            warnings += ConfigWarning(
                title = "Lebar Jalur 40 MHz di 2.4 GHz Terdeteksi",
                message = "Router Anda memakai lebar jalur ${connected.channelWidthMhz} MHz di 2.4 GHz. Ini rawan tabrakan dengan Wi-Fi tetangga—disarankan ubah ke 20 MHz di setelan router.",
                severity = SignalQuality.MODERATE
            )
        }

        val currentScore = scores.firstOrNull { it.channel == connected.channel }
        val recScore = scores.firstOrNull { it.channel == recommendedChannel }
        if (currentScore != null && recScore != null &&
            currentScore.channel != recScore.channel &&
            currentScore.level == CongestionLevel.CROWDED &&
            (currentScore.congestionScore - recScore.congestionScore) >= 20
        ) {
            warnings += ConfigWarning(
                title = "Channel ${currentScore.channel} Sedang Padat",
                message = "Terdapat ${currentScore.overlappingApCount} jaringan yang bertabrakan di sekitar Channel ${currentScore.channel}. Mengganti ke Channel ${recScore.channel} dapat mengurangi gangguan.",
                severity = SignalQuality.WEAK
            )
        }

        return warnings
    }

    private fun rssiWeight(rssiDbm: Int): Double {
        val normalized = (rssiDbm + 100).coerceIn(0, 70) / 70.0
        return normalized.pow(2.0)
    }

    internal fun overlapFactor24Ghz(
        targetChannel: Int,
        apChannel: Int,
        apWidthMhz: Int
    ): Double {
        val distance = abs(targetChannel - apChannel)
        return if (apWidthMhz >= 40) {
            when (distance) {
                0, 1, 2 -> 1.0
                3 -> 0.85
                4 -> 0.65
                5 -> 0.40
                6 -> 0.20
                else -> 0.0
            }
        } else {
            when (distance) {
                0 -> 1.0
                1 -> 0.85
                2 -> 0.55
                3 -> 0.25
                4 -> 0.08
                else -> 0.0
            }
        }
    }

    internal fun overlapFactor5Ghz(
        targetChannel: Int,
        apChannel: Int,
        apWidthMhz: Int
    ): Double {
        if (targetChannel == apChannel) return 1.0
        val bondedChannels = bonded5GhzChannels(apChannel, apWidthMhz)
        if (targetChannel in bondedChannels) return 0.90
        return if (abs(targetChannel - apChannel) <= 4) 0.15 else 0.0
    }

    private fun bonded5GhzChannels(primaryChannel: Int, widthMhz: Int): Set<Int> {
        val blocks80 = listOf(
            setOf(36, 40, 44, 48),
            setOf(52, 56, 60, 64),
            setOf(100, 104, 108, 112),
            setOf(116, 120, 124, 128),
            setOf(132, 136, 140, 144),
            setOf(149, 153, 157, 161)
        )
        val blocks40 = listOf(
            setOf(36, 40), setOf(44, 48),
            setOf(52, 56), setOf(60, 64),
            setOf(100, 104), setOf(108, 112),
            setOf(116, 120), setOf(124, 128),
            setOf(132, 136), setOf(140, 144),
            setOf(149, 153), setOf(157, 161)
        )
        return when {
            widthMhz >= 160 -> when (primaryChannel) {
                in 36..64 -> (36..64 step 4).toSet()
                in 100..128 -> (100..128 step 4).toSet()
                else -> blocks80.firstOrNull { primaryChannel in it } ?: setOf(primaryChannel)
            }
            widthMhz >= 80 -> blocks80.firstOrNull { primaryChannel in it } ?: setOf(primaryChannel)
            widthMhz >= 40 -> blocks40.firstOrNull { primaryChannel in it } ?: setOf(primaryChannel)
            else -> setOf(primaryChannel)
        }
    }

    private fun congestionLevel(score: Int): CongestionLevel = when {
        score < 30 -> CongestionLevel.QUIET
        score < 65 -> CongestionLevel.MODERATE
        else -> CongestionLevel.CROWDED
    }
}
