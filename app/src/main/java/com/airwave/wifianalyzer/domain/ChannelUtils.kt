package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.domain.model.WifiBand
import java.util.Locale

object ChannelUtils {

    fun frequencyToBand(frequencyMhz: Int): WifiBand = when (frequencyMhz) {
        in 2400..2500 -> WifiBand.BAND_24_GHZ
        in 4900..5900 -> WifiBand.BAND_5_GHZ
        in 5925..7125 -> WifiBand.BAND_6_GHZ
        else -> WifiBand.UNKNOWN
    }

    fun frequencyToChannel(frequencyMhz: Int): Int = when {
        frequencyMhz == 2484 -> 14
        frequencyMhz in 2412..2472 -> (frequencyMhz - 2412) / 5 + 1
        frequencyMhz in 5160..5885 -> (frequencyMhz - 5000) / 5
        frequencyMhz == 5935 -> 2
        frequencyMhz in 5955..7115 -> (frequencyMhz - 5950) / 5
        else -> 0
    }

    /**
     * Converts RSSI (-100 dBm .. -35 dBm) into a 0..100 visual percentage.
     */
    fun rssiToPercent(rssiDbm: Int): Int {
        val clamped = rssiDbm.coerceIn(-100, -35)
        return ((clamped + 100) * 100) / 65
    }

    /**
     * Maps RSSI dBm to semantic network status matching the UI specification:
     * > -65 dBm -> GOOD, -75..-65 dBm -> MODERATE, < -75 dBm -> WEAK.
     */
    fun rssiToQuality(rssiDbm: Int): SignalQuality = when {
        rssiDbm > -65 -> SignalQuality.GOOD
        rssiDbm >= -75 -> SignalQuality.MODERATE
        else -> SignalQuality.WEAK
    }

    fun isDfs5GhzChannel(channel: Int): Boolean = channel in 52..144

    fun centerChannelFromFreq(
        centerFreq0Mhz: Int,
        primaryChannel: Int,
        band: WifiBand
    ): Float = if (band == WifiBand.BAND_24_GHZ && centerFreq0Mhz in 2412..2472) {
        (centerFreq0Mhz - 2412) / 5f + 1f
    } else {
        primaryChannel.toFloat()
    }

    fun channelWidthLabel(widthMhz: Int): String = when {
        widthMhz >= 320 -> "320 MHz"
        widthMhz >= 160 -> "160 MHz"
        widthMhz >= 80 -> "80 MHz"
        widthMhz >= 40 -> "40 MHz"
        else -> "20 MHz"
    }

    fun bandShortLabel(band: WifiBand): String = when (band) {
        WifiBand.BAND_24_GHZ -> "2.4G"
        WifiBand.BAND_5_GHZ -> "5G"
        WifiBand.BAND_6_GHZ -> "6G"
        WifiBand.UNKNOWN -> "WiFi"
    }

    /** Download throughput (Mbps) -> semantic quality. HD streaming needs ~10 Mbps. */
    fun downloadToQuality(mbps: Double): SignalQuality = when {
        mbps >= 25.0 -> SignalQuality.GOOD
        mbps >= 10.0 -> SignalQuality.MODERATE
        else -> SignalQuality.WEAK
    }

    /** Upload throughput (Mbps) -> semantic quality. Video calls need ~5 Mbps up. */
    fun uploadToQuality(mbps: Double): SignalQuality = when {
        mbps >= 10.0 -> SignalQuality.GOOD
        mbps >= 5.0 -> SignalQuality.MODERATE
        else -> SignalQuality.WEAK
    }

    /** TCP connect latency to the speed-test server (null = probe failed) -> quality. */
    fun tcpLatencyToQuality(latencyMs: Double?): SignalQuality = when {
        latencyMs == null -> SignalQuality.MODERATE
        latencyMs <= 40.0 -> SignalQuality.GOOD
        latencyMs <= 90.0 -> SignalQuality.MODERATE
        else -> SignalQuality.WEAK
    }

    fun parseSecurityFromCapabilities(capabilities: String): String {
        val upper = capabilities.uppercase(Locale.ROOT)
        val hasSae = upper.contains("SAE") || upper.contains("WPA3")
        val hasPskOrEap = upper.contains("PSK") || upper.contains("WPA2") || upper.contains("EAP")
        return when {
            hasSae && hasPskOrEap -> "WPA2/WPA3"
            hasSae -> "WPA3"
            upper.contains("OWE") && !hasPskOrEap -> "OWE (Enhanced Open)"
            upper.contains("WPA2") || upper.contains("RSN") -> "WPA2"
            upper.contains("WPA") -> "WPA"
            upper.contains("WEP") -> "WEP"
            else -> "Open"
        }
    }
}
