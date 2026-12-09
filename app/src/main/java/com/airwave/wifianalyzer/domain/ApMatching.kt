package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import kotlin.math.abs

/**
 * Pure helpers for deciding which scanned entry belongs to the connected AP.
 * Kept out of the repository so the "ANDA" badge logic can be unit tested.
 */
object ApMatching {

    /** Max RSSI difference still accepted when guessing the connected AP. */
    const val RSSI_MATCH_TOLERANCE_DB = 12

    /**
     * Index of the scan entry that most likely is the connected AP when its
     * real BSSID is missing from the scan list (hidden or filtered AP), or
     * null when nothing matches closely enough.
     *
     * WifiInfo and ScanResult RSSI differ by only a few dB, so a same-SSID/
     * same-channel AP is only trusted when its RSSI is close to the connected
     * one. Without that guard an arbitrary neighbour on the same channel could
     * be badged as "ANDA" and would then be excluded from the interference
     * score as if it were our own AP.
     */
    fun findConnectedFallbackIndex(
        networks: List<ScannedWifiAp>,
        connected: ConnectedWifiInfo
    ): Int? = networks.indices
        .filter { idx ->
            val ap = networks[idx]
            ap.ssid.equals(connected.ssid, ignoreCase = true) &&
                ap.band == connected.band &&
                ap.channel == connected.channel
        }
        .minByOrNull { idx -> abs(networks[idx].rssiDbm - connected.rssiDbm) }
        ?.takeIf { idx -> abs(networks[idx].rssiDbm - connected.rssiDbm) <= RSSI_MATCH_TOLERANCE_DB }
}
