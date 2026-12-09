package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ConfigWarning
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.ScannedWifiAp
import com.airwave.wifianalyzer.domain.model.SignalQuality

/**
 * Security posture of the connected network plus how many insecure neighbours
 * (Open / WEP) are strong enough to matter. Returns [ConfigWarning] so the
 * Channel screen can render these with the same strip as congestion warnings.
 */
object SecurityAnalyzer {

    /** Neighbours weaker than this are ignored: they are not a realistic risk. */
    const val MIN_NEIGHBOUR_RSSI_DBM = -80

    fun analyze(
        networks: List<ScannedWifiAp>,
        connected: ConnectedWifiInfo?
    ): List<ConfigWarning> =
        connectedWarnings(connected) + neighbourWarnings(networks, connected)

    /**
     * Neighbour-only warnings. Use this where the connected network's own
     * security is already reported (the Channel screen lists it through
     * [ChannelAnalyzer]) so the same problem is not shown twice.
     */
    fun neighbourWarnings(
        networks: List<ScannedWifiAp>,
        connected: ConnectedWifiInfo?
    ): List<ConfigWarning> {
        val warnings = mutableListOf<ConfigWarning>()

        val insecureNeighbours = networks.filter { ap ->
            isInsecure(ap.securityType) &&
                ap.rssiDbm >= MIN_NEIGHBOUR_RSSI_DBM &&
                !isSameAp(ap, connected)
        }
        if (insecureNeighbours.isNotEmpty()) {
            val openCount = insecureNeighbours.count { it.securityType.equals("Open", ignoreCase = true) }
            val wepCount = insecureNeighbours.count { it.securityType.equals("WEP", ignoreCase = true) }
            val breakdown = buildList {
                if (openCount > 0) add("$openCount terbuka")
                if (wepCount > 0) add("$wepCount WEP")
            }.joinToString(" · ")

            warnings += ConfigWarning(
                title = "${insecureNeighbours.size} jaringan sekitar tanpa keamanan modern",
                message = "$breakdown terdeteksi di sekitar Anda. " +
                    "Hindari mengetuk \"Sambungkan\" pada jaringan seperti ini — " +
                    "HP bisa mengingatnya dan tersambung otomatis tanpa Anda sadari.",
                severity = SignalQuality.MODERATE
            )
        }

        return warnings
    }

    /**
     * Warnings about the network the phone is currently joined to. Kept separate
     * from [analyze] so the Status screen can surface them without repeating the
     * neighbour scan.
     */
    fun connectedWarnings(connected: ConnectedWifiInfo?): List<ConfigWarning> {
        val security = connected?.securityType?.trim().orEmpty()
        return when {
            security.equals("Open", ignoreCase = true) -> listOf(
                ConfigWarning(
                    title = "Jaringan ini terbuka tanpa sandi",
                    message = "Data yang lewat tidak dienkripsi, jadi orang di sekitar bisa menyadapnya. " +
                        "Hindari login, transaksi, atau mengirim dokumen penting di jaringan ini. " +
                        "Bila router Anda sendiri, aktifkan WPA2 atau WPA3 di pengaturan router.",
                    severity = SignalQuality.WEAK
                )
            )
            security.equals("WEP", ignoreCase = true) -> listOf(
                ConfigWarning(
                    title = "Jaringan memakai WEP yang sudah usang",
                    message = "WEP dianggap tidak aman lagi dan mudah dibobol. " +
                        "Ganti ke WPA2 atau WPA3 di pengaturan router Anda.",
                    severity = SignalQuality.WEAK
                )
            )
            security.equals("WPA", ignoreCase = true) -> listOf(
                ConfigWarning(
                    title = "Jaringan memakai WPA versi lama",
                    message = "Masih lebih baik dari terbuka, tetapi WPA lama (TKIP) sudah usang. " +
                        "Jika router mendukung, pilih WPA2 atau WPA3.",
                    severity = SignalQuality.MODERATE
                )
            )
            else -> emptyList()
        }
    }

    /** Open and WEP networks offer no meaningful protection. */
    fun isInsecure(securityType: String): Boolean =
        securityType.equals("Open", ignoreCase = true) ||
            securityType.equals("WEP", ignoreCase = true)

    private fun isSameAp(ap: ScannedWifiAp, connected: ConnectedWifiInfo?): Boolean {
        if (connected == null) return false
        if (ap.isConnected) return true
        val bssid = connected.bssid
        return bssid != null && ap.bssid.equals(bssid, ignoreCase = true)
    }
}
