package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.WifiBand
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
            PlainLanguageAdvisor.explainPacketLoss(null)
        )

        explanations.forEach { exp ->
            assertTrue(exp.title.isNotBlank())
            assertTrue(exp.shortSummary.isNotBlank())
            assertTrue(exp.analogy.isNotBlank())
            assertTrue(exp.actionTips.isNotEmpty())
        }
    }

    @Test
    fun `glossary entries include router IP dynamically`() {
        val entries = GlossaryData.entries("192.168.100.1")
        assertTrue(entries.size >= 5)
        val routerGuide = entries.first { it.id == "change_channel" }
        assertTrue(routerGuide.keyPoints.any { it.contains("192.168.100.1") })
    }
}
