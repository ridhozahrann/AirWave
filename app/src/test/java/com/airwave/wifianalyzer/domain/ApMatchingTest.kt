package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.WifiBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ApMatchingTest {

    @Test
    fun `picks the same-SSID AP whose RSSI is closest to the connected one`() {
        val connected = connected(rssi = -55)
        val scan = listOf(
            ap("KosKu", "aa:aa:aa:aa:aa:01", -80),
            ap("KosKu", "aa:aa:aa:aa:aa:02", -57),
            ap("KosKu", "aa:aa:aa:aa:aa:03", -70)
        )

        assertEquals(1, ApMatching.findConnectedFallbackIndex(scan, connected))
    }

    @Test
    fun `rejects a candidate whose RSSI is far from the connected value`() {
        // Without this tolerance a random neighbour on the same channel could
        // be badged as "ANDA" and excluded from the interference score.
        val connected = connected(rssi = -50)
        val scan = listOf(ap("KosKu", "aa:aa:aa:aa:aa:01", -85))

        assertNull(ApMatching.findConnectedFallbackIndex(scan, connected))
    }

    @Test
    fun `accepts a candidate right at the RSSI tolerance boundary`() {
        val connected = connected(rssi = -50)
        val scan = listOf(
            ap("KosKu", "aa:aa:aa:aa:aa:01", -50 - ApMatching.RSSI_MATCH_TOLERANCE_DB)
        )

        assertEquals(0, ApMatching.findConnectedFallbackIndex(scan, connected))
    }

    @Test
    fun `ignores APs with a different SSID, band, or channel`() {
        val connected = connected(rssi = -55)
        val scan = listOf(
            ap("Tetangga", "aa:aa:aa:aa:aa:01", -55),
            ap("KosKu", "aa:aa:aa:aa:aa:02", -55, channel = 1),
            ap(
                "KosKu", "aa:aa:aa:aa:aa:03", -55,
                channel = 36, band = WifiBand.BAND_5_GHZ
            )
        )

        assertNull(ApMatching.findConnectedFallbackIndex(scan, connected))
    }

    @Test
    fun `matches the SSID case-insensitively`() {
        val connected = connected(rssi = -55, ssid = "KosKu")
        val scan = listOf(ap("kOSKu", "aa:aa:aa:aa:aa:01", -56))

        assertEquals(0, ApMatching.findConnectedFallbackIndex(scan, connected))
    }

    @Test
    fun `returns null for an empty scan`() {
        assertNull(ApMatching.findConnectedFallbackIndex(emptyList(), connected(rssi = -55)))
    }

    private fun connected(rssi: Int, ssid: String = "KosKu") = ConnectedWifiInfo(
        ssid = ssid,
        bssid = null,
        rssiDbm = rssi,
        linkSpeedMbps = 144,
        frequencyMhz = 2437,
        channel = 6,
        band = WifiBand.BAND_24_GHZ,
        channelWidthMhz = 20,
        securityType = "WPA2",
        gatewayIp = "192.168.1.1",
        ipAddress = "192.168.1.25"
    )

    private fun ap(
        ssid: String,
        bssid: String,
        rssi: Int,
        channel: Int = 6,
        band: WifiBand = WifiBand.BAND_24_GHZ
    ) = ScannedWifiAp(
        ssid = ssid,
        bssid = bssid,
        rssiDbm = rssi,
        frequencyMhz = if (band == WifiBand.BAND_5_GHZ) 5180 else 2437,
        channel = channel,
        band = band,
        channelWidthMhz = 20,
        securityType = "WPA2",
        isConnected = false
    )
}
