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

enum class LocationPermissionLevel {
    NONE,
    COARSE_ONLY,
    FINE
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
    val ipAddress: String?,
    val txLinkSpeedMbps: Int? = null,
    val rxLinkSpeedMbps: Int? = null,
    val wifiStandard: String? = null,
    val dnsServers: List<String> = emptyList(),
    val hasCaptivePortal: Boolean = false,
    val hasValidatedInternet: Boolean? = null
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
    val isConnected: Boolean,
    val centerFreq0Mhz: Int = 0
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

data class RoamingSuggestion(
    val ssid: String,
    val currentRssiDbm: Int,
    val betterRssiDbm: Int,
    val betterBssid: String,
    val betterBand: WifiBand,
    val gainDb: Int
)

data class SignalSample(
    val timestampMillis: Long,
    val rssiDbm: Int
)

data class WalkTestPoint(
    val id: String,
    val label: String,
    val ssid: String,
    val rssiDbm: Int,
    val channel: Int,
    val band: WifiBand,
    val gatewayPingMs: Double?,
    val timestampMillis: Long
)

data class AppUpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val releaseUrl: String,
    val apkUrl: String,
    val notes: String,
    val sha256: String? = null
)

sealed interface UpdateCheckResult {
    data class Available(val info: AppUpdateInfo) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

data class ChannelAnalysisResult(
    val band: WifiBand,
    val scores: List<ChannelScore>,
    val recommendedChannel: Int?,
    val recommendationTitle: String,
    val recommendationReason: String,
    val warnings: List<ConfigWarning>,
    val networksInBand: List<ScannedWifiAp>,
    val roamingSuggestion: RoamingSuggestion? = null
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
    val timestampMillis: Long,
    val gatewayJitterMs: Double? = null,
    val gatewayBlockedProbes: Boolean = false,
    val dnsLookupMs: Double? = null
)

data class PlainExplanation(
    val title: String,
    val shortSummary: String,
    val analogy: String,
    val actionTips: List<String>,
    val glossaryId: String? = null
)

data class UnifiedDiagnosis(
    val overallStatus: SignalQuality,
    val headline: String,
    val rootCause: String,
    val prioritySteps: List<String>
)

data class OptimizationSnapshot(
    val label: String,
    val ssid: String,
    val rssiDbm: Int,
    val band: WifiBand,
    val channel: Int,
    val congestionScore: Int?,
    val gatewayPingMs: Double?,
    val internetPingMs: Double?,
    val internetJitterMs: Double?,
    val timestampMillis: Long
)

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK
}

data class AppSettings(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val customPingHost: String = "",
    val hideUnsupported6Ghz: Boolean = true,
    /** Opt-in periodic scan every minute while the app is visible. */
    val autoRefreshEnabled: Boolean = false
)
