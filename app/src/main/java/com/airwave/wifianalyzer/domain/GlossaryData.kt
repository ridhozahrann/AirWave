package com.airwave.wifianalyzer.domain

data class GlossaryEntry(
    val id: String,
    val title: String,
    val quickTag: String,
    val plainSummary: String,
    val analogy: String,
    val keyPoints: List<String>
)

object GlossaryData {

    fun entries(gatewayIp: String?): List<GlossaryEntry> {
        val routerIpDisplay = gatewayIp?.takeIf { it.isNotBlank() } ?: "192.168.1.1"
        return listOf(
            GlossaryEntry(
                id = "dbm",
                title = "Apa itu dBm (Kekuatan Sinyal)?",
                quickTag = "Sinyal",
                plainSummary = "dBm (decibel-milliwatts) adalah satuan ukuran kekuatan sinyal Wi-Fi yang diterima HP Anda. Karena angkanya negatif, semakin dekat ke 0 berarti sinyalnya semakin kuat.",
                analogy = "Anggap saja seperti kedalaman laut: -45 dBm itu di permukaan (sinyal penuh dan kencang), sedangkan -85 dBm sudah terlalu dalam dan gelap (sinyal lemah).",
                keyPoints = listOf(
                    "Lebih dari -65 dBm (Hijau): Sinyal kuat — ideal untuk video call, streaming HD, dan game online.",
                    "-65 s.d. -75 dBm (Kuning): Sinyal sedang — lancar untuk browsing, tapi mulai sensitif terhadap tembok.",
                    "Di bawah -75 dBm (Merah): Sinyal lemah — kecepatan turun dan koneksi rawan putus."
                )
            ),
            GlossaryEntry(
                id = "channel_overlap",
                title = "Apa itu Channel & Overlap?",
                quickTag = "Interferensi",
                plainSummary = "Channel adalah jalur frekuensi tempat router memancarkan Wi-Fi. Jika banyak Wi-Fi tetangga memakai channel yang sama atau berdekatan, jalurnya saling tumpang tindih (overlap) dan membuat antrean data macet.",
                analogy = "Bayangkan 5 mobil melewati jalan sempit satu lajur secara bersamaan. Walaupun mesin mobilnya kencang (sinyal penuh), semuanya tetap melambat karena berebut jalan.",
                keyPoints = listOf(
                    "Di pita 2.4 GHz, hanya Channel 1, 6, dan 11 yang benar-benar tidak saling bertabrakan jika memakai lebar jalur 20 MHz.",
                    "Memakai channel 'tengah' seperti Channel 3 atau 8 sering kali justru mengganggu Channel 1, 6, dan 11 sekaligus.",
                    "Di 2.4 GHz, ubah lebar jalur (Channel Width) ke 20 MHz agar tidak memakan dua kali lipat ruang channel."
                )
            ),
            GlossaryEntry(
                id = "band_comparison",
                title = "Bedanya 2.4 GHz vs 5 GHz?",
                quickTag = "Pita Frekuensi",
                plainSummary = "Router modern umumnya memancarkan dua pita frekuensi: 2.4 GHz yang jangkauannya lebih jauh menembus tembok, dan 5 GHz yang jauh lebih cepat serta sepi gangguan tetapi jaraknya lebih pendek.",
                analogy = "2.4 GHz seperti jalan kota yang jauh jangkauannya namun sering macet. 5 GHz seperti jalan tol bebas hambatan yang sangat kencang, tapi pintunya lebih dekat dengan router.",
                keyPoints = listOf(
                    "Pilih 5 GHz saat berada di ruangan yang sama atau dekat dengan router untuk kecepatan maksimal dan ping stabil.",
                    "Pilih 2.4 GHz saat berada di kamar yang jauh atau terhalang beberapa tembok tebal.",
                    "Jika nama Wi-Fi 2.4 GHz dan 5 GHz digabung (Smart Connect), HP kadang tetap menempel di sinyal yang lebih lambat."
                )
            ),
            GlossaryEntry(
                id = "band_6ghz",
                title = "Apa itu 6 GHz (Wi-Fi 6E/7)?",
                quickTag = "Pita Baru",
                plainSummary = "6 GHz adalah pita frekuensi terbaru untuk Wi-Fi 6E dan Wi-Fi 7. Ruangnya sangat lega sehingga channel jarang bertabrakan, tetapi jangkauannya paling pendek dan hanya bisa dipakai jika HP serta router sama-sama mendukung.",
                analogy = "Jika 2.4 GHz adalah jalan kampung yang panjang, dan 5 GHz jalan tol dalam kota, maka 6 GHz adalah jalan tol baru yang masih kosong. Sangat cepat, tetapi gerbang masuknya lebih sedikit.",
                keyPoints = listOf(
                    "Gunakan 6 GHz saat berada di ruangan yang sama dengan router dan ingin ping/kecepatan terbaik.",
                    "Pita ini mudah terhalang tembok, jadi jangan berharap jangkauan sejauh 2.4 GHz.",
                    "Lebar jalur 80/160 MHz (bahkan 320 MHz di Wi-Fi 7) umumnya aman karena pita masih sepi."
                )
            ),
            GlossaryEntry(
                id = "vendor_oui",
                title = "Dari Mana Merek Router Terdeteksi?",
                quickTag = "Vendor",
                plainSummary = "AirWave menebak merek router dari 3 byte pertama alamat BSSID (OUI). Ini hanya petunjuk, karena sebagian perangkat memakai alamat acak atau chipset yang dipakai banyak merek.",
                analogy = "Seperti menebak asal mobil dari pelat nomornya. Sering benar, tetapi bisa juga salah kalau pelatnya dipinjam atau diganti.",
                keyPoints = listOf(
                    "Vendor hint berguna saat ada banyak SSID dan Anda ingin tahu mana yang satu perangkat.",
                    "Alamat yang diawali bit lokal (alamat acak/private) ditandai 'Privat/Acak'.",
                    "Jangan gunakan vendor hint sebagai bukti keamanan; tetap verifikasi lewat halaman admin router."
                )
            ),
            GlossaryEntry(
                id = "ping_jitter_loss",
                title = "Apa itu Ping, Jitter, dan Packet Loss?",
                quickTag = "Latensi",
                plainSummary = "Ping mengukur waktu respon (dalam milidetik / ms). Jitter mengukur seberapa stabil jeda antar respon tersebut. Packet loss adalah persentase data yang gagal sampai.",
                analogy = "Ping itu waktu perjalanan kurir pulang-pergi. Jitter itu apakah waktu datangnya teratur atau kadang 5 menit kadang 30 menit. Packet loss itu kalau paketnya hilang di jalan.",
                keyPoints = listOf(
                    "Ping Router (< 10 ms) membuktikan koneksi nirkabel dari HP ke router sehat.",
                    "Jika Ping Router bagus tapi Ping Internet tinggi (> 80 ms), masalahnya berasal dari penyedia internet (ISP), bukan posisi router Anda.",
                    "Jitter rendah (< 10 ms) dan Packet Loss 0% sangat penting agar suara meeting tidak patah-patah."
                )
            ),
            GlossaryEntry(
                id = "change_channel",
                title = "Cara Ganti Channel di Router (Panduan Singkat)",
                quickTag = "Panduan",
                plainSummary = "Setelah melihat rekomendasi channel paling sepi di tab Channel, Anda bisa menggantinya langsung lewat halaman admin router dari browser HP.",
                analogy = "Mengganti channel di router seperti memindahkan frekuensi walkie-talkie ke saluran yang kosong agar tidak terdengar suara orang lain.",
                keyPoints = listOf(
                    "1. Buka browser (Chrome) lalu ketik alamat gateway router Anda: http://$routerIpDisplay (alamat umum lain: 192.168.0.1 atau 192.168.100.1).",
                    "2. Login memakai username & password admin (sering tertulis di stiker bawah router).",
                    "3. Masuk ke menu Wireless / WLAN / Wi-Fi Settings → cari opsi Channel.",
                    "4. Ubah dari 'Auto' menjadi nomor channel rekomendasi AirWave (misalnya Channel 1, 6, atau 11 di 2.4 GHz), dan set Channel Width ke 20 MHz untuk 2.4 GHz.",
                    "5. Simpan (Save/Apply). Wi-Fi akan terputus sebentar lalu tersambung kembali."
                )
            ),
            GlossaryEntry(
                id = "link_speed_width",
                title = "Apa itu Link Speed & Lebar Jalur (20/40/80 MHz)?",
                quickTag = "Kapasitas",
                plainSummary = "Link Speed (Mbps) adalah kapasitas maksimum jalur Wi-Fi antara perangkat dan router, sedangkan Lebar Jalur (20/40/80 MHz) menentukan seberapa lebar spektrum yang dipakai sekali pancar.",
                analogy = "Lebar jalur adalah jumlah lajur jalan raya, dan Link Speed adalah batas kecepatan arus lalu lintas yang bisa lewat di jalan tersebut.",
                keyPoints = listOf(
                    "Link speed 144 Mbps tidak berarti internet Anda 144 Mbps—paket ISP Anda tetap menentukan batas kecepatan internet luar.",
                    "Di 2.4 GHz yang padat, 20 MHz lebih stabil daripada 40 MHz karena tidak bertabrakan dengan tetangga.",
                    "Di 5 GHz, 40 MHz atau 80 MHz aman digunakan untuk menampung kecepatan internet tinggi."
                )
            ),
            GlossaryEntry(
                id = "wifi_standards",
                title = "Bedanya Wi-Fi 4, Wi-Fi 5, Wi-Fi 6, dan Wi-Fi 7?",
                quickTag = "Kapasitas",
                plainSummary = "Angka generasi Wi-Fi menunjukkan standar teknologi nirkabel yang digunakan bersama oleh router dan HP Anda. Generasi yang lebih baru jauh lebih efisien saat banyak perangkat tersambung bersamaan.",
                analogy = "Jika jalur Wi-Fi adalah truk pengangkut barang, Wi-Fi 4/5 adalah truk standar, sedangkan Wi-Fi 6/7 mampu menata paket jauh lebih rapat sehingga antrean tidak cepat macet.",
                keyPoints = listOf(
                    "Wi-Fi 4 (802.11n): umumnya 2.4 GHz, cukup untuk browsing dan video standar.",
                    "Wi-Fi 5 (802.11ac): bekerja di 5 GHz, kencang untuk streaming HD dan gaming.",
                    "Wi-Fi 6 / 6E (802.11ax): jauh lebih tahan macet di apartemen/kos padat dan lebih hemat baterai.",
                    "Wi-Fi 7 (802.11be): generasi terbaru dengan latensi ultra-rendah dan jalur 320 MHz."
                )
            ),
            GlossaryEntry(
                id = "dns_captive",
                title = "Apa itu DNS & Captive Portal?",
                quickTag = "Latensi",
                plainSummary = "DNS bertugas menerjemahkan nama situs (seperti google.com) menjadi alamat IP. Captive portal adalah halaman login Wi-Fi publik (misalnya di kafe atau hotel) yang harus diisi sebelum internet terbuka.",
                analogy = "DNS seperti buku kontak telepon sebelum Anda menelepon, sedangkan captive portal seperti pos satpam gerbang perumahan yang meminta Anda melapor dulu.",
                keyPoints = listOf(
                    "Jika ping internet rendah (< 40 ms) tapi web terasa lambat saat pertama dibuka, sering kali masalahnya ada di DNS ISP yang lambat.",
                    "Mengganti DNS ke 1.1.1.1 (Cloudflare) atau 8.8.8.8 (Google) sering membuat pembukaan web terasa lebih responsif.",
                    "Saat status menunjukkan 'Perlu Login Portal', buka browser untuk menyelesaikan login Wi-Fi."
                )
            )
        )
    }
}
