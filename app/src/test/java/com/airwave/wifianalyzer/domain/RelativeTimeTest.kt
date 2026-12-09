package com.airwave.wifianalyzer.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RelativeTimeTest {

    @Test
    fun `lastUpdated explains a missing timestamp`() {
        assertEquals(
            "Terakhir diperbarui: belum ada data pindai",
            RelativeTime.lastUpdated(0L, null, hasScanData = false)
        )
        assertEquals(
            "Terakhir diperbarui: waktu pindai tidak tersedia",
            RelativeTime.lastUpdated(0L, null, hasScanData = true)
        )
    }

    @Test
    fun `lastUpdated scales from seconds to hours`() {
        val now = 1_000_000_000L
        assertEquals(
            "Terakhir diperbarui: baru saja",
            RelativeTime.lastUpdated(now, now - 2_000L, hasScanData = true)
        )
        assertEquals(
            "Terakhir diperbarui: 30 detik lalu",
            RelativeTime.lastUpdated(now, now - 30_000L, hasScanData = true)
        )
        assertEquals(
            "Terakhir diperbarui: 5 menit lalu",
            RelativeTime.lastUpdated(now, now - 300_000L, hasScanData = true)
        )
        assertEquals(
            "Terakhir diperbarui: 3 jam lalu",
            RelativeTime.lastUpdated(now, now - 10_800_000L, hasScanData = true)
        )
    }

    @Test
    fun `lastUpdated never shows a negative age for a future timestamp`() {
        val now = 1_000_000_000L
        assertEquals(
            "Terakhir diperbarui: baru saja",
            RelativeTime.lastUpdated(now, now + 60_000L, hasScanData = true)
        )
    }

    @Test
    fun `age is null without a result and scales afterwards`() {
        val now = 1_000_000_000L
        assertNull(RelativeTime.age(now, null))
        assertEquals("baru saja", RelativeTime.age(now, now - 3_000L))
        assertEquals("45 detik lalu", RelativeTime.age(now, now - 45_000L))
        assertEquals("3 menit lalu", RelativeTime.age(now, now - 180_000L))
        assertEquals("2 jam lalu", RelativeTime.age(now, now - 7_200_000L))
    }
}
