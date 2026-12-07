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
        "14CC20" to "TP-Link", "18A6F7" to "TP-Link", "1C3BF3" to "TP-Link",
        "30B5C2" to "TP-Link", "54C80F" to "TP-Link", "647002" to "TP-Link",
        "68FF7B" to "TP-Link", "74DA88" to "TP-Link", "8416F9" to "TP-Link",
        "90F652" to "TP-Link", "A42BB0" to "TP-Link", "B04E26" to "TP-Link",
        "B09575" to "TP-Link", "C025E9" to "TP-Link", "D80D17" to "TP-Link",
        "E894F6" to "TP-Link", "EC086B" to "TP-Link", "F4F26D" to "TP-Link",
        // Mercusys (TP-Link sub-brand popular in ID)
        "98006A" to "Mercusys", "B4B024" to "Mercusys", "D4F98D" to "Mercusys",
        "E4C32A" to "Mercusys", "6C5AB0" to "Mercusys", "3C52A1" to "Mercusys",
        // ZTE (IndiHome / Biznet / MyRepublic / Oxygen ONTs)
        "9C6F52" to "ZTE", "D0176A" to "ZTE", "FCC897" to "ZTE",
        "001E73" to "ZTE", "002293" to "ZTE", "002512" to "ZTE",
        "146080" to "ZTE", "2C957F" to "ZTE", "34E0CF" to "ZTE",
        "48282F" to "ZTE", "4C16F1" to "ZTE", "5422F8" to "ZTE",
        "681AB2" to "ZTE", "709F2D" to "ZTE", "74A78E" to "ZTE",
        "84742A" to "ZTE", "98F537" to "ZTE", "A47E39" to "ZTE",
        "B49842" to "ZTE", "C864C7" to "ZTE", "DC028E" to "ZTE",
        "E01954" to "ZTE", "F48CEB" to "ZTE", "F80D60" to "ZTE",
        // Huawei (ISP ONTs & routers)
        "0C96BF" to "Huawei", "48DB50" to "Huawei", "5C7D5E" to "Huawei",
        "88E3AB" to "Huawei", "E0247F" to "Huawei", "001882" to "Huawei",
        "00464B" to "Huawei", "04F938" to "Huawei", "0819A6" to "Huawei",
        "104780" to "Huawei", "20F3A3" to "Huawei", "240995" to "Huawei",
        "283152" to "Huawei", "346BD3" to "Huawei", "4455B1" to "Huawei",
        "50016B" to "Huawei", "60DE44" to "Huawei", "70723C" to "Huawei",
        "80FB06" to "Huawei", "90671C" to "Huawei", "A4DCBE" to "Huawei",
        "BC7670" to "Huawei", "CC53B5" to "Huawei", "D46A6A" to "Huawei",
        "E8BD84" to "Huawei", "F4559C" to "Huawei",
        // FiberHome (IndiHome / ISP ONTs)
        "000AC2" to "FiberHome", "18C58A" to "FiberHome", "24E271" to "FiberHome",
        "3835FB" to "FiberHome", "4C322D" to "FiberHome", "587F66" to "FiberHome",
        "60E327" to "FiberHome", "78223D" to "FiberHome", "88F7BF" to "FiberHome",
        "983B16" to "FiberHome", "A86B7C" to "FiberHome", "C067AF" to "FiberHome",
        "D076E7" to "FiberHome", "EC8914" to "FiberHome", "F82387" to "FiberHome",
        // Nokia / Alcatel-Lucent (ISP ONTs & Beacon)
        "0019DF" to "Nokia", "202BD2" to "Nokia", "3067A1" to "Nokia",
        "44C7FC" to "Nokia", "507E5D" to "Nokia", "6C33A9" to "Nokia",
        "80D09B" to "Nokia", "94A7B7" to "Nokia", "A4F1E8" to "Nokia",
        "BC8385" to "Nokia", "D0D94F" to "Nokia", "E45740" to "Nokia",
        // Ruijie / Reyee (popular in ID kos, cafes, SMBs)
        "00D0F8" to "Ruijie/Reyee", "14144B" to "Ruijie/Reyee", "300D9E" to "Ruijie/Reyee",
        "58696C" to "Ruijie/Reyee", "6C8B2F" to "Ruijie/Reyee", "800588" to "Ruijie/Reyee",
        "B875C0" to "Ruijie/Reyee", "EC8A4C" to "Ruijie/Reyee", "F4A475" to "Ruijie/Reyee",
        // Totolink (popular budget routers/repeaters in ID)
        "784476" to "Totolink", "E4BEED" to "Totolink", "F81A67" to "Totolink",
        "048D38" to "Totolink", "485D60" to "Totolink",
        // Tenda
        "C83A35" to "Tenda", "D8320E" to "Tenda", "0495E6" to "Tenda",
        "500F80" to "Tenda", "B40F3B" to "Tenda", "CC2D21" to "Tenda",
        "E865D4" to "Tenda",
        // Xiaomi
        "28D127" to "Xiaomi", "64B473" to "Xiaomi", "8CBEBE" to "Xiaomi",
        "F8A45F" to "Xiaomi", "50EC50" to "Xiaomi", "04CF8C" to "Xiaomi",
        "286C07" to "Xiaomi", "34CE00" to "Xiaomi", "4C6371" to "Xiaomi",
        "7811DC" to "Xiaomi", "88C397" to "Xiaomi", "9C99A0" to "Xiaomi",
        // MikroTik
        "4C5E0C" to "MikroTik", "6C3B6B" to "MikroTik", "74D435" to "MikroTik",
        "000C42" to "MikroTik", "085531" to "MikroTik", "18FD74" to "MikroTik",
        "2CC81B" to "MikroTik", "488F5A" to "MikroTik", "48A98A" to "MikroTik",
        "B869F4" to "MikroTik", "C4AD34" to "MikroTik", "CC2DE0" to "MikroTik",
        "D401C3" to "MikroTik", "DC2C6E" to "MikroTik", "E48D8C" to "MikroTik",
        // Ubiquiti
        "0418D6" to "Ubiquiti", "24A43C" to "Ubiquiti", "788A20" to "Ubiquiti",
        "18E829" to "Ubiquiti", "245A4C" to "Ubiquiti", "44D9E7" to "Ubiquiti",
        "68D79A" to "Ubiquiti", "7483C2" to "Ubiquiti", "802AA8" to "Ubiquiti",
        "B4FBE4" to "Ubiquiti", "D021F9" to "Ubiquiti", "E063DA" to "Ubiquiti",
        "F09FC2" to "Ubiquiti", "FC7516" to "Ubiquiti",
        // ASUS
        "1C872C" to "ASUS", "2C56DC" to "ASUS", "50465D" to "ASUS",
        "049226" to "ASUS", "10BF48" to "ASUS", "14DDA9" to "ASUS",
        "2CFDA1" to "ASUS", "38D547" to "ASUS", "6045CB" to "ASUS",
        "708BCD" to "ASUS", "AC9E17" to "ASUS", "B06EBF" to "ASUS",
        "D850E6" to "ASUS", "F832E4" to "ASUS",
        // Cisco / Linksys
        "001A2F" to "Cisco", "0026CB" to "Cisco", "2C3F38" to "Cisco",
        "C4411E" to "Cisco/Linksys", "0018F8" to "Linksys", "149182" to "Linksys",
        "20AA4B" to "Linksys", "58EF68" to "Linksys", "6038E0" to "Linksys",
        // Netgear
        "204E7F" to "Netgear", "9C3DCF" to "Netgear", "A00460" to "Netgear",
        "08BD43" to "Netgear", "288088" to "Netgear", "3C3786" to "Netgear",
        "841B5E" to "Netgear", "A42B8C" to "Netgear", "C40415" to "Netgear",
        // D-Link
        "1CBDB9" to "D-Link", "340804" to "D-Link", "00179A" to "D-Link",
        "1CAFF7" to "D-Link", "78542E" to "D-Link", "B8A386" to "D-Link",
        "C8BE19" to "D-Link", "FC7516" to "D-Link",
        // Sercomm / Sagemcom / Raisecom (ISP CPEs)
        "000E50" to "Sercomm", "78A351" to "Sercomm", "9C9726" to "Sercomm",
        "001970" to "Sagemcom", "348A7B" to "Sagemcom", "7C03D8" to "Sagemcom",
        // Aruba / HPE / Ruckus / Cambium
        "6CF37F" to "Aruba", "94B40F" to "Aruba", "000B86" to "Aruba",
        "24DE9A" to "Aruba", "40E3D6" to "Aruba", "AC50DE" to "Aruba",
        "002482" to "Ruckus", "2C5D93" to "Ruckus", "589396" to "Ruckus",
        "000456" to "Cambium", "BCC342" to "Cambium",
        // Google / Nest / Samsung / Apple / Espressif / Intel
        "F4F5D8" to "Google/Nest", "546009" to "Google/Nest", "D8EB97" to "Google/Nest",
        "5C0A5B" to "Samsung", "8425DB" to "Samsung", "380195" to "Samsung",
        "AC87A3" to "Apple", "F0D1A9" to "Apple", "3C0630" to "Apple",
        "240AC4" to "Espressif", "30AEA4" to "Espressif", "A4CF12" to "Espressif",
        "001500" to "Intel", "3413E8" to "Intel", "8C8D28" to "Intel"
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
