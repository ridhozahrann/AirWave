package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.WifiBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RoamingAnalyzerTest {

    @Test
    fun `suggests a stronger same-SSID access point when the current one is weak`() {
        val connected = connected("Rumah", "aa:bb:cc:dd:ee:01", -78)

        val suggestion = RoamingAnalyzer.suggest(
            connected = connected,
            networks = listOf(
                ap("Rumah", "aa:bb:cc:dd:ee:01", -78, 5180, 36, WifiBand.BAND_5_GHZ),
                ap("Rumah", "aa:bb:cc:dd:ee:02", -58, 5745, 149, WifiBand.BAND_5_GHZ)
            )
        )

        assertNotNull(suggestion)
        assertEquals(-78, suggestion!!.currentRssiDbm)
        assertEquals(-58, suggestion.betterRssiDbm)
        assertEquals(20, suggestion.gainDb)
    }

    @Test
    fun `does not suggest roaming while the current signal is still good`() {
        val connected = connected("Rumah", "aa:bb:cc:dd:ee:01", -60)

        val suggestion = RoamingAnalyzer.suggest(
            connected = connected,
            networks = listOf(
                ap("Rumah", "aa:bb:cc:dd:ee:02", -48, 5180, 36, WifiBand.BAND_5_GHZ)
            )
        )

        assertNull(suggestion)
    }

    @Test
    fun `ignores same SSID when the gain is too small to matter`() {
        val connected = connected("Rumah", "aa:bb:cc:dd:ee:01", -76)

        val suggestion = RoamingAnalyzer.suggest(
            connected = connected,
            networks = listOf(
                ap("Rumah", "aa:bb:cc:dd:ee:02", -70, 5180, 36, WifiBand.BAND_5_GHZ)
            )
        )

        assertNull(suggestion)
    }

    private fun connected(ssid: String, bssid: String, rssi: Int) = ConnectedWifiInfo(
        ssid = ssid,
        bssid = bssid,
        rssiDbm = rssi,
        linkSpeedMbps = 144,
        frequencyMhz = 5180,
        channel = 36,
        band = WifiBand.BAND_5_GHZ,
        channelWidthMhz = 80,
        securityType = "WPA2",
        gatewayIp = "192.168.1.1",
        ipAddress = "192.168.1.20"
    )

    private fun ap(
        ssid: String,
        bssid: String,
        rssi: Int,
        freq: Int,
        ch: Int,
        band: WifiBand
    ) = ScannedWifiAp(
        ssid = ssid,
        bssid = bssid,
        rssiDbm = rssi,
        frequencyMhz = freq,
        channel = ch,
        band = band,
        channelWidthMhz = 80,
        securityType = "WPA2",
        isConnected = false
    )
}
