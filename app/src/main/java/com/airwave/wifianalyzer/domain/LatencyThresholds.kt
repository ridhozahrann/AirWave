package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.SignalQuality

/**
 * Single source of truth for latency, jitter, packet loss, and DNS thresholds
 * shared across [LatencyStatsCalculator], [PlainLanguageAdvisor], and the UI.
 */
object LatencyThresholds {

    const val GATEWAY_GOOD_MAX_MS = 15.0
    const val GATEWAY_MODERATE_MAX_MS = 30.0

    const val INTERNET_GOOD_MAX_MS = 50.0
    const val INTERNET_MODERATE_MAX_MS = 90.0

    const val JITTER_GOOD_MAX_MS = 10.0
    const val JITTER_MODERATE_MAX_MS = 22.0

    const val LOSS_MODERATE_MAX_PERCENT = 14

    const val DNS_GOOD_MAX_MS = 60.0
    const val DNS_MODERATE_MAX_MS = 150.0

    fun gatewayPingQuality(gatewayPingMs: Double?, internetPingMs: Double?): SignalQuality = when {
        gatewayPingMs == null && internetPingMs != null -> SignalQuality.MODERATE
        gatewayPingMs == null -> SignalQuality.WEAK
        gatewayPingMs <= GATEWAY_GOOD_MAX_MS -> SignalQuality.GOOD
        gatewayPingMs <= GATEWAY_MODERATE_MAX_MS -> SignalQuality.MODERATE
        else -> SignalQuality.WEAK
    }

    fun internetPingQuality(internetPingMs: Double?): SignalQuality = when {
        internetPingMs == null -> SignalQuality.WEAK
        internetPingMs <= INTERNET_GOOD_MAX_MS -> SignalQuality.GOOD
        internetPingMs <= INTERNET_MODERATE_MAX_MS -> SignalQuality.MODERATE
        else -> SignalQuality.WEAK
    }

    fun jitterQuality(jitterMs: Double?): SignalQuality = when {
        jitterMs == null -> SignalQuality.MODERATE
        jitterMs <= JITTER_GOOD_MAX_MS -> SignalQuality.GOOD
        jitterMs <= JITTER_MODERATE_MAX_MS -> SignalQuality.MODERATE
        else -> SignalQuality.WEAK
    }

    fun dnsLookupQuality(dnsMs: Double?): SignalQuality = when {
        dnsMs == null -> SignalQuality.MODERATE
        dnsMs <= DNS_GOOD_MAX_MS -> SignalQuality.GOOD
        dnsMs <= DNS_MODERATE_MAX_MS -> SignalQuality.MODERATE
        else -> SignalQuality.WEAK
    }

    fun effectivePacketLoss(result: LatencyProbeResult): Int =
        if (result.gatewayBlockedProbes) {
            result.internetLossPercent
        } else {
            maxOf(result.gatewayLossPercent, result.internetLossPercent)
        }

    fun packetLossQuality(result: LatencyProbeResult): SignalQuality {
        val loss = effectivePacketLoss(result)
        return when {
            loss == 0 -> SignalQuality.GOOD
            loss <= LOSS_MODERATE_MAX_PERCENT -> SignalQuality.MODERATE
            else -> SignalQuality.WEAK
        }
    }
}
