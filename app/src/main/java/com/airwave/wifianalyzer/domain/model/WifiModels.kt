package com.airwave.wifianalyzer.domain.model

enum class WifiBand(val label: String) {
    BAND_24_GHZ("2.4 GHz"),
    BAND_5_GHZ("5 GHz"),
    BAND_6_GHZ("6 GHz"),
    UNKNOWN("Tidak Diketahui")
}

enum class SignalQuality {
    GOOD,
    MODERATE,
    WEAK
}

enum class CongestionLevel {
    QUIET,
    MODERATE,
    CROWDED
}

data class ConnectedWifiInfo(
    val ssid: String,
    val bssid: String?,
    val rssiDbm: Int,
    val linkSpeedMbps: Int,
    val frequencyMhz: Int,
    val channel: Int,
    val band: WifiBand,
    val channelWidthMhz: Int?,
    val securityType: String,
    val gatewayIp: String?,
    val ipAddress: String?
)

data class ScannedWifiAp(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val channel: Int,
    val band: WifiBand,
    val channelWidthMhz: Int,
    val securityType: String,
    val isConnected: Boolean
)

data class ChannelScore(
    val channel: Int,
    val congestionScore: Int,
    val level: CongestionLevel,
    val overlappingApCount: Int,
    val directApCount: Int,
    val isRecommended: Boolean,
    val isDfs: Boolean = false
)

data class ConfigWarning(
    val title: String,
    val message: String,
    val severity: SignalQuality
)

data class ChannelAnalysisResult(
    val band: WifiBand,
    val scores: List<ChannelScore>,
    val recommendedChannel: Int?,
    val recommendationTitle: String,
    val recommendationReason: String,
    val warnings: List<ConfigWarning>,
    val networksInBand: List<ScannedWifiAp>
)

data class LatencyProbeResult(
    val gatewayPingMs: Double?,
    val gatewayLossPercent: Int,
    val internetPingMs: Double?,
    val internetJitterMs: Double?,
    val internetLossPercent: Int,
    val dnsTarget: String,
    val status: SignalQuality,
    val summary: String,
    val detailAdvice: String,
    val timestampMillis: Long
)

data class PlainExplanation(
    val title: String,
    val shortSummary: String,
    val analogy: String,
    val actionTips: List<String>
)
