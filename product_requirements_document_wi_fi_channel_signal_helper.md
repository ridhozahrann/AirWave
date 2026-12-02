# Product Requirements Document (PRD)
**Nama Proyek (Draft):** AirWave / Wi-Fi Channel & Signal Helper *(Lightweight Android Utility)*  
**Platform:** Android (Kotlin / Jetpack Compose atau XML ringan)  
**Target Pengguna:** Pengguna umum, *home network tinkerer*, anak kos/keluarga, dan siapa saja yang ingin memperbaiki Wi-Fi lemot atau putus-putus tanpa pusing istilah jaringan.

---

## 1. Ringkasan Produk & Visi
Aplikasi Android **ringan, cepat, dan mudah dipahami** untuk membantu pengguna mengecek kondisi jaringan Wi-Fi, menemukan *channel* 2.4 GHz / 5 GHz yang paling kosong atau optimal, serta mendiagnosis masalah sinyal maupun latensi.

Setiap istilah teknis (seperti *channel overlap*, RSSI / *dBm*, *jitter*, *packet loss*, atau *channel width* 40 MHz) **wajib** disertai penjelasan bahasa sehari-hari (**"Penjelasan Gampang"**) yang ringkas agar pengguna awam langsung paham artinya dan tahu tindakan apa yang perlu dilakukan.

---

## 2. Prinsip Utama Produk
1. **Ringan & Hemat Sumber Daya:** Ukuran APK kecil, konsumsi RAM rendah, tanpa *background service* berat yang menguras baterai, dan tidak memaksa *scan* agresif yang menabrak batas *scan throttling* Android.
2. **Mudah Dipahami (Technical + Plain Language):** Angka teknis dan istilah jaringan selalu berdampingan dengan arti praktisnya (contoh: `-65 dBm` → *"Sinyal bagus, aman buat streaming & main game"*).
3. **Actionable (Jelas Harus Ngapain):** Tidak sekadar menampilkan data mentah, tetapi memberi saran konkret (contoh: *"Ganti channel Wi-Fi ke Channel 11"* atau *"Geser router lebih dekat ke tengah ruangan"*).
4. **Minim Friksi & Bebas Clutter:** Navigasi simpel (maksimal 3–4 tab), panduan izin lokasi jelas, dan tidak dipenuhi elemen dekoratif berat.

---

## 3. Target Pengguna & User Stories
* **Pengguna Sehari-hari / Anak Kos:**  
  *"Wi-Fi di kamar sering lemot padahal di dekat router kencang. Aku mau tahu sinyalku bagus atau nggak, dan harus pindah posisi ke mana."*
* **Pengelola Wi-Fi Rumah / Kos:**  
  *"Banyak Wi-Fi tetangga di sekitar. Aku mau tahu channel mana yang paling sepi biar jaringan nggak saling tabrakan."*
* **Pemula Teknis / Student:**  
  *"Aku lihat istilah 2.4 GHz, 5 GHz, RSSI, dan jitter. Aku mau tahu angka aslinya sekaligus arti sederhananya."*

---

## 4. Cakupan Fitur (MVP vs. V1.1+)

### A. MVP (Wajib Ada di Rilis Pertama)
1. **Dashboard Status Koneksi Saat Ini**
   * Menampilkan SSID aktif, *band* (2.4 GHz / 5 GHz), *channel*, kekuatan sinyal (`dBm` + indikator status mudah), dan *link speed* (`Mbps`).
   * Tombol **"Cek Kesehatan Koneksi"** (uji *ping* & *jitter* singkat ke *gateway* lokal dan DNS publik seperti `9.9.9.9` atau `1.1.1.1`) untuk membedakan masalah *link* Wi-Fi lokal vs. koneksi internet.
   * **Penjelasan Gampang** per metrik (dapat dibuka melalui ikon `?` atau kartu ringkas tepat di bawah angka teknis).
2. **Analisis Channel & Rekomendasi Channel Optimal**
   * Daftar dan visualisasi sederhana jaringan sekitar pada pita 2.4 GHz dan 5 GHz.
   * Perhitungan *congestion/overlap* berdasarkan kepadatan *channel* dan kekuatan sinyal (`dBm`) jaringan tetangga.
   * **Rekomendasi Channel Terbaik** yang ditulis lugas (contoh: *"Rekomendasi 2.4 GHz: Channel 11 — paling sedikit tabrakan dengan Wi-Fi sekitar"*).
   * Penjelasan singkat mengapa *channel* bisa macet, termasuk peringatan otomatis jika *router* menggunakan *channel width* lebar (seperti `40 MHz` di 2.4 GHz).
3. **Kartu "Penjelasan Gampang" (Glossary Interaktif)**
   * Kamus istilah singkat berbahasa santai: apa itu *Channel*, *Overlap/Interferensi*, *dBm/RSSI*, *2.4 GHz vs 5 GHz*, *Ping & Jitter*, dan *Packet Loss*.
4. **Panduan Izin & Status Scan yang Jelas**
   * Penjelasan ramah mengapa Android membutuhkan izin Lokasi (*Location*) untuk memindai Wi-Fi.
   * Tombol pintas menuju pengaturan sistem jika izin ditolak atau GPS belum aktif.
   * Indikator waktu pemindaian terakhir (*last updated*) serta pemberitahuan wajar saat OS membatasi frekuensi *scan* (*scan throttling*).

### B. Rilis Berikutnya (Post-MVP / V1.1+)
1. **Walk-Test / Cek Sinyal Antar Titik Ruangan:** Tandai titik lokasi (misalnya *Kamar*, *Ruang Tamu*, *Lantai 2*) dan bandingkan kualitas sinyal serta *ping* di tiap titik.
2. **Deteksi Roaming / Sticky AP:** Peringatan jika perangkat bertahan di *access point* dengan sinyal lemah padahal tersedia sinyal yang jauh lebih kuat di dekatnya.
3. **Info Detail Jaringan (Lanjutan):** Jenis keamanan jaringan (`WPA2` / `WPA3` / `Open`), BSSID/MAC, *channel width*, dan nama *vendor* perangkat.

---

## 5. Standar Penyajian "Teknis + Penjelasan Gampang"
Agar konsisten di seluruh layar aplikasi, setiap informasi teknis mengikuti pola berikut:

| Metrik / Kondisi | Tampilan Teknis | Penjelasan Gampang (Bahasa Awam) |
| :--- | :--- | :--- |
| **Kekuatan Sinyal** | `-58 dBm` \| *Link Speed:* `144 Mbps` (2.4 GHz, Ch 6) | **Sinyal kuat.** Aman untuk *video call*, *streaming* HD, dan *game online* tanpa sering putus. |
| **Channel Overlap** | `Channel 6` — *High overlap* dengan 4 AP (`-62 dBm` s.d. `-75 dBm`) | **Jalur lagi ramai.** Bayangin 5 mobil lewat jalan sempit barengan—kecepatan bisa turun meski sinyalnya penuh. Coba ganti ke *channel* yang lebih sepi di setelan *router*. |
| **Ping & Jitter** | *Gateway* `3 ms` \| *Internet* `28 ms` (*Jitter* `4 ms`) | **Respon cepat dan stabil.** *Jitter* rendah artinya jeda antar paket sangat kecil, jadi koneksi terasa rata. |

---

## 6. Kebutuhan Teknis & Performa (Fokus Aplikasi Ringan)
* **Arsitektur Bersih & Ringan:** Pisahkan logika pemindaian Wi-Fi, perhitungan skor *channel*, dan pengujian latensi dari lapisan UI agar tampilan tetap mulus.
* **Patuh Android Scan Throttling:** Hindari *loop* `startScan()` secara terus-menerus; manfaatkan *broadcast receiver* hasil *scan* sistem, tampilkan waktu pembaruan terakhir, dan berikan umpan balik yang jelas ketika Android membatasi pemindaian.
* **Uji Latensi Efisien:** Gunakan *ping* atau koneksi *socket* singkat dengan batas waktu (*timeout*) yang terukur serta opsi pembatalan agar proses tidak menggantung saat jaringan terputus.
* **Ukuran APK & Aset Minimal:** Hindari pustaka grafik pihak ketiga yang berat; gunakan komponen UI standar dan grafik vektor/Canvas sederhana agar ukuran aplikasi tetap kecil dan cepat dibuka.

---

## 7. Metrik Keberhasilan (Success Metrics)
* **Performa Ringan:** Ukuran APK kecil dan waktu buka aplikasi (*cold start*) cepat di perangkat *entry-level* maupun *mid-range*.
* **Kejelasan Informasi:** Pengguna awam dapat memahami arti status koneksi dan saran perbaikan tanpa perlu mencari istilah teknis di luar aplikasi.
* **Kecepatan Alur Utama:** Pengguna dapat membuka aplikasi, melihat skor *channel* optimal, dan membaca rekomendasi dalam waktu kurang dari 30 detik.

---

## 8. Risiko & Mitigasi
* **Pembatasan Pemindaian Wi-Fi pada Versi Android Modern:** Tangani *permission* dan status layanan lokasi dengan layar panduan yang jelas serta pesan *fallback* yang informatif saat pemindaian dibatasi sistem.
* **Rekomendasi Channel di Lingkungan Sangat Padat:** Sertakan alasan singkat di balik skor rekomendasi (misalnya tingkat interferensi terendah) agar pengguna memahami dasar saran tersebut.