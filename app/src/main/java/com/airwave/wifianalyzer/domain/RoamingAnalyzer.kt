package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.RoamingSuggestion
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp

/**
 * Detects "sticky client" conditions: the phone stays attached to a weak access point
 * even though another BSSID of the same SSID is substantially stronger.
 */
object RoamingAnalyzer {

    private const val WEAK_RSSI_THRESHOLD_DBM = -70
    private const val MINIMUM_GAIN_DB = 8

    fun suggest(
        connected: ConnectedWifiInfo?,
        networks: List<ScannedWifiAp>
    ): RoamingSuggestion? {
        if (connected == null) return null
        if (connected.rssiDbm > WEAK_RSSI_THRESHOLD_DBM) return null
        if (connected.ssid.startsWith("Wi-Fi Terhubung")) return null
        if (connected.ssid == "(SSID Tersembunyi)") return null

        val currentBssid = connected.bssid
        val better = networks
            .asSequence()
            .filter { it.channel > 0 && !it.isConnected }
            .filter { it.ssid.equals(connected.ssid, ignoreCase = true) }
            .filter { currentBssid == null || !it.bssid.equals(currentBssid, ignoreCase = true) }
            .maxByOrNull { it.rssiDbm }
            ?: return null

        val gain = better.rssiDbm - connected.rssiDbm
        if (gain < MINIMUM_GAIN_DB) return null

        return RoamingSuggestion(
            ssid = connected.ssid,
            currentRssiDbm = connected.rssiDbm,
            betterRssiDbm = better.rssiDbm,
            betterBssid = better.bssid,
            betterBand = better.band,
            gainDb = gain
        )
    }
}
