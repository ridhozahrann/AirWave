package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.WifiBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelAnalyzerTest {

    @Test
    fun `2_4 GHz picks quietest non-overlapping channel among 1, 6, 11 and excludes own BSSID`() {
        val ownConnected = ConnectedWifiInfo(
            ssid = "KosKu",
            bssid = "aa:bb:cc:dd:ee:01",
            rssiDbm = -55,
            linkSpeedMbps = 144,
            frequencyMhz = 2462,
            channel = 11,
            band = WifiBand.BAND_24_GHZ,
            channelWidthMhz = 40,
            securityType = "WPA2",
            gatewayIp = "192.168.1.1",
            ipAddress = "192.168.1.25"
        )

        val scan = listOf(
            // Own AP on ch 11
            ap("KosKu", "aa:bb:cc:dd:ee:01", -55, 2462, 11, 40),
            // Crowded neighbors on ch 1 and ch 6
            ap("Tetangga1", "11:11:11:11:11:01", -52, 2412, 1, 20),
            ap("Tetangga2", "11:11:11:11:11:02", -58, 2417, 2, 20),
            ap("Tetangga3", "11:11:11:11:11:03", -56, 2437, 6, 20),
            ap("Tetangga4", "11:11:11:11:11:04", -60, 2442, 7, 20)
        )

        val result = ChannelAnalyzer.analyze(scan, WifiBand.BAND_24_GHZ, ownConnected)
        assertEquals(11, result.recommendedChannel)
        // Own AP width is 40 MHz on 2.4 GHz -> must emit configuration warning
        assertTrue(result.warnings.any { it.message.contains("20 MHz") })
    }

    @Test
    fun `5 GHz recommends lowest-congestion non-DFS channel`() {
        val scan = listOf(
            ap("Neighbor5A", "22:22:22:22:22:01", -52, 5180, 36, 80, WifiBand.BAND_5_GHZ),
            ap("Neighbor5B", "22:22:22:22:22:02", -60, 5200, 40, 80, WifiBand.BAND_5_GHZ)
        )

        val result = ChannelAnalyzer.analyze(scan, WifiBand.BAND_5_GHZ, null)
        assertTrue(result.recommendedChannel != null)
        assertTrue(!ChannelUtils.isDfs5GhzChannel(result.recommendedChannel!!))
        assertTrue(result.recommendedChannel!! >= 149)
    }

    @Test
    fun `own AP on Ch 11 is excluded even when connected bssid is null`() {
        val ownConnected = ConnectedWifiInfo(
            ssid = "KosKu",
            bssid = null,
            rssiDbm = -50,
            linkSpeedMbps = 144,
            frequencyMhz = 2462,
            channel = 11,
            band = WifiBand.BAND_24_GHZ,
            channelWidthMhz = 20,
            securityType = "WPA2",
            gatewayIp = "192.168.1.1",
            ipAddress = "192.168.1.25"
        )

        val scan = listOf(
            ap("KosKu", "aa:bb:cc:dd:ee:01", -50, 2462, 11, 20),
            ap("TetanggaCh6", "11:11:11:11:11:03", -60, 2437, 6, 20)
        )

        val result = ChannelAnalyzer.analyze(scan, WifiBand.BAND_24_GHZ, ownConnected)
        assertEquals(11, result.recommendedChannel)
        assertEquals("Channel 11 Sudah Optimal", result.recommendationTitle)
        assertEquals(0, result.scores.first { it.channel == 11 }.congestionScore)
    }

    @Test
    fun `co-located virtual AP on same physical router is excluded from interference`() {
        val ownConnected = ConnectedWifiInfo(
            ssid = "KosKu",
            bssid = "aa:bb:cc:dd:ee:01",
            rssiDbm = -52,
            linkSpeedMbps = 144,
            frequencyMhz = 2462,
            channel = 11,
            band = WifiBand.BAND_24_GHZ,
            channelWidthMhz = 20,
            securityType = "WPA2",
            gatewayIp = "192.168.1.1",
            ipAddress = "192.168.1.25"
        )

        val scan = listOf(
            ap("KosKu", "aa:bb:cc:dd:ee:01", -52, 2462, 11, 20),
            // Guest/hidden virtual AP on the exact same physical radio
            ap("(SSID Tersembunyi)", "aa:bb:cc:dd:ee:02", -53, 2462, 11, 20)
        )

        val result = ChannelAnalyzer.analyze(scan, WifiBand.BAND_24_GHZ, ownConnected)
        assertEquals(11, result.recommendedChannel)
        assertEquals("Channel 11 Sudah Optimal", result.recommendationTitle)
        assertEquals(0, result.scores.first { it.channel == 11 }.congestionScore)
    }

    @Test
    fun `hysteresis keeps user on Ch 11 when difference from Ch 1 is negligible`() {
        val ownConnected = ConnectedWifiInfo(
            ssid = "KosKu",
            bssid = "aa:bb:cc:dd:ee:01",
            rssiDbm = -52,
            linkSpeedMbps = 144,
            frequencyMhz = 2462,
            channel = 11,
            band = WifiBand.BAND_24_GHZ,
            channelWidthMhz = 20,
            securityType = "WPA2",
            gatewayIp = "192.168.1.1",
            ipAddress = "192.168.1.25"
        )

        val scan = listOf(
            ap("KosKu", "aa:bb:cc:dd:ee:01", -52, 2462, 11, 20),
            // Very weak distant neighbor on Ch 11 -> congestionScore < 10 while Ch 1 is 0
            ap("JauhBanget", "33:33:33:33:33:01", -86, 2462, 11, 20)
        )

        val result = ChannelAnalyzer.analyze(scan, WifiBand.BAND_24_GHZ, ownConnected)
        val ch11Score = result.scores.first { it.channel == 11 }.congestionScore
        assertTrue(ch11Score in 1..9)
        assertEquals(11, result.recommendedChannel)
        assertEquals("Channel 11 Sudah Optimal", result.recommendationTitle)
    }

    @Test
    fun `genuine congestion on Ch 11 recommends switching to empty Ch 1`() {
        val ownConnected = ConnectedWifiInfo(
            ssid = "KosKu",
            bssid = "aa:bb:cc:dd:ee:01",
            rssiDbm = -55,
            linkSpeedMbps = 144,
            frequencyMhz = 2462,
            channel = 11,
            band = WifiBand.BAND_24_GHZ,
            channelWidthMhz = 20,
            securityType = "WPA2",
            gatewayIp = "192.168.1.1",
            ipAddress = "192.168.1.25"
        )

        val scan = listOf(
            ap("KosKu", "aa:bb:cc:dd:ee:01", -55, 2462, 11, 20),
            ap("TetanggaKuat1", "44:44:44:44:44:01", -52, 2462, 11, 20),
            ap("TetanggaKuat2", "44:44:44:44:44:02", -58, 2462, 11, 20)
        )

        val result = ChannelAnalyzer.analyze(scan, WifiBand.BAND_24_GHZ, ownConnected)
        assertEquals(1, result.recommendedChannel)
        assertEquals("Saran Terbaik: Pindah ke Channel 1", result.recommendationTitle)
    }

    private fun ap(
        ssid: String,
        bssid: String,
        rssi: Int,
        freq: Int,
        ch: Int,
        width: Int,
        band: WifiBand = WifiBand.BAND_24_GHZ
    ) = ScannedWifiAp(
        ssid = ssid,
        bssid = bssid,
        rssiDbm = rssi,
        frequencyMhz = freq,
        channel = ch,
        band = band,
        channelWidthMhz = width,
        securityType = "WPA2",
        isConnected = false
    )
}
