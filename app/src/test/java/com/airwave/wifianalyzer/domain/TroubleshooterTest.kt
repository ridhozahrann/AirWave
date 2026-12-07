package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.ChannelScore
import com.airwave.wifianalyzer.domain.model.CongestionLevel
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.RoamingSuggestion
import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.domain.model.WalkTestPoint
import com.airwave.wifianalyzer.domain.model.WifiBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TroubleshooterTest {

    @Test
    fun `diagnose returns null when disconnected`() {
        assertNull(Troubleshooter.diagnose(null, emptyAnalysis(), null))
    }

    @Test
    fun `diagnose prioritizes captive portal first`() {
        val diag = Troubleshooter.diagnose(
            connected(rssi = -52, hasCaptivePortal = true),
            emptyAnalysis(),
            null
        )
        assertNotNull(diag)
        assertEquals(SignalQuality.MODERATE, diag!!.overallStatus)
        assertTrue(diag.headline.contains("Portal", ignoreCase = true))
    }

    @Test
    fun `diagnose identifies local Wi-Fi failure vs ISP failure`() {
        val localFail = LatencyProbeResult(
            gatewayPingMs = null,
            gatewayLossPercent = 100,
            internetPingMs = null,
            internetJitterMs = null,
            internetLossPercent = 100,
            dnsTarget = "1.1.1.1",
            status = SignalQuality.WEAK,
            summary = "Router tidak menjawab",
            detailAdvice = "",
            timestampMillis = 1000L,
            gatewayBlockedProbes = false
        )
        val localDiag = Troubleshooter.diagnose(connected(), emptyAnalysis(), localFail)!!
        assertEquals(SignalQuality.WEAK, localDiag.overallStatus)
        assertTrue(localDiag.headline.contains("Wi-Fi Lokal", ignoreCase = true))

        val ispFail = LatencyProbeResult(
            gatewayPingMs = 3.0,
            gatewayLossPercent = 0,
            internetPingMs = null,
            internetJitterMs = null,
            internetLossPercent = 100,
            dnsTarget = "1.1.1.1",
            status = SignalQuality.WEAK,
            summary = "Internet putus",
            detailAdvice = "",
            timestampMillis = 1000L,
            gatewayBlockedProbes = false
        )
        val ispDiag = Troubleshooter.diagnose(connected(), emptyAnalysis(), ispFail)!!
        assertEquals(SignalQuality.WEAK, ispDiag.overallStatus)
        assertTrue(ispDiag.headline.contains("ISP", ignoreCase = true))
    }

    @Test
    fun `diagnose flags sticky AP, weak RSSI, and congested channel`() {
        val stickyAnalysis = emptyAnalysis().copy(
            roamingSuggestion = RoamingSuggestion(
                ssid = "Home",
                currentRssiDbm = -76,
                betterRssiDbm = -55,
                betterBssid = "11:22:33:44:55:66",
                betterBand = WifiBand.BAND_5_GHZ,
                gainDb = 21
            )
        )
        val stickyDiag = Troubleshooter.diagnose(connected(rssi = -76), stickyAnalysis, null)!!
        assertTrue(stickyDiag.headline.contains("Titik Akses", ignoreCase = true))

        val weakDiag = Troubleshooter.diagnose(connected(rssi = -82), emptyAnalysis(), null)!!
        assertEquals(SignalQuality.WEAK, weakDiag.overallStatus)

        val crowdedAnalysis = emptyAnalysis().copy(
            scores = listOf(
                ChannelScore(
                    channel = 6,
                    congestionScore = 82,
                    level = CongestionLevel.CROWDED,
                    overlappingApCount = 5,
                    directApCount = 3,
                    isRecommended = false
                )
            ),
            recommendedChannel = 11
        )
        val crowdedDiag = Troubleshooter.diagnose(connected(rssi = -55, ch = 6), crowdedAnalysis, null)!!
        assertEquals(SignalQuality.MODERATE, crowdedDiag.overallStatus)
        assertTrue(crowdedDiag.prioritySteps.any { it.contains("11") })
    }

    @Test
    fun `diagnose reports healthy when all metrics are good`() {
        val healthyLatency = LatencyProbeResult(
            gatewayPingMs = 3.0,
            gatewayLossPercent = 0,
            internetPingMs = 20.0,
            internetJitterMs = 2.0,
            internetLossPercent = 0,
            dnsTarget = "1.1.1.1",
            status = SignalQuality.GOOD,
            summary = "Lancar",
            detailAdvice = "",
            timestampMillis = 1000L,
            dnsLookupMs = 15.0
        )
        val diag = Troubleshooter.diagnose(connected(rssi = -52), emptyAnalysis(), healthyLatency)!!
        assertEquals(SignalQuality.GOOD, diag.overallStatus)
        assertTrue(diag.headline.contains("Prima", ignoreCase = true))
    }

    @Test
    fun `formatShareableText includes connection, channel, latency, and walk test summary`() {
        val text = Troubleshooter.formatShareableText(
            appVersion = "1.2.1",
            connected = connected(rssi = -58, ch = 6),
            analysis = emptyAnalysis().copy(recommendedChannel = 11),
            latencyResult = LatencyProbeResult(
                gatewayPingMs = 3.2,
                gatewayLossPercent = 0,
                internetPingMs = 24.0,
                internetJitterMs = 3.1,
                internetLossPercent = 0,
                dnsTarget = "1.1.1.1",
                status = SignalQuality.GOOD,
                summary = "Lancar",
                detailAdvice = "",
                timestampMillis = 1000L,
                dnsLookupMs = 18.0
            ),
            walkTestPoints = listOf(
                WalkTestPoint("1", "Ruang Tamu", "Home", -52, 6, WifiBand.BAND_24_GHZ, 3.0, 1000L),
                WalkTestPoint("2", "Kamar", "Home", -78, 6, WifiBand.BAND_24_GHZ, 12.0, 2000L)
            )
        )
        assertTrue(text.contains("Home"))
        assertTrue(text.contains("-58 dBm"))
        assertTrue(text.contains("Rekomendasi Ch 11"))
        assertTrue(text.contains("Ping Router: 3.2 ms"))
        assertTrue(text.contains("Ruang Tamu"))
        assertTrue(text.contains("Kamar"))
    }

    private fun connected(
        rssi: Int = -55,
        ch: Int = 6,
        hasCaptivePortal: Boolean = false
    ) = ConnectedWifiInfo(
        ssid = "Home",
        bssid = "aa:bb:cc:dd:ee:01",
        rssiDbm = rssi,
        linkSpeedMbps = 144,
        frequencyMhz = 2437,
        channel = ch,
        band = WifiBand.BAND_24_GHZ,
        channelWidthMhz = 20,
        securityType = "WPA2",
        gatewayIp = "192.168.1.1",
        ipAddress = "192.168.1.25",
        wifiStandard = "Wi-Fi 5",
        hasCaptivePortal = hasCaptivePortal,
        hasValidatedInternet = !hasCaptivePortal
    )

    private fun emptyAnalysis() = ChannelAnalysisResult(
        band = WifiBand.BAND_24_GHZ,
        scores = emptyList(),
        recommendedChannel = null,
        recommendationTitle = "",
        recommendationReason = "",
        warnings = emptyList(),
        networksInBand = emptyList()
    )
}
