package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.domain.model.WifiBand
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlainLanguageAdvisorTest {

    @Test
    fun `explanations always contain non-empty summary, analogy, and tips`() {
        val info = ConnectedWifiInfo(
            ssid = "HomeNet",
            bssid = "00:11:22:33:44:55",
            rssiDbm = -78,
            linkSpeedMbps = 65,
            frequencyMhz = 2437,
            channel = 6,
            band = WifiBand.BAND_24_GHZ,
            channelWidthMhz = 40,
            securityType = "WPA2",
            gatewayIp = "192.168.1.1",
            ipAddress = "192.168.1.10"
        )

        val explanations = listOf(
            PlainLanguageAdvisor.explainSignal(info.rssiDbm),
            PlainLanguageAdvisor.explainLinkSpeed(info),
            PlainLanguageAdvisor.explainChannelWidth(info.channelWidthMhz, info.band),
            PlainLanguageAdvisor.explainGatewayPing(null),
            PlainLanguageAdvisor.explainInternetPing(null),
            PlainLanguageAdvisor.explainJitter(null),
            PlainLanguageAdvisor.explainPacketLoss(null),
            PlainLanguageAdvisor.explainDnsLookup(45.0),
            PlainLanguageAdvisor.explainWifiStandard("Wi-Fi 6")
        )

        explanations.forEach { exp ->
            assertTrue(exp.title.isNotBlank())
            assertTrue(exp.shortSummary.isNotBlank())
            assertTrue(exp.analogy.isNotBlank())
            assertTrue(exp.actionTips.isNotEmpty())
        }
    }

    @Test
    fun `packet loss explanation does not report 100 percent loss when router blocks probes`() {
        val result = LatencyProbeResult(
            gatewayPingMs = null,
            gatewayLossPercent = 100,
            internetPingMs = 24.0,
            internetJitterMs = 2.0,
            internetLossPercent = 0,
            dnsTarget = "1.1.1.1",
            status = SignalQuality.MODERATE,
            summary = "Router tidak menjawab uji ping, tetapi internet tetap lancar.",
            detailAdvice = "Router memblokir ping.",
            timestampMillis = 1000L,
            gatewayBlockedProbes = true
        )

        val exp = PlainLanguageAdvisor.explainPacketLoss(result)
        assertTrue(exp.shortSummary.contains("0%"))
        assertFalse(exp.shortSummary.contains("100%"))
    }

    @Test
    fun `glossary entries include router IP dynamically`() {
        val entries = GlossaryData.entries("192.168.100.1")
        assertTrue(entries.size >= 5)
        val routerGuide = entries.first { it.id == "change_channel" }
        assertTrue(routerGuide.keyPoints.any { it.contains("192.168.100.1") })
    }
}
