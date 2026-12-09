package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.domain.model.WifiBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChannelUtilsTest {

    @Test
    fun `frequencyToChannel maps 2_4 GHz and 5 GHz accurately`() {
        assertEquals(1, ChannelUtils.frequencyToChannel(2412))
        assertEquals(6, ChannelUtils.frequencyToChannel(2437))
        assertEquals(11, ChannelUtils.frequencyToChannel(2462))
        assertEquals(13, ChannelUtils.frequencyToChannel(2472))
        assertEquals(14, ChannelUtils.frequencyToChannel(2484))

        assertEquals(36, ChannelUtils.frequencyToChannel(5180))
        assertEquals(44, ChannelUtils.frequencyToChannel(5220))
        assertEquals(149, ChannelUtils.frequencyToChannel(5745))
        assertEquals(165, ChannelUtils.frequencyToChannel(5825))
    }

    @Test
    fun `frequencyToBand identifies bands accurately`() {
        assertEquals(WifiBand.BAND_24_GHZ, ChannelUtils.frequencyToBand(2437))
        assertEquals(WifiBand.BAND_5_GHZ, ChannelUtils.frequencyToBand(5180))
        assertEquals(WifiBand.BAND_6_GHZ, ChannelUtils.frequencyToBand(5955))
        assertEquals(WifiBand.UNKNOWN, ChannelUtils.frequencyToBand(900))
    }

    @Test
    fun `6 GHz channels and 320 MHz width are mapped`() {
        assertEquals(1, ChannelUtils.frequencyToChannel(5955))
        assertEquals(37, ChannelUtils.frequencyToChannel(6135))
        assertEquals(233, ChannelUtils.frequencyToChannel(7115))
        assertEquals("320 MHz", ChannelUtils.channelWidthLabel(320))
        assertEquals("6G", ChannelUtils.bandShortLabel(WifiBand.BAND_6_GHZ))
    }

    @Test
    fun `rssiToQuality follows UI specification thresholds`() {
        assertEquals(SignalQuality.GOOD, ChannelUtils.rssiToQuality(-58))
        assertEquals(SignalQuality.GOOD, ChannelUtils.rssiToQuality(-64))
        assertEquals(SignalQuality.MODERATE, ChannelUtils.rssiToQuality(-65))
        assertEquals(SignalQuality.MODERATE, ChannelUtils.rssiToQuality(-75))
        assertEquals(SignalQuality.WEAK, ChannelUtils.rssiToQuality(-76))
        assertEquals(SignalQuality.WEAK, ChannelUtils.rssiToQuality(-90))
    }

    @Test
    fun `rssiToPercent clamps cleanly between 0 and 100`() {
        assertEquals(0, ChannelUtils.rssiToPercent(-110))
        assertEquals(0, ChannelUtils.rssiToPercent(-100))
        assertEquals(100, ChannelUtils.rssiToPercent(-35))
        assertEquals(100, ChannelUtils.rssiToPercent(-20))
        assertTrue(ChannelUtils.rssiToPercent(-65) in 45..60)
    }

    @Test
    fun `isDfs5GhzChannel detects DFS range`() {
        assertFalse(ChannelUtils.isDfs5GhzChannel(36))
        assertTrue(ChannelUtils.isDfs5GhzChannel(52))
        assertTrue(ChannelUtils.isDfs5GhzChannel(100))
        assertFalse(ChannelUtils.isDfs5GhzChannel(149))
    }

    @Test
    fun `parseSecurityFromCapabilities classifies WPA variants`() {
        assertEquals("WPA2/WPA3", ChannelUtils.parseSecurityFromCapabilities("[WPA2-PSK-CCMP][RSN-PSK+SAE-CCMP][ESS]"))
        assertEquals("WPA3", ChannelUtils.parseSecurityFromCapabilities("[RSN-SAE-CCMP][ESS]"))
        assertEquals("WPA2", ChannelUtils.parseSecurityFromCapabilities("[WPA2-PSK-CCMP][ESS]"))
        assertEquals("Open", ChannelUtils.parseSecurityFromCapabilities("[ESS]"))
    }

    @Test
    fun `download and upload throughput map to semantic quality`() {
        assertEquals(SignalQuality.GOOD, ChannelUtils.downloadToQuality(48.0))
        assertEquals(SignalQuality.GOOD, ChannelUtils.downloadToQuality(25.0))
        assertEquals(SignalQuality.MODERATE, ChannelUtils.downloadToQuality(24.9))
        assertEquals(SignalQuality.MODERATE, ChannelUtils.downloadToQuality(10.0))
        assertEquals(SignalQuality.WEAK, ChannelUtils.downloadToQuality(9.9))
        assertEquals(SignalQuality.WEAK, ChannelUtils.downloadToQuality(0.0))

        assertEquals(SignalQuality.GOOD, ChannelUtils.uploadToQuality(12.0))
        assertEquals(SignalQuality.GOOD, ChannelUtils.uploadToQuality(10.0))
        assertEquals(SignalQuality.MODERATE, ChannelUtils.uploadToQuality(6.0))
        assertEquals(SignalQuality.WEAK, ChannelUtils.uploadToQuality(3.0))
    }

    @Test
    fun `TCP latency maps to semantic quality and tolerates a failed probe`() {
        assertEquals(SignalQuality.GOOD, ChannelUtils.tcpLatencyToQuality(35.0))
        assertEquals(SignalQuality.GOOD, ChannelUtils.tcpLatencyToQuality(40.0))
        assertEquals(SignalQuality.MODERATE, ChannelUtils.tcpLatencyToQuality(70.0))
        assertEquals(SignalQuality.MODERATE, ChannelUtils.tcpLatencyToQuality(90.0))
        assertEquals(SignalQuality.WEAK, ChannelUtils.tcpLatencyToQuality(150.0))
        assertEquals(SignalQuality.MODERATE, ChannelUtils.tcpLatencyToQuality(null))
    }
}
