package com.airwave.wifianalyzer.domain

import java.util.Locale

/**
 * Small, offline OUI (BSSID prefix) lookup for common consumer access-point vendors.
 * This is intentionally a best-effort hint, not an authoritative device database.
 */
object OuiLookup {

    private val vendors: Map<String, String> = mapOf(
        // TP-Link
        "50C7BF" to "TP-Link", "60A4B7" to "TP-Link", "98DAC4" to "TP-Link",
        "C46E1F" to "TP-Link", "9C5322" to "TP-Link", "AC84C6" to "TP-Link",
        // Xiaomi
        "28D127" to "Xiaomi", "64B473" to "Xiaomi", "8CBEBE" to "Xiaomi",
        "F8A45F" to "Xiaomi", "50EC50" to "Xiaomi",
        // Huawei
        "0C96BF" to "Huawei", "48DB50" to "Huawei", "5C7D5E" to "Huawei",
        "88E3AB" to "Huawei", "E0247F" to "Huawei",
        // ZTE
        "9C6F52" to "ZTE", "D0176A" to "ZTE", "FCC897" to "ZTE",
        // Cisco / Linksys
        "001A2F" to "Cisco", "0026CB" to "Cisco", "2C3F38" to "Cisco",
        "C4411E" to "Cisco/Linksys",
        // Ubiquiti
        "0418D6" to "Ubiquiti", "24A43C" to "Ubiquiti", "788A20" to "Ubiquiti",
        // MikroTik
        "4C5E0C" to "MikroTik", "6C3B6B" to "MikroTik", "74D435" to "MikroTik",
        // ASUS
        "1C872C" to "ASUS", "2C56DC" to "ASUS", "50465D" to "ASUS",
        // Netgear
        "204E7F" to "Netgear", "9C3DCF" to "Netgear", "A00460" to "Netgear",
        // Tenda
        "C83A35" to "Tenda", "D8320E" to "Tenda",
        // D-Link
        "1CBDB9" to "D-Link", "340804" to "D-Link",
        // Samsung
        "5C0A5B" to "Samsung", "8425DB" to "Samsung",
        // Apple
        "AC87A3" to "Apple", "F0D1A9" to "Apple",
        // Aruba / HPE
        "6CF37F" to "Aruba", "94B40F" to "Aruba"
    )

    fun vendorFor(bssid: String?): String? {
        val normalized = bssid
            ?.uppercase(Locale.ROOT)
            ?.replace("-", "")
            ?.replace(":", "")
            ?.takeIf { it.length >= 6 }
            ?: return null
        val prefix = normalized.take(6)
        vendors[prefix]?.let { return it }

        val firstOctet = prefix.take(2).toIntOrNull(16) ?: return null
        return if (firstOctet and 0x02 != 0) "Privat/Acak" else null
    }
}
