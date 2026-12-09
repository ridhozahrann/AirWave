package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.domain.model.WifiBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityAnalyzerTest {

    @Test
    fun `open connected network produces a weak warning`() {
        val warnings = SecurityAnalyzer.analyze(emptyList(), connected(security = "Open"))

        assertEquals(1, warnings.size)
        assertEquals(SignalQuality.WEAK, warnings.first().severity)
        assertTrue(warnings.first().title.contains("terbuka"))
    }

    @Test
    fun `WEP connected network warns about the obsolete cipher`() {
        val warnings = SecurityAnalyzer.analyze(emptyList(), connected(security = "WEP"))

        assertTrue(
            warnings.any { it.message.contains("WEP") && it.severity == SignalQuality.WEAK }
        )
    }

    @Test
    fun `WPA1 gets a moderate warning while modern ciphers get none`() {
        assertTrue(
            SecurityAnalyzer.analyze(emptyList(), connected(security = "WPA"))
                .any { it.severity == SignalQuality.MODERATE }
        )
        assertEquals(0, SecurityAnalyzer.analyze(emptyList(), connected(security = "WPA2")).size)
        assertEquals(0, SecurityAnalyzer.analyze(emptyList(), connected(security = "WPA3")).size)
        // OWE is passwordless but still encrypted, so it must not be flagged.
        assertEquals(
            0,
            SecurityAnalyzer.analyze(emptyList(), connected(security = "OWE (Enhanced Open)")).size
        )
    }

    @Test
    fun `counts only insecure neighbours that are strong enough and not our own AP`() {
        val connectedInfo = connected(security = "WPA2", bssid = "aa:aa:aa:aa:aa:01")
        val scan = listOf(
            ap("KosKu", "aa:aa:aa:aa:aa:01", -40, security = "Open", isConnected = true),
            ap("Warung", "bb:bb:bb:bb:bb:01", -60, security = "Open"),
            ap("Lama", "cc:cc:cc:cc:cc:01", -70, security = "WEP"),
            // Below the strength threshold: not a realistic risk.
            ap("Jauh", "dd:dd:dd:dd:dd:01", SecurityAnalyzer.MIN_NEIGHBOUR_RSSI_DBM - 15, security = "Open")
        )

        val warnings = SecurityAnalyzer.analyze(scan, connectedInfo)

        assertEquals(1, warnings.size)
        val message = warnings.first().message
        assertTrue(message.contains("1 terbuka"))
        assertTrue(message.contains("1 WEP"))
    }

    @Test
    fun `no neighbour warning when every nearby network is secure`() {
        val scan = listOf(
            ap("TetanggaA", "bb:bb:bb:bb:bb:01", -55, security = "WPA2"),
            ap("TetanggaB", "cc:cc:cc:cc:cc:01", -65, security = "WPA3")
        )

        assertTrue(SecurityAnalyzer.analyze(scan, connected(security = "WPA3")).isEmpty())
    }

    @Test
    fun `connectedWarnings is empty for modern ciphers but flags Open`() {
        assertTrue(SecurityAnalyzer.connectedWarnings(connected(security = "WPA2")).isEmpty())
        assertEquals(1, SecurityAnalyzer.connectedWarnings(connected(security = "Open")).size)
        assertTrue(SecurityAnalyzer.connectedWarnings(null).isEmpty())
    }

    @Test
    fun `isInsecure only accepts Open and WEP case-insensitively`() {
        assertTrue(SecurityAnalyzer.isInsecure("Open"))
        assertTrue(SecurityAnalyzer.isInsecure("open"))
        assertTrue(SecurityAnalyzer.isInsecure("WEP"))
        assertTrue(!SecurityAnalyzer.isInsecure("WPA2"))
        assertTrue(!SecurityAnalyzer.isInsecure("OWE (Enhanced Open)"))
    }

    private fun connected(
        security: String,
        bssid: String? = "aa:aa:aa:aa:aa:01"
    ) = ConnectedWifiInfo(
        ssid = "KosKu",
        bssid = bssid,
        rssiDbm = -55,
        linkSpeedMbps = 144,
        frequencyMhz = 2437,
        channel = 6,
        band = WifiBand.BAND_24_GHZ,
        channelWidthMhz = 20,
        securityType = security,
        gatewayIp = "192.168.1.1",
        ipAddress = "192.168.1.25"
    )

    private fun ap(
        ssid: String,
        bssid: String,
        rssi: Int,
        security: String,
        isConnected: Boolean = false
    ) = ScannedWifiAp(
        ssid = ssid,
        bssid = bssid,
        rssiDbm = rssi,
        frequencyMhz = 2437,
        channel = 6,
        band = WifiBand.BAND_24_GHZ,
        channelWidthMhz = 20,
        securityType = security,
        isConnected = isConnected
    )
}
