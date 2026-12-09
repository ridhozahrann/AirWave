package com.airwave.wifianalyzer.domain

/**
 * Pure relative-time labels used across the UI ("Terakhir diperbarui: 3 menit
 * lalu", "Tes 45 detik lalu"). Kept free of Android dependencies so the exact
 * wording can be unit tested.
 */
object RelativeTime {

    fun lastUpdated(nowMillis: Long, timestampMillis: Long?, hasScanData: Boolean): String {
        if (timestampMillis == null) {
            return if (hasScanData) {
                "Terakhir diperbarui: waktu pindai tidak tersedia"
            } else {
                "Terakhir diperbarui: belum ada data pindai"
            }
        }
        val elapsedSec = ((nowMillis - timestampMillis) / 1000L).coerceAtLeast(0L)
        return when {
            elapsedSec < 5 -> "Terakhir diperbarui: baru saja"
            elapsedSec < 60 -> "Terakhir diperbarui: $elapsedSec detik lalu"
            elapsedSec < 3600 -> "Terakhir diperbarui: ${elapsedSec / 60} menit lalu"
            else -> "Terakhir diperbarui: ${elapsedSec / 3600} jam lalu"
        }
    }

    /** Age of a finished test result, or null when there is no result yet. */
    fun age(nowMillis: Long, timestampMillis: Long?): String? {
        if (timestampMillis == null) return null
        val elapsedSec = ((nowMillis - timestampMillis) / 1000L).coerceAtLeast(0L)
        return when {
            elapsedSec < 10 -> "baru saja"
            elapsedSec < 60 -> "$elapsedSec detik lalu"
            elapsedSec < 3600 -> "${elapsedSec / 60} menit lalu"
            else -> "${elapsedSec / 3600} jam lalu"
        }
    }
}
