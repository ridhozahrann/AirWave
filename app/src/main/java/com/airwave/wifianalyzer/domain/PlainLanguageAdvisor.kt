package com.airwave.wifianalyzer.domain

import com.airwave.wifianalyzer.domain.model.ChannelAnalysisResult
import com.airwave.wifianalyzer.domain.model.CongestionLevel
import com.airwave.wifianalyzer.domain.model.ConnectedWifiInfo
import com.airwave.wifianalyzer.domain.model.LatencyProbeResult
import com.airwave.wifianalyzer.domain.model.PlainExplanation
import com.airwave.wifianalyzer.domain.model.SignalQuality
import com.airwave.wifianalyzer.domain.model.WifiBand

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
            }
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
            title = "Link Speed & Frekuensi",
            shortSummary = shortSummary,
            analogy = "Link speed itu seperti lebar jalan tol antara HP Anda dan router. Bukan kecepatan paket internet dari provider, melainkan batas maksimum data yang bisa lewat di udara.",
            actionTips = listOf(
                "Kecepatan internet nyata biasanya sekitar 50–70% dari angka link speed jika jalur sedang sepi.",
                "Jika link speed turun drastis di bawah 50 Mbps, perbaiki kekuatan sinyal atau pindah ke channel yang lebih kosong."
            )
        )
    }

    fun explainChannelWidth(widthMhz: Int?, band: WifiBand): PlainExplanation {
        val w = widthMhz ?: 20
        val shortSummary = if (band == WifiBand.BAND_24_GHZ && w >= 40) {
            "Lebar jalur $w MHz di 2.4 GHz terlalu lebar—memakan hampir separuh pita dan mudah bertabrakan dengan Wi-Fi tetangga."
        } else {
            "Lebar jalur $w MHz di pita ${band.label} menentukan seberapa lebar 'lajur jalan' yang dipakai router Anda."
        }
        return PlainExplanation(
            title = "Lebar Jalur ($w MHz)",
            shortSummary = shortSummary,
            analogy = "20 MHz itu 1 lajur jalan, 40 MHz itu 2 lajur, dan 80 MHz itu 4 lajur. Lajur lebar memang muat lebih banyak data, tapi di tempat ramai (khususnya 2.4 GHz) justru bikin sering senggolan.",
            actionTips = if (band == WifiBand.BAND_24_GHZ) {
                listOf(
                    "Di 2.4 GHz, sangat disarankan memakai 20 MHz agar tidak bertabrakan dengan tetangga.",
                    "Gunakan channel 1, 6, atau 11 agar tidak saling tumpang tindih."
                )
            } else {
                listOf(
                    "Di 5 GHz, ruang channel jauh lebih luas sehingga 40 MHz atau 80 MHz umumnya aman dipakai."
                )
            }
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
            )
        )
    }

    fun explainGatewayPing(result: LatencyProbeResult?): PlainExplanation {
        val ping = result?.gatewayPingMs
        val summary = when {
            result == null -> "Tekan 'Tes Koneksi Sekarang' untuk mengukur waktu respon dari HP Anda ke router."
            ping == null -> "Router tidak merespons uji ping. Pastikan HP terhubung dengan benar ke Wi-Fi."
            ping <= 10.0 -> "Respon router sangat cepat (${"%.1f".format(ping)} ms). Jalur Wi-Fi di ruangan Anda mulus."
            ping <= 25.0 -> "Respon router cukup baik (${"%.1f".format(ping)} ms), masih wajar untuk penggunaan normal."
            else -> "Respon router lambat (${"%.1f".format(ping)} ms). Ada gangguan di sinyal Wi-Fi atau channel sedang padat."
        }
        return PlainExplanation(
            title = "Ping Router (Gateway)",
            shortSummary = summary,
            analogy = "Ping router mengukur waktu bolak-balik pesan dari HP ke router Wi-Fi di rumah Anda—ibarat memanggil orang di ruangan yang sama.",
            actionTips = listOf(
                "Jika Ping Router tinggi (> 25 ms) tapi Ping Internet ikut tinggi, perbaiki dulu Wi-Fi lokal Anda (dekati router atau ganti channel).",
                "Jika Ping Router kecil (< 10 ms) tapi Ping Internet tinggi, berarti Wi-Fi Anda sehat dan masalah ada pada jaringan ISP."
            )
        )
    }

    fun explainInternetPing(result: LatencyProbeResult?): PlainExplanation {
        val ping = result?.internetPingMs
        val summary = when {
            result == null -> "Menguji koneksi ke server DNS publik (${"1.1.1.1 / 9.9.9.9"}) untuk mengetahui kesehatan internet luar."
            ping == null -> "Server internet tidak dapat dijangkau. Cek status modem atau kuota/langganan ISP Anda."
            ping <= 40.0 -> "Respon internet cepat (${"%.0f".format(ping)} ms). Nyaman untuk game online dan meeting video."
            ping <= 80.0 -> "Respon internet sedang (${"%.0f".format(ping)} ms). Masih aman untuk streaming dan browsing."
            else -> "Respon internet lambat (${"%.0f".format(ping)} ms). Halaman web atau game akan terasa ada jeda."
        }
        return PlainExplanation(
            title = "Ping Internet",
            shortSummary = summary,
            analogy = "Jika Ping Router adalah memanggil orang serumah, Ping Internet adalah waktu tempuh mengirim paket ke luar kota lewat jalan raya ISP.",
            actionTips = listOf(
                "Bandingkan dengan Ping Router untuk tahu sumber masalahnya: lokal Wi-Fi atau provider internet.",
                "Periksa apakah ada perangkat lain di rumah yang sedang mengunduh file besar atau update game."
            )
        )
    }

    fun explainJitter(result: LatencyProbeResult?): PlainExplanation {
        val jitter = result?.internetJitterMs
        val summary = when {
            result == null || jitter == null -> "Jitter menunjukkan seberapa konsisten jeda antar paket internet."
            jitter <= 8.0 -> "Jitter sangat rendah (${"%.1f".format(jitter)} ms). Koneksi rata dan stabil tanpa lonjakan lag."
            jitter <= 20.0 -> "Jitter sedang (${"%.1f".format(jitter)} ms). Browsing aman, namun suara video call sesekali bisa sedikit patah."
            else -> "Jitter tinggi (${"%.1f".format(jitter)} ms). Koneksi naik-turun sehingga video call dan game mudah patah-patah."
        }
        return PlainExplanation(
            title = "Jitter (Kestabilan Jeda)",
            shortSummary = summary,
            analogy = "Bayangkan mengetuk meja dengan ketukan teratur 'tuk-tuk-tuk' (jitter rendah) dibanding ketukan acak 'tuk... tuk-tuk..... tuk' (jitter tinggi). Game dan video call butuh ketukan yang rata.",
            actionTips = listOf(
                "Jitter tinggi sering muncul saat sinyal Wi-Fi melemah atau ada perangkat yang menyedot bandwidth upload.",
                "Pindah ke pita 5 GHz atau channel 2.4 GHz yang sepi biasanya langsung menurunkan jitter."
            )
        )
    }

    fun explainPacketLoss(result: LatencyProbeResult?): PlainExplanation {
        val maxLoss = maxOf(result?.gatewayLossPercent ?: 0, result?.internetLossPercent ?: 0)
        val summary = when {
            result == null -> "Packet loss mengukur persentase paket data yang hilang di tengah jalan."
            maxLoss == 0 -> "0% packet loss. Semua paket tes sampai dengan utuh tanpa hilang."
            maxLoss < 15 -> "Ada sedikit paket hilang ($maxLoss%). Koneksi masih jalan tetapi mulai terasa tersendat."
            else -> "Packet loss tinggi ($maxLoss%). Banyak data gagal sampai sehingga koneksi sering macet atau putus."
        }
        return PlainExplanation(
            title = "Packet Loss (Paket Hilang)",
            shortSummary = summary,
            analogy = "Seperti mengirim 10 surat dan 2 di antaranya hilang di jalan. Pengirim harus menulis ulang surat yang hilang, sehingga percakapan jadi melambat.",
            actionTips = listOf(
                "Jika paket hilang terjadi sudah di level Router, kurangi jarak ke router atau ganti channel Wi-Fi.",
                "Jika router 0% loss tapi internet ada loss, coba restart modem/router atau hubungi penyedia internet."
            )
        )
    }
}
