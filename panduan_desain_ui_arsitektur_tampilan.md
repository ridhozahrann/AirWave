# UI & Design System Specification — Wi-Fi Channel & Signal Helper

Dokumen ini menjadi acuan tampilan aplikasi agar tetap ringan, cepat dibaca, tidak bertele-tele, dan langsung memisahkan **data teknis** dengan **penjelasan bahasa sehari-hari**.

---

## 1. Pendekatan UI: Clean Telemetry di atas Material 3

Aplikasi menggunakan **Jetpack Compose + Material 3**, tetapi *styling*-nya diarahkan ke tampilan *network utility* yang padat informasi, kontras tinggi, dan minim dekorasi.

* **Hindari:** *Card* bertumpuk-tumpuk dengan *padding* berlebih, ilustrasi besar yang memakan setengah layar, atau animasi berat yang terus berjalan saat diam.
* **Utamakan:** Hierarki angka yang jelas, pemisah garis tipis (`1.dp` `outlineVariant`), jarak komponen konsisten (`8.dp` / `12.dp` / `16.dp`), dan respons langsung saat data diperbarui.

---

## 2. Tipografi & Warna

### Tipografi
* **Angka Teknis (`dBm`, `Mbps`, `ms`, nomor Channel):** Gunakan `fontFeatureSettings = "tnum"` (*tabular numbers*) agar posisi angka tidak bergeser ke kiri-kanan saat nilai berubah secara *real-time*.
* **Label & Penjelasan Gampang:** Gunakan ukuran teks standar yang nyaman dibaca (`bodyMedium` / `bodySmall`) dengan kontras tinggi.

### Warna Semantik (Status Jaringan)
Gunakan warna hanya untuk memberi arti status kondisi jaringan:
* **Hijau (Bagus / Sepi):** Sinyal kuat (`> -65 dBm`), latensi rendah, atau *channel* direkomendasikan.
* **Kuning / Amber (Sedang / Mulai Padat):** Sinyal cukup (`-65` s.d. `-75 dBm`), mulai ada *overlap* *channel*.
* **Merah (Lemah / Macet):** Sinyal buruk (`< -75 dBm`), *packet loss* tinggi, atau *channel* sangat bertabrakan.
* **Netral (Surface):** Latar belakang bersih (mendukung *Light Mode* dan *Dark Mode* bawaan sistem).

---

## 3. Struktur Navigasi (Maksimal 3 Tab)

Gunakan `NavigationBar` bawah yang ringkas dengan 3 menu utama:

1. **Status (Beranda):** Kondisi Wi-Fi yang sedang terhubung + tes *ping/jitter* cepat.
2. **Channel:** Analisis kepadatan *channel* 2.4 GHz & 5 GHz + rekomendasi *channel* paling sepi.
3. **Kamus (Info):** Daftar istilah jaringan dengan bahasa awam untuk pengguna yang ingin belajar lebih lanjut.

---

## 4. Layout Layar Utama

### A. Tab 1: Status Koneksi
* **Header Koneksi:** Nama SSID, pita frekuensi (`2.4 GHz` / `5 GHz`), nomor *channel*, dan status keamanan (`WPA2`/`WPA3`).
* **Kartu Utama Sinyal:**
  * Angka besar kekuatan sinyal (contoh: `-58 dBm`) + indikator visual bar/persentase.
  * *Link Speed* (`144 Mbps`) dan frekuensi (`2437 MHz`).
  * **Kotak Penjelasan Gampang** tepat di bawahnya: *"Sinyal kuat. Aman untuk video call dan streaming tanpa putus."*
* **Panel Cek Kesehatan Koneksi:**
  * Tombol **"Tes Koneksi Sekarang"** (tidak jalan terus-menerus demi hemat baterai).
  * Hasil singkat: *Ping Router* (`3 ms`), *Ping Internet* (`26 ms`), *Jitter* (`4 ms`), *Packet Loss* (`0%`).
  * Kesimpulan singkat: *"Wi-Fi ke router lancar, koneksi internet stabil."*

### B. Tab 2: Analisis Channel
* **Toggle Pita Frekuensi:** Pemilih cepat `2.4 GHz` | `5 GHz`.
* **Banner Rekomendasi Utama:**
  * Sorotan jelas di bagian atas: **"Saran Terbaik: Gunakan Channel 11"**
  * Alasan singkat: *"Paling sedikit bertabrakan dengan 6 Wi-Fi di sekitar Anda."*
* **Grafik / Bar Kepadatan Channel:**
  * Visualisasi sederhana berbasis `Canvas` Compose (ringan, tanpa *library* *chart* eksternal).
  * Menampilkan posisi *channel* Wi-Fi Anda dibanding Wi-Fi tetangga.
* **Peringatan Konfigurasi (Jika Terdeteksi):**
  * Muncul otomatis hanya jika ada masalah nyata, misalnya: *"Router Anda memakai lebar jalur 40 MHz di 2.4 GHz. Ini rawan tabrakan dengan Wi-Fi tetangga—disarankan ubah ke 20 MHz di setelan router."*

### C. Tab 3: Kamus Penjelasan Gampang
* Daftar item yang bisa diketuk (*expandable list*) berisi:
  * **Apa itu dBm (Kekuatan Sinyal)?**
  * **Apa itu Channel & Overlap?**
  * **Bedanya 2.4 GHz vs 5 GHz?**
  * **Apa itu Ping, Jitter, dan Packet Loss?**
  * **Cara Ganti Channel di Router (Panduan Singkat)**

---

## 5. Komponen Wajib: Pola "Teknis + Penjelasan Gampang"

Buat satu komponen Compose yang dapat dipakai ulang (`MetricWithPlainInfo`) untuk menjaga konsistensi di seluruh layar:

* **Baris Atas:** Nama metrik + Nilai teknis (`tnum`) + Ikon `?` kecil.
* **Baris Bawah (Subtle Container):** 1–2 kalimat singkat arti praktis dari nilai tersebut.
* **Interaksi:** Jika pengguna mengetuk kartu atau ikon `?`, muncul `ModalBottomSheet` ringkas berisi analogi sederhana dan langkah perbaikan.

---

## 6. State Khusus yang Harus Ditangani di UI

* **Izin Lokasi Belum Diberikan:** Tampilkan layar penjelasan jujur bahwa Android mewajibkan izin lokasi untuk membaca daftar Wi-Fi sekitar (aplikasi tidak menyimpan atau mengirim lokasi pengguna), disertai tombol langsung ke pengaturan izin.
* **GPS / Lokasi Sistem Mati:** Tampilkan banner peringatan dengan tombol pintas untuk mengaktifkan lokasi sistem.
* **Android Scan Throttling:** Tampilkan label kecil *"Terakhir diperbarui: 12 detik lalu"*. Jika pengguna menekan *refresh* terlalu cepat dan OS menahan pemindaian, tampilkan info singkat bahwa Android membatasi frekuensi *scan* otomatis.