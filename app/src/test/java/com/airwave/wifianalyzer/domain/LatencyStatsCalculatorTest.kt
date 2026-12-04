package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.SignalQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LatencyStatsCalculatorTest {

    @Test
    fun `computeSummary reports GOOD when gateway and internet are fast with zero loss`() {
        val result = LatencyStatsCalculator.computeSummary(
            gatewaySamplesMs = listOf(3.0, 4.0, 3.5, 4.5, 3.0),
            internetSamplesMs = listOf(22.0, 24.0, 23.0, 25.0, 24.0, 23.0),
            dnsTarget = "1.1.1.1",
            timestampMillis = 1000L
        )

        assertEquals(SignalQuality.GOOD, result.status)
        assertEquals(0, result.gatewayLossPercent)
        assertEquals(0, result.internetLossPercent)
        assertNotNull(result.gatewayPingMs)
        assertNotNull(result.internetJitterMs)
        assertTrue(result.internetJitterMs!! < 5.0)
    }

    @Test
    fun `computeSummary identifies local Wi-Fi issue when gateway fails`() {
        val result = LatencyStatsCalculator.computeSummary(
            gatewaySamplesMs = listOf(null, null, null, 80.0, null),
            internetSamplesMs = listOf(null, null, null, null, null, null),
            dnsTarget = "1.1.1.1",
            timestampMillis = 1000L
        )

        assertEquals(SignalQuality.WEAK, result.status)
        assertEquals(80, result.gatewayLossPercent)
        assertTrue(result.summary.contains("router", ignoreCase = true))
    }

    @Test
    fun `computeSummary distinguishes healthy Wi-Fi from slow internet`() {
        val result = LatencyStatsCalculator.computeSummary(
            gatewaySamplesMs = listOf(2.5, 3.0, 2.8, 3.1, 2.6),
            internetSamplesMs = listOf(140.0, 195.0, 110.0, null, 180.0, 125.0),
            dnsTarget = "1.1.1.1",
            timestampMillis = 1000L
        )

        assertEquals(SignalQuality.MODERATE, result.status)
        assertTrue(result.summary.contains("Wi-Fi ke router lancar", ignoreCase = true))
        assertTrue(result.internetLossPercent > 0)
    }

    @Test
    fun `gateway that blocks probes is not blamed when internet still works`() {
        val result = LatencyStatsCalculator.computeSummary(
            gatewaySamplesMs = listOf(null, null, null, null, null),
            internetSamplesMs = listOf(21.0, 23.0, 22.0, 24.0, 21.0, 22.0),
            dnsTarget = "1.1.1.1",
            timestampMillis = 1000L
        )

        assertEquals(SignalQuality.MODERATE, result.status)
        assertTrue(result.summary.contains("internet", ignoreCase = true))
        assertTrue(result.detailAdvice.contains("memblokir", ignoreCase = true))
        assertFalse(result.summary.contains("Koneksi dari HP ke router bermasalah", ignoreCase = true))
    }

    @Test
    fun `gateway blocking probes plus dead internet is still reported as a problem`() {
        val result = LatencyStatsCalculator.computeSummary(
            gatewaySamplesMs = listOf(null, null, null, null, null),
            internetSamplesMs = listOf(null, null, null, null, null, null),
            dnsTarget = "1.1.1.1",
            timestampMillis = 1000L
        )

        assertEquals(SignalQuality.WEAK, result.status)
        assertTrue(result.summary.contains("internet", ignoreCase = true))
    }

    @Test
    fun `calculateJitter computes mean consecutive absolute difference`() {
        val jitter = LatencyStatsCalculator.calculateJitter(listOf(10.0, 14.0, 12.0, 18.0))
        // diffs: |14-10|=4, |12-14|=2, |18-12|=6 -> avg = 4.0
        assertEquals(4.0, jitter!!, 0.001)
        assertNull(LatencyStatsCalculator.calculateJitter(emptyList()))
    }
}
