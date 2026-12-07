package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.CongestionLevel
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.PlainExplanation
import com.airwave.wifianalyzer.domain.model.RoamingSuggestion
import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.domain.model.WifiBand
import java.util.Locale

object PlainLanguageAdvisor {

    fun signalQualityLabel(quality: SignalQuality): String = when (quality) {
        SignalQuality.GOOD -> "Bagus"
        SignalQuality.MODERATE -> "Sedang"
        SignalQuality.WEAK -> "Lemah"
    }

    fun signalPlainSummary(rssiDbm: Int): String = when (ChannelUtils.rssiToQuality(rssiDbm)) {
        SignalQuality.GOOD -> "Sinyal kuat. Aman untuk video call, streaming HD, dan main game tanpa sering putus."
        SignalQuality.MODERATE -> "Sinyal cukup. Masih lancar untuk browsing dan video standar, tapi bisa agak tersendat jika terhalang tembok."
        SignalQuality.WEAK -> "Sinyal lemah. Koneksi rawan putus atau melambat. Coba geser lebih dekat ke router atau minimalkan sekat."
    }

    fun explainSignal(rssiDbm: Int): PlainExplanation {
        val quality = ChannelUtils.rssiToQuality(rssiDbm)
        return PlainExplanation(
            title = "Kekuatan Sinyal ($rssiDbm dBm)",
            shortSummary = signalPlainSummary(rssiDbm),
            analogy = "Bayangkan router seperti lampu senter. Makin dekat ke lampu (angka makin mendekati 0, misal -50 dBm), cahayanya makin terang. Makin jauh atau tertutup tembok (misal -80 dBm), cahayanya makin redup.",
            actionTips = when (quality) {
                SignalQuality.GOOD -> listOf(
                    "Posisi Anda sudah ideal, tidak perlu mengubah posisi router.",
                    "Jika internet tetap terasa lambat padahal sinyal kuat, jalankan 'Tes Koneksi Sekarang' atau cek kepadatan di tab Channel."
                )
                SignalQuality.MODERATE -> listOf(
                    "Taruh router di posisi terbuka dan agak tinggi, bukan di pojok ruangan atau di dalam lemari.",
                    "Jika memakai 5 GHz di balik banyak tembok, coba beralih ke 2.4 GHz yang jangkauannya lebih jauh."
                )
                SignalQuality.WEAK -> listOf(
                    "Dekatkan posisi Anda ke router atau pindahkan router ke tengah ruangan.",
                    "Kurangi penghalang logam, akuarium, atau tembok tebal antara HP dan router.",
                    "Jika rumah bertingkat/luas, pertimbangkan menambah repeater atau mesh Wi-Fi."
                )
            },
            glossaryId = "dbm"
        )
    }

    fun explainLinkSpeed(info: ConnectedWifiInfo): PlainExplanation {
        val bandNote = if (info.band == WifiBand.BAND_24_GHZ) {
            "Pada pita 2.4 GHz, link speed umum berkisar 72–144 Mbps."
        } else {
            "Pada pita ${info.band.label}, link speed bisa mencapai 400–866+ Mbps saat sinyal dekat."
        }
        val shortSummary = if (info.linkSpeedMbps >= 100) {
            "Kapasitas jalur Wi-Fi ke router lega (${info.linkSpeedMbps} Mbps). $bandNote"
        } else {
            "Kapasitas jalur Wi-Fi ke router cukup terbatas (${info.linkSpeedMbps} Mbps), biasanya karena sinyal agak jauh atau banyak gangguan."
        }
        return PlainExplanation(
            title = "Link Speed",
            shortSummary = shortSummary,
            analogy = "Link speed itu seperti lebar jalan tol antara HP Anda dan router. Bukan kecepatan paket internet dari provider, melainkan batas maksimum data yang bisa lewat di udara.",
            actionTips = listOf(
                "Kecepatan internet nyata biasanya sekitar 50–70% dari angka link speed jika jalur sedang sepi.",
                "Jika link speed turun drastis di bawah 50 Mbps, perbaiki kekuatan sinyal atau pindah ke channel yang lebih kosong."
            ),
            glossaryId = "link_speed_width"
        )
    }

    fun explainFrequency(info: ConnectedWifiInfo): PlainExplanation {
        val bandNote = when (info.band) {
            WifiBand.BAND_24_GHZ -> "Pita 2.4 GHz lebih jauh tembus tembok, tetapi lebih ramai dan lebih lambat."
            WifiBand.BAND_5_GHZ -> "Pita 5 GHz lebih cepat dan lebih sepi, tetapi jangkauannya lebih pendek."
            WifiBand.BAND_6_GHZ -> "Pita 6 GHz adalah pita terbaru (Wi-Fi 6E/7), sangat lega dan cepat, tetapi paling pendek jangkauannya."
            WifiBand.UNKNOWN -> "Pita frekuensi belum bisa dikenali dari perangkat ini."
        }
        val channelText = if (info.channel > 0) "Channel ${info.channel}" else "Channel tidak diketahui"
        return PlainExplanation(
            title = "Frekuensi (${info.frequencyMhz} MHz)",
            shortSummary = "${info.frequencyMhz} MHz berarti Anda berada di pita ${info.band.label}, $channelText. $bandNote",
            analogy = "Frekuensi itu seperti jenis jalan: 2.4 GHz jalan kampung yang panjang dan banyak persimpangan, 5 GHz jalan tol dalam kota, dan 6 GHz jalan tol baru yang masih sangat kosong.",
            actionTips = listOf(
                "Dekat router: pilih 5 GHz atau 6 GHz untuk kecepatan dan ping terbaik.",
                "Jauh atau banyak tembok: 2.4 GHz biasanya lebih stabil meskipun lebih lambat.",
                "Jika router memakai satu nama Wi-Fi untuk semua pita (Smart Connect), coba pisahkan nama 2.4 GHz dan 5/6 GHz di setelan router."
            ),
            glossaryId = if (info.band == WifiBand.BAND_6_GHZ) "band_6ghz" else "band_comparison"
        )
    }

    fun explainGatewayAddress(info: ConnectedWifiInfo?): PlainExplanation {
        val gateway = info?.gatewayIp
        val summary = if (gateway.isNullOrBlank()) {
            "Alamat router (gateway) belum terdeteksi. Biasanya muncul setelah HP benar-benar mendapat IP dari Wi-Fi."
        } else {
            "Alamat $gateway adalah pintu masuk ke router Wi-Fi Anda. Dari alamat ini Anda bisa membuka halaman admin untuk mengganti channel atau password."
        }
        return PlainExplanation(
            title = "Alamat Router (Gateway)",
            shortSummary = summary,
            analogy = "Gateway itu seperti alamat rumah kantor pos kecamatan. Semua paket dari HP Anda mampir ke sana dulu sebelum diteruskan ke internet.",
            actionTips = listOf(
                "Buka browser, ketik http://${gateway ?: "192.168.1.1"}, lalu login memakai akun admin router.",
                "Username/password admin sering tertulis di stiker bawah atau belakang router.",
                "Jika alamat ini tidak bisa dibuka, cek kembali bahwa HP masih terhubung ke Wi-Fi router tersebut."
            ),
            glossaryId = "change_channel"
        )
    }

    fun explainChannelWidth(widthMhz: Int?, band: WifiBand): PlainExplanation {
        val w = widthMhz ?: 20
        val shortSummary = when {
            band == WifiBand.BAND_24_GHZ && w >= 40 ->
                "Lebar jalur $w MHz di 2.4 GHz terlalu lebar—memakan hampir separuh pita dan mudah bertabrakan dengan Wi-Fi tetangga."
            band == WifiBand.BAND_6_GHZ && w >= 160 ->
                "Lebar jalur $w MHz di 6 GHz wajar untuk Wi-Fi 6E/7. Pita 6 GHz cukup lega untuk menampung lajur lebar."
            else ->
                "Lebar jalur $w MHz di pita ${band.label} menentukan seberapa lebar 'lajur jalan' yang dipakai router Anda."
        }
        return PlainExplanation(
            title = "Lebar Jalur (${ChannelUtils.channelWidthLabel(w)})",
            shortSummary = shortSummary,
            analogy = "20 MHz itu 1 lajur jalan, 40 MHz itu 2 lajur, 80 MHz itu 4 lajur, dan 160/320 MHz itu jalan bebas hambatan. Lajur lebar memang muat lebih banyak data, tapi di tempat ramai (khususnya 2.4 GHz) justru bikin sering senggolan.",
            actionTips = when (band) {
                WifiBand.BAND_24_GHZ -> listOf(
                    "Di 2.4 GHz, sangat disarankan memakai 20 MHz agar tidak bertabrakan dengan tetangga.",
                    "Gunakan channel 1, 6, atau 11 agar tidak saling tumpang tindih."
                )
                WifiBand.BAND_6_GHZ -> listOf(
                    "Di 6 GHz, 80 MHz atau 160 MHz umumnya aman karena pita sangat lega.",
                    "320 MHz hanya disarankan jika router dan HP sama-sama mendukung Wi-Fi 7 dan tidak ada jaringan 6 GHz lain di sekitar."
                )
                else -> listOf(
                    "Di 5 GHz, ruang channel jauh lebih luas sehingga 40 MHz atau 80 MHz umumnya aman dipakai.",
                    "Jika banyak tetangga memakai 80 MHz, turun ke 40 MHz bisa membuat koneksi lebih stabil."
                )
            },
            glossaryId = "link_speed_width"
        )
    }

    fun explainChannelRecommendation(result: ChannelAnalysisResult): PlainExplanation {
        val rec = result.recommendedChannel
        val recScore = result.scores.firstOrNull { it.channel == rec }
        val summary = when {
            rec == null -> "Belum cukup data scan untuk menentukan channel terbaik."
            recScore?.level == CongestionLevel.QUIET ->
                "Channel $rec saat ini paling sepi (skor kepadatan ${recScore.congestionScore}/100) sehingga data bisa lewat lebih mulus."
            else ->
                "Lingkungan sekitar cukup padat, namun Channel $rec tetap memiliki gangguan paling kecil (skor ${recScore?.congestionScore ?: 0}/100)."
        }
        return PlainExplanation(
            title = "Rekomendasi Channel (${result.band.label})",
            shortSummary = summary,
            analogy = "Bayangkan beberapa warung memakai saluran radio HT yang sama. Kalau berdekatan di satu channel, suaranya saling bertumpuk dan harus mengulang bicara. Pindah ke channel yang sepi membuat komunikasi jauh lebih lancar.",
            actionTips = listOf(
                "Buka halaman pengaturan router di browser (biasanya alamat IP gateway, misal 192.168.1.1).",
                "Masuk ke menu Wireless / Wi-Fi Settings → ubah Channel dari 'Auto' ke Channel ${rec ?: 11}.",
                "Simpan pengaturan lalu tunggu Wi-Fi menyambung ulang sekitar 10–20 detik."
            ),
            glossaryId = "channel_overlap"
        )
    }

    fun explainGatewayPing(result: LatencyProbeResult?): PlainExplanation {
        val ping = result?.gatewayPingMs
        val summary = when {
            result == null -> "Tekan 'Tes Koneksi' untuk mengukur waktu respon dari HP Anda ke router."
            ping == null && result.internetPingMs != null ->
                "Router tidak menjawab ping, tetapi internet tetap lancar. Banyak router memblokir ping/port tertentu—ini belum tentu tanda Wi-Fi lemah."
            ping == null ->
                "Router dan internet sama-sama tidak merespons. Pastikan HP masih terhubung ke Wi-Fi router ini."
            ping <= LatencyThresholds.GATEWAY_GOOD_MAX_MS ->
                "Respon router sangat cepat (${"%.1f".format(Locale.ROOT, ping)} ms). Jalur Wi-Fi di ruangan Anda mulus."
            ping <= LatencyThresholds.GATEWAY_MODERATE_MAX_MS ->
                "Respon router cukup baik (${"%.1f".format(Locale.ROOT, ping)} ms), masih wajar untuk penggunaan normal."
            else ->
                "Respon router lambat (${"%.1f".format(Locale.ROOT, ping)} ms). Ada gangguan di sinyal Wi-Fi atau channel sedang padat."
        }
        return PlainExplanation(
            title = "Ping Router (Gateway)",
            shortSummary = summary,
            analogy = "Ping router mengukur waktu bolak-balik pesan dari HP ke router Wi-Fi di rumah Anda—ibarat memanggil orang di ruangan yang sama.",
            actionTips = listOf(
                "Jika Ping Router tinggi (> ${LatencyThresholds.GATEWAY_MODERATE_MAX_MS.toInt()} ms) tapi Ping Internet ikut tinggi, perbaiki dulu Wi-Fi lokal Anda (dekati router atau ganti channel).",
                "Jika Ping Router kecil (≤ ${LatencyThresholds.GATEWAY_GOOD_MAX_MS.toInt()} ms) tapi Ping Internet tinggi, berarti Wi-Fi Anda sehat dan masalah ada pada jaringan ISP."
            ),
            glossaryId = "ping_jitter_loss"
        )
    }

    fun explainInternetPing(result: LatencyProbeResult?): PlainExplanation {
        val ping = result?.internetPingMs
        val summary = when {
            result == null -> "Menguji koneksi ke server publik (${"1.1.1.1 / 9.9.9.9"}) untuk mengetahui kesehatan internet luar."
            ping == null -> "Server internet tidak dapat dijangkau. Cek status modem atau kuota/langganan ISP Anda."
            ping <= LatencyThresholds.INTERNET_GOOD_MAX_MS ->
                "Respon internet cepat (${"%.0f".format(Locale.ROOT, ping)} ms). Nyaman untuk game online dan meeting video."
            ping <= LatencyThresholds.INTERNET_MODERATE_MAX_MS ->
                "Respon internet sedang (${"%.0f".format(Locale.ROOT, ping)} ms). Masih aman untuk streaming dan browsing."
            else ->
                "Respon internet lambat (${"%.0f".format(Locale.ROOT, ping)} ms). Halaman web atau game akan terasa ada jeda."
        }
        return PlainExplanation(
            title = "Ping Internet",
            shortSummary = summary,
            analogy = "Jika Ping Router adalah memanggil orang serumah, Ping Internet adalah waktu tempuh mengirim paket ke luar kota lewat jalan raya ISP.",
            actionTips = listOf(
                "Bandingkan dengan Ping Router untuk tahu sumber masalahnya: lokal Wi-Fi atau provider internet.",
                "Periksa apakah ada perangkat lain di rumah yang sedang mengunduh file besar atau update game."
            ),
            glossaryId = "ping_jitter_loss"
        )
    }

    fun explainJitter(result: LatencyProbeResult?): PlainExplanation {
        val jitter = result?.internetJitterMs
        val summary = when {
            result == null -> "Jitter menunjukkan seberapa konsisten jeda antar paket internet. Jalankan tes koneksi untuk mengukurnya."
            jitter == null -> "Jitter belum bisa dihitung karena sampel internet tidak cukup. Coba jalankan tes ulang saat koneksi internet menyala."
            jitter <= LatencyThresholds.JITTER_GOOD_MAX_MS ->
                "Jitter sangat rendah (${"%.1f".format(Locale.ROOT, jitter)} ms). Koneksi rata dan stabil tanpa lonjakan lag."
            jitter <= LatencyThresholds.JITTER_MODERATE_MAX_MS ->
                "Jitter sedang (${"%.1f".format(Locale.ROOT, jitter)} ms). Browsing aman, namun suara video call sesekali bisa sedikit patah."
            else ->
                "Jitter tinggi (${"%.1f".format(Locale.ROOT, jitter)} ms). Koneksi naik-turun sehingga video call dan game mudah patah-patah."
        }
        return PlainExplanation(
            title = "Jitter (Kestabilan Jeda)",
            shortSummary = summary,
            analogy = "Bayangkan mengetuk meja dengan ketukan teratur 'tuk-tuk-tuk' (jitter rendah) dibanding ketukan acak 'tuk... tuk-tuk..... tuk' (jitter tinggi). Game dan video call butuh ketukan yang rata.",
            actionTips = listOf(
                "Jitter tinggi sering muncul saat sinyal Wi-Fi melemah atau ada perangkat yang menyedot bandwidth upload.",
                "Pindah ke pita 5 GHz atau channel 2.4 GHz yang sepi biasanya langsung menurunkan jitter."
            ),
            glossaryId = "ping_jitter_loss"
        )
    }

    fun explainPacketLoss(result: LatencyProbeResult?): PlainExplanation {
        val summary = when {
            result == null -> "Packet loss mengukur persentase paket data yang hilang di tengah jalan."
            result.gatewayBlockedProbes -> {
                val inetLoss = result.internetLossPercent
                if (inetLoss == 0) {
                    "0% packet loss ke internet (router memblokir ping lokal, sehingga uji lokal tidak dihitung sebagai kehilangan paket)."
                } else {
                    "Packet loss internet $inetLoss% (uji lokal diabaikan karena router memblokir ping)."
                }
            }
            else -> {
                val loss = LatencyThresholds.effectivePacketLoss(result)
                when {
                    loss == 0 -> "0% packet loss. Semua paket tes sampai dengan utuh tanpa hilang."
                    loss <= LatencyThresholds.LOSS_MODERATE_MAX_PERCENT ->
                        "Ada sedikit paket hilang ($loss%). Koneksi masih jalan tetapi mulai terasa tersendat."
                    else ->
                        "Packet loss tinggi ($loss%). Banyak data gagal sampai sehingga koneksi sering macet atau putus."
                }
            }
        }
        return PlainExplanation(
            title = "Packet Loss (Paket Hilang)",
            shortSummary = summary,
            analogy = "Seperti mengirim 10 surat dan 2 di antaranya hilang di jalan. Pengirim harus menulis ulang surat yang hilang, sehingga percakapan jadi melambat.",
            actionTips = listOf(
                "Jika paket hilang terjadi sudah di level Router, kurangi jarak ke router atau ganti channel Wi-Fi.",
                "Jika router memblokir ping tetapi internet 0% loss, artinya koneksi Anda sebenarnya sehat.",
                "Jika router 0% loss tapi internet ada loss, coba restart modem/router atau hubungi penyedia internet."
            ),
            glossaryId = "ping_jitter_loss"
        )
    }

    fun explainDnsLookup(dnsLookupMs: Double?): PlainExplanation {
        val summary = when {
            dnsLookupMs == null -> "Waktu resolusi DNS belum terukur atau DNS tidak merespons."
            dnsLookupMs <= LatencyThresholds.DNS_GOOD_MAX_MS ->
                "Resolusi DNS cepat (${"%.0f".format(Locale.ROOT, dnsLookupMs)} ms). Nama situs web langsung ditemukan tanpa jeda."
            dnsLookupMs <= LatencyThresholds.DNS_MODERATE_MAX_MS ->
                "Resolusi DNS sedang (${"%.0f".format(Locale.ROOT, dnsLookupMs)} ms). Masih wajar, namun pembukaan halaman baru bisa sedikit berjeda."
            else ->
                "Resolusi DNS lambat (${"%.0f".format(Locale.ROOT, dnsLookupMs)} ms). Ini sering menyebabkan situs terasa lama terbuka meski ping rendah."
        }
        return PlainExplanation(
            title = "Kecepatan DNS",
            shortSummary = summary,
            analogy = "DNS itu seperti buku kontak telepon. Sebelum membuka google.com, HP harus mencari dulu nomor IP-nya. Kalau buku kontaknya lambat dibuka, semua halaman baru ikut tertahan.",
            actionTips = listOf(
                "Jika DNS lambat (> ${LatencyThresholds.DNS_MODERATE_MAX_MS.toInt()} ms), ubah DNS router atau DNS Pribadi HP ke Cloudflare (1.1.1.1) atau Google (8.8.8.8).",
                "Jika browser memunculkan halaman login (Captive Portal), selesaikan login terlebih dahulu."
            ),
            glossaryId = "dns_captive"
        )
    }

    fun explainWifiStandard(standard: String?): PlainExplanation {
        val label = standard ?: "Tidak terdeteksi"
        val summary = when {
            standard == null -> "Standar Wi-Fi belum terbaca di perangkat/versi Android ini."
            standard.contains("7") -> "$label menawarkan kecepatan tertinggi, latensi terendah, dan efisiensi pita terbaik."
            standard.contains("6E") -> "$label memakai pita 6 GHz yang sangat lega dan minim interferensi."
            standard.contains("6") -> "$label (802.11ax) lebih tahan kepadatan di area ramai dibanding Wi-Fi 5."
            standard.contains("5") -> "$label (802.11ac) cepat di pita 5 GHz, namun efisiensi di area ramai di bawah Wi-Fi 6."
            else -> "$label adalah standar generasi lama dengan kecepatan dan efisiensi lebih terbatas."
        }
        return PlainExplanation(
            title = "Generasi Wi-Fi ($label)",
            shortSummary = summary,
            analogy = "Ibarat generasi jaringan seluler (3G, 4G, 5G), standar Wi-Fi 4, 5, 6, 6E, dan 7 menentukan teknologi pengemasan data yang dipakai HP dan router.",
            actionTips = listOf(
                "Standar aktif mengikuti kemampuan terendah antara HP dan router Anda.",
                "Untuk koneksi paling stabil di tempat padat, utamakan router dan perangkat berstandar Wi-Fi 5 atau Wi-Fi 6 ke atas."
            ),
            glossaryId = "wifi_standards"
        )
    }

    fun explainRoaming(suggestion: RoamingSuggestion): PlainExplanation = PlainExplanation(
        title = "Saran Pindah Titik Akses (Roaming)",
        shortSummary = "HP Anda masih menempel di titik akses yang lemah (${suggestion.currentRssiDbm} dBm), padahal ada titik lain dengan SSID sama yang ${suggestion.gainDb} dB lebih kuat (${suggestion.betterRssiDbm} dBm).",
        analogy = "Seperti tetap berdiri di ujung lorong yang gelap padahal ada lampu yang jauh lebih terang di lorong sebelah. Sinyal lama belum tentu yang terbaik.",
        actionTips = listOf(
            "Matikan lalu nyalakan Wi-Fi di HP untuk memaksa perangkat memilih titik akses terdekat.",
            "Jika memakai mesh, pindahkan node satelit agar tidak terlalu jauh dari area yang sering dipakai.",
            "Untuk router dengan beberapa titik akses, aktifkan fitur roaming/802.11k-v di setelan router bila tersedia."
        ),
        glossaryId = "band_comparison"
    )
}
