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

    @Test
    fun `6 GHz excludes own AP and avoids a congested channel`() {
        val ownConnected = ConnectedWifiInfo(
            ssid = "Home6E",
            bssid = "aa:bb:cc:dd:ee:11",
            rssiDbm = -55,
            linkSpeedMbps = 1200,
            frequencyMhz = 6135,
            channel = 37,
            band = WifiBand.BAND_6_GHZ,
            channelWidthMhz = 160,
            securityType = "WPA3",
            gatewayIp = "192.168.1.1",
            ipAddress = "192.168.1.25"
        )

        val scan = listOf(
            ap("Home6E", "aa:bb:cc:dd:ee:11", -55, 6135, 37, 160, WifiBand.BAND_6_GHZ),
            ap("Tetangga6G", "55:55:55:55:55:01", -50, 6135, 37, 160, WifiBand.BAND_6_GHZ)
        )

        val result = ChannelAnalyzer.analyze(scan, WifiBand.BAND_6_GHZ, ownConnected)
        assertTrue(result.recommendedChannel != null)
        assertTrue(result.recommendedChannel != 37)
        assertEquals(2, result.networksInBand.size)
    }

    @Test
    fun `empty scan reports no data instead of a fake recommendation`() {
        val result = ChannelAnalyzer.analyze(emptyList(), WifiBand.BAND_5_GHZ, null)
        assertEquals("Belum Ada Data Pindai", result.recommendationTitle)
        assertTrue(result.recommendedChannel == null)
    }

    @Test
    fun `PSC helper only accepts the 6 GHz preferred scanning channels`() {
        listOf(5, 21, 37, 69, 133, 229).forEach { channel ->
            assertTrue("$channel should be PSC", ChannelAnalyzer.isPsc6GhzChannel(channel))
        }
        listOf(1, 9, 13, 33, 233).forEach { channel ->
            assertTrue("$channel should not be PSC", !ChannelAnalyzer.isPsc6GhzChannel(channel))
        }
    }

    @Test
    fun `6 GHz recommendation stays on a PSC channel`() {
        val ownConnected = ConnectedWifiInfo(
            ssid = "Home6E",
            bssid = "aa:bb:cc:dd:ee:11",
            rssiDbm = -55,
            linkSpeedMbps = 1200,
            frequencyMhz = 6135,
            channel = 37,
            band = WifiBand.BAND_6_GHZ,
            channelWidthMhz = 160,
            securityType = "WPA3",
            gatewayIp = "192.168.1.1",
            ipAddress = "192.168.1.25"
        )

        val scan = listOf(
            ap("Home6E", "aa:bb:cc:dd:ee:11", -55, 6135, 37, 160, WifiBand.BAND_6_GHZ),
            ap("Tetangga6G", "55:55:55:55:55:01", -50, 6135, 37, 160, WifiBand.BAND_6_GHZ)
        )

        val result = ChannelAnalyzer.analyze(scan, WifiBand.BAND_6_GHZ, ownConnected)
        val recommended = result.recommendedChannel
        assertTrue(recommended != null)
        assertTrue(
            "recommended channel $recommended is not PSC",
            ChannelAnalyzer.isPsc6GhzChannel(recommended!!)
        )
    }

    @Test
    fun `2_4 GHz warns to move bands when 1, 6 and 11 are all crowded`() {
        val scan = listOf(
            ap("Tetangga1a", "66:66:66:66:66:01", -40, 2412, 1, 20),
            ap("Tetangga1b", "66:66:66:66:66:02", -42, 2412, 1, 20),
            ap("Tetangga1c", "66:66:66:66:66:03", -44, 2412, 1, 20),
            ap("Tetangga6a", "66:66:66:66:66:04", -40, 2437, 6, 20),
            ap("Tetangga6b", "66:66:66:66:66:05", -42, 2437, 6, 20),
            ap("Tetangga6c", "66:66:66:66:66:06", -44, 2437, 6, 20),
            ap("Tetangga11a", "66:66:66:66:66:07", -40, 2462, 11, 20),
            ap("Tetangga11b", "66:66:66:66:66:08", -42, 2462, 11, 20),
            ap("Tetangga11c", "66:66:66:66:66:09", -44, 2462, 11, 20)
        )

        val result = ChannelAnalyzer.analyze(scan, WifiBand.BAND_24_GHZ, null)
        assertTrue(
            "expected crowded warning, got ${result.warnings.map { it.title }}",
            result.warnings.any { it.title == "2.4 GHz Sangat Padat" }
        )
    }

    @Test
    fun `6 GHz non-PSC connected channel recommends switching to a PSC channel and emits warning`() {
        val ownNonPsc = ConnectedWifiInfo(
            ssid = "Home6E",
            bssid = "aa:bb:cc:dd:ee:11",
            rssiDbm = -55,
            linkSpeedMbps = 1200,
            frequencyMhz = 5955,
            channel = 1, // Non-PSC
            band = WifiBand.BAND_6_GHZ,
            channelWidthMhz = 20,
            securityType = "WPA3",
            gatewayIp = "192.168.1.1",
            ipAddress = "192.168.1.25"
        )
        val scan = listOf(
            ap("Home6E", "aa:bb:cc:dd:ee:11", -55, 5955, 1, 20, WifiBand.BAND_6_GHZ)
        )

        val result = ChannelAnalyzer.analyze(scan, WifiBand.BAND_6_GHZ, ownNonPsc)
        assertTrue(result.recommendedChannel != null)
        assertTrue(ChannelAnalyzer.isPsc6GhzChannel(result.recommendedChannel!!))
        assertTrue(result.warnings.any { it.title.contains("Non-PSC", ignoreCase = true) })
    }

    @Test
    fun `6 GHz overlap treats orthogonal 20 MHz channels lightly and models 160 MHz bonded block`() {
        // Adjacent 20 MHz channels in 6 GHz (Ch 1 vs Ch 5) are orthogonal
        assertTrue(ChannelAnalyzer.overlapFactor6Ghz(5, 1, 20) <= 0.15)
        // Primary Ch 37 at 160 MHz bonds block idx 8..15 (Ch 33..61), not Ch 69
        assertEquals(0.90, ChannelAnalyzer.overlapFactor6Ghz(45, 37, 160), 0.001)
        assertEquals(0.0, ChannelAnalyzer.overlapFactor6Ghz(69, 37, 160), 0.001)
    }

    @Test
    fun `6 GHz chart retains connected channel when more than 20 channels are detected`() {
        val ownConnected = ConnectedWifiInfo(
            ssid = "Home6E",
            bssid = "aa:bb:cc:dd:ee:11",
            rssiDbm = -55,
            linkSpeedMbps = 1200,
            frequencyMhz = 5955,
            channel = 1,
            band = WifiBand.BAND_6_GHZ,
            channelWidthMhz = 20,
            securityType = "WPA3",
            gatewayIp = "192.168.1.1",
            ipAddress = "192.168.1.25"
        )
        val scan = (1..25).map { idx ->
            val ch = 1 + idx * 4
            ap("AP$idx", "77:77:77:77:77:${idx.toString().padStart(2, '0')}", -60, 5950 + ch * 5, ch, 20, WifiBand.BAND_6_GHZ)
        } + ap("Home6E", "aa:bb:cc:dd:ee:11", -55, 5955, 1, 20, WifiBand.BAND_6_GHZ)

        val result = ChannelAnalyzer.analyze(scan, WifiBand.BAND_6_GHZ, ownConnected)
        assertTrue(result.scores.size <= 20)
        assertTrue(result.scores.any { it.channel == 1 })
        assertTrue(result.scores.any { it.channel == result.recommendedChannel })
    }

    @Test
    fun `2_4 GHz 40 MHz AP with centerFreq0 models asymmetric overlap accurately`() {
        // Primary Ch 1 bonded with Ch 5 has centerFreq0 = 2422 MHz (Ch 3)
        val factorOnCh5 = ChannelAnalyzer.overlapFactor24Ghz(5, 1, 40, apCenterFreq0Mhz = 2422)
        val factorOnCh11 = ChannelAnalyzer.overlapFactor24Ghz(11, 1, 40, apCenterFreq0Mhz = 2422)
        assertEquals(1.0, factorOnCh5, 0.001)
        assertEquals(0.0, factorOnCh11, 0.001)
    }

    @Test
    fun `security warnings flag Open Wi-Fi and open evil-twin clones`() {
        val openConnected = ConnectedWifiInfo(
            ssid = "CafeGratis",
            bssid = "aa:bb:cc:dd:ee:01",
            rssiDbm = -55,
            linkSpeedMbps = 144,
            frequencyMhz = 2412,
            channel = 1,
            band = WifiBand.BAND_24_GHZ,
            channelWidthMhz = 20,
            securityType = "Open",
            gatewayIp = "192.168.1.1",
            ipAddress = "192.168.1.25"
        )
        val openRes = ChannelAnalyzer.analyze(
            listOf(ap("CafeGratis", "aa:bb:cc:dd:ee:01", -55, 2412, 1, 20)),
            WifiBand.BAND_24_GHZ,
            openConnected
        )
        assertTrue(openRes.warnings.any { it.title.contains("Keamanan Wi-Fi Lemah") })

        val wpa2Connected = openConnected.copy(ssid = "KantorAman", securityType = "WPA2")
        val cloneRes = ChannelAnalyzer.analyze(
            listOf(
                ap("KantorAman", "aa:bb:cc:dd:ee:01", -55, 2412, 1, 20),
                ScannedWifiAp(
                    ssid = "KantorAman",
                    bssid = "99:99:99:99:99:99",
                    rssiDbm = -50,
                    frequencyMhz = 2412,
                    channel = 1,
                    band = WifiBand.BAND_24_GHZ,
                    channelWidthMhz = 20,
                    securityType = "Open",
                    isConnected = false
                )
            ),
            WifiBand.BAND_24_GHZ,
            wpa2Connected
        )
        assertTrue(cloneRes.warnings.any { it.title.contains("Duplikat Tanpa Sandi") })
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
