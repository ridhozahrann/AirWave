package com.airwave.wifianalyzer.domain.model

/**
 * One completed Wi-Fi scan, kept so the app can show how the surrounding
 * airspace changed over time without re-running a scan.
 */
data class ScanHistoryEntry(
    val timestampMillis: Long,
    val apCount: Int,
    val connectedSsid: String?,
    val connectedRssiDbm: Int?,
    val connectedChannel: Int?
)
