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

    private const val SWITCH_HYSTERESIS_POINTS = 10
    private val channels24Ghz = (1..13).toList()
    private val preferredNonOverlapping24Ghz = listOf(1, 6, 11)
    private val standardNonDfs5Ghz = listOf(36, 40, 44, 48, 149, 153, 157, 161, 165)
    private val sample6GhzChannels = listOf(1, 5, 37, 69, 101, 133, 165, 197, 229)

    /** 6 GHz uses 20 MHz channel numbers 1, 5, 9 ... 233. */
    private val channels6Ghz = generateSequence(1) { it + 4 }.takeWhile { it <= 233 }.toList()

    /**
     * Preferred Scanning Channels. Wi-Fi 6E/7 clients only scan these 20 MHz
     * channels during discovery, so a network parked on a non-PSC channel is
     * harder for clients to find and roam to.
     */
    private val psc6GhzChannels = (5..229 step 16).toList()

    internal fun isPsc6GhzChannel(channel: Int): Boolean = channel in psc6GhzChannels

    fun analyze(
        networks: List<ScannedWifiAp>,
        band: WifiBand,
        connected: ConnectedWifiInfo?
    ): ChannelAnalysisResult {
        val networksInBand = networks
            .filter { it.band == band && it.channel > 0 }
            .sortedByDescending { it.rssiDbm }

        val interferingNetworks = networksInBand.filterNot { ap ->
            isOwnRouterAp(ap, connected)
        }

        val result = when (band) {
            WifiBand.BAND_24_GHZ -> analyze24Ghz(networksInBand, interferingNetworks, connected)
            WifiBand.BAND_5_GHZ -> analyze5Ghz(networksInBand, interferingNetworks, connected)
            WifiBand.BAND_6_GHZ -> analyze6Ghz(networksInBand, interferingNetworks, connected)
            else -> ChannelAnalysisResult(
                band = band,
                scores = emptyList(),
                recommendedChannel = null,
                recommendationTitle = "Pita ${band.label} belum didukung penuh",
                recommendationReason = "Analisis channel difokuskan pada pita 2.4 GHz, 5 GHz, dan 6 GHz.",
                warnings = emptyList(),
                networksInBand = networksInBand
            )
        }
        return result.copy(
            roamingSuggestion = RoamingAnalyzer.suggest(connected, networks)
        )
    }

    internal fun isOwnRouterAp(ap: ScannedWifiAp, connected: ConnectedWifiInfo?): Boolean {
        if (ap.isConnected) return true
        if (connected == null) return false

        val connectedBssid = connected.bssid
        if (connectedBssid != null && ap.bssid.equals(connectedBssid, ignoreCase = true)) {
            return true
        }

        // Fallback when BSSID is redacted: match same SSID on same band and channel
        if (connectedBssid == null &&
            !connected.ssid.startsWith("Wi-Fi Terhubung") &&
            ap.ssid.equals(connected.ssid, ignoreCase = true) &&
            ap.band == connected.band &&
            ap.channel == connected.channel
        ) {
            return true
        }

        // Exclude co-located Virtual APs (multi-SSID / hidden guest VAP) on the same physical radio
        if (connectedBssid != null &&
            ap.band == connected.band &&
            ap.channel == connected.channel &&
            abs(ap.rssiDbm - connected.rssiDbm) <= 6 &&
            isSamePhysicalRadioBssid(ap.bssid, connectedBssid)
        ) {
            return true
        }

        return false
    }

    internal fun isSamePhysicalRadioBssid(bssidA: String, bssidB: String): Boolean {
        val a = parseMacOctets(bssidA) ?: return false
        val b = parseMacOctets(bssidB) ?: return false
        return (a[0] and 0xFC) == (b[0] and 0xFC) &&
            a[1] == b[1] &&
            a[2] == b[2] &&
            a[3] == b[3] &&
            a[4] == b[4] &&
            (a[5] and 0xF0) == (b[5] and 0xF0)
    }

    private fun parseMacOctets(bssid: String): IntArray? {
        val parts = bssid.trim().split(":")
        if (parts.size != 6) return null
        val out = IntArray(6)
        for (i in 0 until 6) {
            val v = parts[i].toIntOrNull(16) ?: return null
            if (v !in 0..255) return null
            out[i] = v
        }
        return out
    }

    private fun analyze24Ghz(
        networksInBand: List<ScannedWifiAp>,
        interferingNetworks: List<ScannedWifiAp>,
        connected: ConnectedWifiInfo?
    ): ChannelAnalysisResult {
        val channels = if (networksInBand.any { it.channel == 14 } || connected?.let { it.band == WifiBand.BAND_24_GHZ && it.channel == 14 } == true) {
            (1..14).toList()
        } else {
            channels24Ghz
        }

        val rawScores = channels.map { targetChannel ->
            var load = 0.0
            var overlappingCount = 0
            var directCount = 0

            for (ap in interferingNetworks) {
                val factor = overlapFactor24Ghz(
                    targetChannel = targetChannel,
                    apChannel = ap.channel,
                    apWidthMhz = ap.channelWidthMhz,
                    apCenterFreq0Mhz = ap.centerFreq0Mhz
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

        if (networksInBand.isEmpty()) {
            val emptyScores = rawScores.map { (channel, score, counts) ->
                ChannelScore(
                    channel = channel,
                    congestionScore = score,
                    level = congestionLevel(score),
                    overlappingApCount = counts.first,
                    directApCount = counts.second,
                    isRecommended = false,
                    isDfs = false
                )
            }
            return ChannelAnalysisResult(
                band = WifiBand.BAND_24_GHZ,
                scores = emptyScores,
                recommendedChannel = null,
                recommendationTitle = "Belum Ada Data Pindai",
                recommendationReason = "Tekan tombol Pindai untuk melihat kepadatan channel 2.4 GHz di sekitar Anda sebelum memilih channel.",
                warnings = emptyList(),
                networksInBand = emptyList()
            )
        }

        val candidatePool = rawScores.filter { it.first in preferredNonOverlapping24Ghz }
        val connectedInBand = connected?.takeIf { it.band == WifiBand.BAND_24_GHZ }
        val bestCandidate = candidatePool.minWithOrNull(
            compareBy<Triple<Int, Int, Pair<Int, Int>>> { it.second }
                .thenBy { it.third.first }
                .thenByDescending { it.first == connectedInBand?.channel }
                .thenBy { it.first }
        )
        val currentCandidate = candidatePool.firstOrNull { it.first == connectedInBand?.channel }
        val recommendedChannel = if (
            currentCandidate != null &&
            bestCandidate != null &&
            (currentCandidate.second - bestCandidate.second) < SWITCH_HYSTERESIS_POINTS
        ) {
            currentCandidate.first
        } else {
            bestCandidate?.first ?: 1
        }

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

        val bestScoreObj = scores.firstOrNull { it.channel == recommendedChannel }
        val currentScoreObj = connectedInBand?.let { conn -> scores.firstOrNull { it.channel == conn.channel } }
        val neighborTotal = interferingNetworks.size
        val recommendationTitle = when {
            connectedInBand?.channel == recommendedChannel ->
                "Channel $recommendedChannel Sudah Optimal"
            connectedInBand != null ->
                "Saran Terbaik: Pindah ke Channel $recommendedChannel"
            else ->
                "Saran Terbaik: Gunakan Channel $recommendedChannel"
        }
        val recommendationReason = if (bestScoreObj == null) {
            "Pindai ulang jaringan untuk melihat kepadatan 2.4 GHz di sekitar Anda."
        } else {
            buildRecommendationReason(
                bandLabel = "2.4 GHz",
                recommendedChannel = recommendedChannel,
                bestScore = bestScoreObj,
                currentScore = currentScoreObj,
                neighborTotal = neighborTotal,
                connectedInBand = connectedInBand
            )
        }

        val baseWarnings = buildWarnings(
            band = WifiBand.BAND_24_GHZ,
            scores = scores,
            recommendedChannel = recommendedChannel,
            connected = connectedInBand,
            networksInBand = networksInBand
        )
        val preferredScores = scores.filter { it.channel in preferredNonOverlapping24Ghz }
        val allPreferredCrowded = preferredScores.isNotEmpty() &&
            preferredScores.all { it.congestionScore >= 65 }
        val warnings = if (allPreferredCrowded) {
            baseWarnings + ConfigWarning(
                title = "2.4 GHz Sangat Padat",
                message = "Channel 1, 6, dan 11 semuanya ramai. Jika perangkat mendukung, pindah ke 5 GHz atau 6 GHz untuk koneksi yang lebih lega.",
                severity = SignalQuality.MODERATE
            )
        } else {
            baseWarnings
        }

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

        if (networksInBand.isEmpty()) {
            val emptyScores = rawScores.map { (channel, score, counts) ->
                ChannelScore(
                    channel = channel,
                    congestionScore = score,
                    level = congestionLevel(score),
                    overlappingApCount = counts.first,
                    directApCount = counts.second,
                    isRecommended = false,
                    isDfs = ChannelUtils.isDfs5GhzChannel(channel)
                )
            }
            return ChannelAnalysisResult(
                band = WifiBand.BAND_5_GHZ,
                scores = emptyScores,
                recommendedChannel = null,
                recommendationTitle = "Belum Ada Data Pindai",
                recommendationReason = "Tekan tombol Pindai untuk melihat kepadatan channel 5 GHz di sekitar Anda sebelum memilih channel.",
                warnings = emptyList(),
                networksInBand = emptyList()
            )
        }

        val nonDfsPool = rawScores.filter { !ChannelUtils.isDfs5GhzChannel(it.first) }
        val pool = nonDfsPool.ifEmpty { rawScores }
        val bestCandidate = pool.minWithOrNull(
            compareBy<Triple<Int, Int, Pair<Int, Int>>> { it.second }
                .thenBy { it.third.first }
                .thenByDescending { it.first == connectedInBand?.channel }
                .thenBy { it.first }
        )
        val currentCandidate = pool.firstOrNull { it.first == connectedInBand?.channel }
        val recommendedChannel = if (
            currentCandidate != null &&
            bestCandidate != null &&
            (currentCandidate.second - bestCandidate.second) < SWITCH_HYSTERESIS_POINTS
        ) {
            currentCandidate.first
        } else {
            bestCandidate?.first
        }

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
        val currentScoreObj = connectedInBand?.let { conn -> scores.firstOrNull { it.channel == conn.channel } }
        val recommendationTitle = when {
            recommendedChannel == null -> "Belum ada data channel 5 GHz"
            connectedInBand?.channel == recommendedChannel ->
                "Channel $recommendedChannel Sudah Optimal"
            connectedInBand != null ->
                "Saran Terbaik: Pindah ke Channel $recommendedChannel"
            else ->
                "Saran Terbaik: Gunakan Channel $recommendedChannel"
        }
        val recommendationReason = if (recommendedChannel == null || bestScoreObj == null) {
            "Pindai ulang jaringan untuk melihat kepadatan 5 GHz di sekitar Anda."
        } else {
            buildRecommendationReason(
                bandLabel = "5 GHz",
                recommendedChannel = recommendedChannel,
                bestScore = bestScoreObj,
                currentScore = currentScoreObj,
                neighborTotal = interferingNetworks.size,
                connectedInBand = connectedInBand
            )
        }

        val warnings = buildWarnings(
            band = WifiBand.BAND_5_GHZ,
            scores = scores,
            recommendedChannel = recommendedChannel,
            connected = connectedInBand,
            networksInBand = networksInBand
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

    private fun analyze6Ghz(
        networksInBand: List<ScannedWifiAp>,
        interferingNetworks: List<ScannedWifiAp>,
        connected: ConnectedWifiInfo?
    ): ChannelAnalysisResult {
        val connectedInBand = connected?.takeIf { it.band == WifiBand.BAND_6_GHZ }
        val rawScores = channels6Ghz.map { targetChannel ->
            var load = 0.0
            var overlappingCount = 0
            var directCount = 0

            for (ap in interferingNetworks) {
                val factor = overlapFactor6Ghz(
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

        if (networksInBand.isEmpty()) {
            val emptyScores = sample6GhzChannels.map { channel ->
                ChannelScore(
                    channel = channel,
                    congestionScore = 0,
                    level = CongestionLevel.QUIET,
                    overlappingApCount = 0,
                    directApCount = 0,
                    isRecommended = false
                )
            }
            return ChannelAnalysisResult(
                band = WifiBand.BAND_6_GHZ,
                scores = emptyScores,
                recommendedChannel = null,
                recommendationTitle = "Belum Ada Data Pindai",
                recommendationReason = "Pindai dulu untuk melihat kepadatan 6 GHz. Pita ini biasanya sangat lega jika router Anda mendukung Wi-Fi 6E/7.",
                warnings = emptyList(),
                networksInBand = emptyList()
            )
        }

        // Prefer PSC channels so clients can discover the network quickly.
        // Hysteresis must evaluate only within the candidate pool so a non-PSC
        // connected channel cannot pin the recommendation off PSC.
        val pscPool = rawScores.filter { it.first in psc6GhzChannels }
        val candidatePool = pscPool.ifEmpty { rawScores }
        val bestCandidate = candidatePool.minWithOrNull(
            compareBy<Triple<Int, Int, Pair<Int, Int>>> { it.second }
                .thenBy { it.third.first }
                .thenByDescending { it.first == connectedInBand?.channel }
                .thenBy { it.first }
        )
        val currentCandidate = candidatePool.firstOrNull { it.first == connectedInBand?.channel }
        val recommendedChannel = if (
            currentCandidate != null &&
            bestCandidate != null &&
            (currentCandidate.second - bestCandidate.second) < SWITCH_HYSTERESIS_POINTS
        ) {
            currentCandidate.first
        } else {
            bestCandidate?.first ?: 5
        }

        // 6 GHz has 59 possible 20 MHz channels. Keep the chart readable by showing
        // detected channels plus both recommended and connected channels, capped at 20 bars.
        val detected = networksInBand.map { it.channel }.distinct()
        val displaySet = (detected + listOfNotNull(recommendedChannel, connectedInBand?.channel))
            .distinct()
        val displayChannels = if (displaySet.size <= 20) {
            displaySet.sorted()
        } else {
            val pinned = listOfNotNull(recommendedChannel, connectedInBand?.channel).distinct()
            val kept = rawScores
                .filter { it.first in displaySet && it.first !in pinned }
                .sortedByDescending { it.second }
                .take((20 - pinned.size).coerceAtLeast(0))
                .map { it.first }
            (kept + pinned).distinct().sorted()
        }

        val scores = rawScores
            .filter { it.first in displayChannels }
            .map { (channel, score, counts) ->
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

        val bestScoreObj = scores.firstOrNull { it.channel == recommendedChannel }
        val currentScoreObj = connectedInBand?.let { conn -> scores.firstOrNull { it.channel == conn.channel } }
        val recommendationTitle = when {
            connectedInBand?.channel == recommendedChannel ->
                "Channel $recommendedChannel Sudah Optimal"
            connectedInBand != null ->
                "Saran Terbaik: Pindah ke Channel $recommendedChannel"
            else ->
                "Saran Terbaik: Gunakan Channel $recommendedChannel"
        }
        val recommendationReason = if (bestScoreObj == null) {
            "Pindai ulang jaringan untuk melihat kepadatan 6 GHz di sekitar Anda."
        } else {
            buildRecommendationReason(
                bandLabel = "6 GHz",
                recommendedChannel = recommendedChannel,
                bestScore = bestScoreObj,
                currentScore = currentScoreObj,
                neighborTotal = interferingNetworks.size,
                connectedInBand = connectedInBand
            )
        }

        val baseWarnings = buildWarnings(
            band = WifiBand.BAND_6_GHZ,
            scores = scores,
            recommendedChannel = recommendedChannel,
            connected = connectedInBand,
            networksInBand = networksInBand
        )
        val warnings = if (connectedInBand != null && !isPsc6GhzChannel(connectedInBand.channel)) {
            baseWarnings + ConfigWarning(
                title = "Channel 6 GHz Non-PSC Terdeteksi",
                message = "Router berada di Channel ${connectedInBand.channel} (non-PSC). Perangkat Wi-Fi 6E/7 lebih cepat menemukan jaringan di channel PSC (mis. Ch $recommendedChannel).",
                severity = SignalQuality.MODERATE
            )
        } else {
            baseWarnings
        }

        return ChannelAnalysisResult(
            band = WifiBand.BAND_6_GHZ,
            scores = scores,
            recommendedChannel = recommendedChannel,
            recommendationTitle = recommendationTitle,
            recommendationReason = recommendationReason,
            warnings = warnings,
            networksInBand = networksInBand
        )
    }

    private fun buildRecommendationReason(
        bandLabel: String,
        recommendedChannel: Int,
        bestScore: ChannelScore,
        currentScore: ChannelScore?,
        neighborTotal: Int,
        connectedInBand: ConnectedWifiInfo?
    ): String {
        if (connectedInBand?.channel == recommendedChannel) {
            return if (neighborTotal == 0 || bestScore.overlappingApCount == 0) {
                "Wi-Fi Anda sudah berada di Channel $recommendedChannel dan bebas gangguan Wi-Fi tetangga. Tidak perlu mengubah setelan router."
            } else {
                "Wi-Fi Anda sudah berada di Channel $recommendedChannel yang paling optimal (kepadatan ${bestScore.congestionScore}%, ${bestScore.overlappingApCount} jaringan tetangga beririsan). Tidak perlu mengubah setelan router."
            }
        }
        if (connectedInBand != null && currentScore != null) {
            return "Channel saat ini (Ch ${connectedInBand.channel}, padat ${currentScore.congestionScore}%) lebih ramai dibanding Channel $recommendedChannel (padat ${bestScore.congestionScore}%)."
        }
        if (neighborTotal == 0) {
            return "Belum ada Wi-Fi $bandLabel tetangga yang terdeteksi. Channel $recommendedChannel aman digunakan."
        }
        return if (bestScore.overlappingApCount == 0) {
            "Bebas tabrakan langsung dari $neighborTotal Wi-Fi $bandLabel di sekitar Anda."
        } else {
            "Paling sedikit bertabrakan (${bestScore.overlappingApCount} jaringan beririsan dari $neighborTotal Wi-Fi $bandLabel di sekitar Anda)."
        }
    }

    private fun buildWarnings(
        band: WifiBand,
        scores: List<ChannelScore>,
        recommendedChannel: Int?,
        connected: ConnectedWifiInfo?,
        networksInBand: List<ScannedWifiAp>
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

        if (connected.securityType == "Open" || connected.securityType == "WEP") {
            warnings += ConfigWarning(
                title = "Keamanan Wi-Fi Lemah (${connected.securityType})",
                message = "Jaringan ini memakai keamanan ${connected.securityType} yang mudah disadap. Disarankan mengaktifkan WPA2 atau WPA3 di setelan router.",
                severity = SignalQuality.WEAK
            )
        } else if (connected.securityType == "WPA") {
            warnings += ConfigWarning(
                title = "Enkripsi Wi-Fi Usang (WPA)",
                message = "Protokol WPA generasi lama lebih rentan dibanding WPA2/WPA3. Jika router mendukung, perbarui ke WPA2 atau WPA3.",
                severity = SignalQuality.MODERATE
            )
        }

        val isEncrypted = connected.securityType.contains("WPA", ignoreCase = true) ||
            connected.securityType.contains("OWE", ignoreCase = true)
        val hasOpenClone = isEncrypted &&
            !connected.ssid.startsWith("Wi-Fi Terhubung") &&
            connected.ssid != "(SSID Tersembunyi)" &&
            networksInBand.any {
                !it.isConnected &&
                    it.ssid.equals(connected.ssid, ignoreCase = true) &&
                    it.securityType == "Open"
            }
        if (hasOpenClone) {
            warnings += ConfigWarning(
                title = "Jaringan Duplikat Tanpa Sandi Terdeteksi",
                message = "Ada titik akses lain bernama '${connected.ssid}' tanpa kata sandi (Open). Waspada potensi hotspot tiruan—jangan hubungkan perangkat ke versi tanpa sandi.",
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
        apWidthMhz: Int,
        apCenterFreq0Mhz: Int = 0
    ): Double {
        if (apWidthMhz >= 40 && apCenterFreq0Mhz in 2412..2472) {
            val center = (apCenterFreq0Mhz - 2412) / 5.0 + 1.0
            val distance = abs(targetChannel - center)
            return when {
                distance <= 2.0 -> 1.0
                distance <= 3.0 -> 0.85
                distance <= 4.0 -> 0.55
                distance <= 5.0 -> 0.25
                else -> 0.0
            }
        }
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

    internal fun overlapFactor6Ghz(
        targetChannel: Int,
        apChannel: Int,
        apWidthMhz: Int
    ): Double {
        if (targetChannel == apChannel) return 1.0
        val targetOnGrid = targetChannel >= 1 && (targetChannel - 1) % 4 == 0
        val apOnGrid = apChannel >= 1 && (apChannel - 1) % 4 == 0
        if (targetOnGrid && apOnGrid) {
            val targetIdx = (targetChannel - 1) / 4
            val apIdx = (apChannel - 1) / 4
            val blockSize = when {
                apWidthMhz >= 320 -> 16
                apWidthMhz >= 160 -> 8
                apWidthMhz >= 80 -> 4
                apWidthMhz >= 40 -> 2
                else -> 1
            }
            if (blockSize > 1 && targetIdx / blockSize == apIdx / blockSize) {
                return 0.90
            }
        }
        return if (abs(targetChannel - apChannel) <= 4) 0.10 else 0.0
    }

    private fun bonded5GhzChannels(primaryChannel: Int, widthMhz: Int): Set<Int> {
        val blocks80 = listOf(
            setOf(36, 40, 44, 48),
            setOf(52, 56, 60, 64),
            setOf(100, 104, 108, 112),
            setOf(116, 120, 124, 128),
            setOf(132, 136, 140, 144),
            setOf(149, 153, 157, 161),
            setOf(165, 169, 173, 177)
        )
        val blocks40 = listOf(
            setOf(36, 40), setOf(44, 48),
            setOf(52, 56), setOf(60, 64),
            setOf(100, 104), setOf(108, 112),
            setOf(116, 120), setOf(124, 128),
            setOf(132, 136), setOf(140, 144),
            setOf(149, 153), setOf(157, 161),
            setOf(165, 169), setOf(173, 177)
        )
        return when {
            widthMhz >= 160 -> when (primaryChannel) {
                in 36..64 -> (36..64 step 4).toSet()
                in 100..128 -> (100..128 step 4).toSet()
                in 149..177 -> (149..177 step 4).toSet()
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
