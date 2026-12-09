package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.SpeedTestResult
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
            PlainLanguageAdvisor.explainLocalAddress(info),
            PlainLanguageAdvisor.explainDns(info),
            PlainLanguageAdvisor.explainDownloadSpeed(null),
            PlainLanguageAdvisor.explainUploadSpeed(null),
            PlainLanguageAdvisor.explainSpeedLatency(null),
            PlainLanguageAdvisor.explainDownloadSpeed(SpeedTestResult(48.0, 12.0, 25.0)),
            PlainLanguageAdvisor.explainDownloadSpeed(SpeedTestResult(0.4, 0.2, null)),
            PlainLanguageAdvisor.explainUploadSpeed(SpeedTestResult(3.0, 2.0, 90.0)),
            PlainLanguageAdvisor.explainSpeedLatency(SpeedTestResult(60.0, 10.0, null))
        )

        explanations.forEach { exp ->
            assertTrue(exp.title.isNotBlank())
            assertTrue(exp.shortSummary.isNotBlank())
            assertTrue(exp.analogy.isNotBlank())
            assertTrue(exp.actionTips.isNotEmpty())
        }
    }

    @Test
    fun `frequency explanation never shows 0 MHz when the value is unknown`() {
        val unknown = ConnectedWifiInfo(
            ssid = "HomeNet",
            bssid = null,
            rssiDbm = -60,
            linkSpeedMbps = 0,
            frequencyMhz = 0,
            channel = 0,
            band = WifiBand.UNKNOWN,
            channelWidthMhz = null,
            securityType = "Terhubung",
            gatewayIp = null,
            ipAddress = null
        )

        val explanation = PlainLanguageAdvisor.explainFrequency(unknown)
        assertFalse(explanation.title.contains("0 MHz"))
        assertFalse(explanation.shortSummary.contains("0 MHz"))
        assertTrue(explanation.shortSummary.contains("belum terbaca"))
    }

    @Test
    fun `glossary entries include router IP dynamically`() {
        val entries = GlossaryData.entries("192.168.100.1")
        assertTrue(entries.size >= 5)
        val routerGuide = entries.first { it.id == "change_channel" }
        assertTrue(routerGuide.keyPoints.any { it.contains("192.168.100.1") })
    }
}
