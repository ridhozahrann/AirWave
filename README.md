# AirWave — Wi-Fi Channel & Signal Helper

Aplikasi Android **ringan, cepat, dan mudah dipahami** untuk mengecek kondisi jaringan Wi-Fi, menemukan *channel* 2.4 GHz / 5 GHz / 6 GHz yang paling sepi, serta mendiagnosis masalah sinyal maupun latensi — lengkap dengan **Penjelasan Gampang** dalam bahasa sehari-hari untuk setiap metrik teknis.

## Fitur Utama

- **Status Koneksi Saat Ini**
  - Menampilkan SSID aktif, pita frekuensi (`2.4 GHz` / `5 GHz` / `6 GHz`), nomor *channel*, jenis keamanan (`WPA2`/`WPA3`), alamat IP router (*gateway*), *link speed* (`Mbps`), lebar jalur (`20/40/80/160/320 MHz`), dan kekuatan sinyal (`dBm` + persentase + indikator warna semantik).
  - **Riwayat sinyal** tiga menit terakhir untuk melihat apakah sinyal melemah saat Anda berpindah posisi.
  - **Cek Kesehatan Koneksi** (*on-demand*, hemat baterai): menguji *ping* ke router lokal (*gateway*) dan DNS publik (`1.1.1.1` / `9.9.9.9`), mengukur *jitter* dan *packet loss*, serta menyimpulkan apakah kendala berasal dari Wi-Fi lokal atau koneksi internet/ISP.
  - Router yang memblokir ICMP/TCP tidak lagi otomatis dituduh sebagai Wi-Fi lemah.
- **Analisis Channel & Rekomendasi Optimal**
  - Visualisasi berbasis `Canvas` Compose (ringan tanpa pustaka grafik eksternal): kurva *overlap* `2.4 GHz`, grafik kepadatan `5 GHz`, dan grafik kepadatan `6 GHz`.
  - Perhitungan skor *congestion/overlap* dan rekomendasi *channel* terbaik (`1 / 6 / 11` untuk `2.4 GHz`, non-DFS untuk `5 GHz`, channel lega untuk `6 GHz`).
  - Peringatan otomatis bila router memakai lebar jalur `40 MHz` di pita `2.4 GHz`.
  - **Deteksi sticky AP/roaming**: memberi saran pindah titik akses jika HP masih menempel di titik lemah padahal ada titik lain dengan SSID sama yang jauh lebih kuat.
  - Label vendor router (best-effort dari OUI BSSID) dan status `Belum Ada Data Pindai` yang jujur saat belum ada hasil scan.
- **Walk-Test Ruangan**
  - Catat kekuatan sinyal per titik (mis. dekat router, kamar tengah, kamar belakang), lihat titik terkuat/terlemah, dan bandingkan rata-rata.
  - Data walk-test disimpan lokal dan ikut masuk ke laporan CSV.
- **Ekspor & Aksi Cepat**
  - Ekspor laporan CSV berisi jaringan terhubung, analisis channel, daftar AP di sekitar, dan titik walk-test.
  - Tombol langsung ke halaman admin router dari alamat gateway.
- **Pembaruan Tanpa Uninstall**
  - Pemeriksa pembaruan memakai GitHub Releases API, mengunduh APK resmi, memverifikasi checksum SHA-256, lalu membuka pemasang Android.
  - APK rilis selalu ditandatangani dengan kunci yang sama dan `versionCode` yang selalu naik, sehingga update bisa dipasang menimpa versi lama tanpa menghapus aplikasi.
- **Kamus Penjelasan Gampang (Interaktif)**
  - Penjelasan bahasa awam untuk istilah *dBm*, *Channel & Overlap*, perbedaan *2.4 GHz vs 5 GHz vs 6 GHz*, *Ping/Jitter/Packet Loss*, *Link Speed*, vendor/OUI, serta panduan mengganti *channel* router (otomatis menampilkan IP *gateway* router Anda).
- **Patuh Aturan Android**
  - Penjelasan jujur soal izin Lokasi (Fine vs Coarse), deteksi jika GPS/Lokasi sistem mati, serta informasi *last updated* dan pemberitahuan wajar saat OS menahan pemindaian (*scan throttling*).

## Struktur Proyek

```text
app/src/main/java/com/airwave/wifianalyzer/
├── domain/         # Model murni, kalkulator channel, roaming, statistik latensi, kamus & penasihat bahasa awam
├── data/           # WifiRepository, NetworkHealthTester, UpdateChecker, ReportExporter, WalkTestStore
└── ui/             # Jetpack Compose + Material 3 (Clean Telemetry, tabular numbers, Canvas chart)
```

## Build Lokal

Prasyarat: **JDK 21** dan **Android SDK (API 35)**.

Versi default dibaca dari `version.properties`, jadi build lokal cukup:

```bash
# Jalankan unit test
./gradlew testDebugUnitTest

# Build APK Debug
./gradlew assembleDebug

# Build APK Release (minified + shrinkResources + signed)
./gradlew assembleRelease
```

Di Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

Untuk menimpa versi secara sementara (mis. saat menguji update):

```bash
./gradlew assembleRelease -PversionName=1.2.1 -PversionCode=10201
```

### Signing Release Lokal

Buat/isi file `keystore/keystore-credentials.txt` (sudah di-*gitignore*):

```text
KEYSTORE_PATH=C:\path\keystore\airwave-release.jks
KEY_ALIAS=airwave
PASSWORD=password-keystore-dan-key
```

`assembleRelease` akan gagal jika kredensial signing tidak tersedia. Ini disengaja: APK rilis tidak boleh jatuh ke kunci sementara yang berbeda, karena pengguna harus meng-uninstall aplikasi lama untuk memasangnya.

## Otomatisasi Release APK (GitHub Actions)

Proyek ini memiliki dua *workflow* di `.github/workflows/`:

1. **`ci.yml`** — Berjalan otomatis di setiap `push` ke `main` dan *pull request* untuk menjalankan unit test serta memverifikasi kompilasi APK debug.
2. **`release.yml`** — Membangun APK *release* yang sudah di-*minify*, di-*sign*, diverifikasi sertifikat/versinya, dihitung *checksum* SHA-256-nya, lalu dipublikasikan otomatis ke **GitHub Releases**.

### Cara Memicu Release Baru

1. Naikkan `versionName` dan `versionCode` di `version.properties` (mis. `1.2.0` / `10200`).
2. Commit perubahan tersebut.
3. Pilih salah satu:

- **Opsi 1 — Push Git Tag (`vX.Y.Z`):**
  ```bash
  git tag -a v1.2.0 -m "Release v1.2.0"
  git push origin v1.2.0
  ```
- **Opsi 2 — Manual dari Tab Actions:**
  Buka **Actions → Release APK → Run workflow**, masukkan nomor versi (mis. `1.2.0`), lalu jalankan.

Workflow akan menolak rilis jika versi tag tidak sama dengan `version.properties`.

### Signing Keystore (GitHub Secrets)

Agar seluruh rilis APK ditandatangani dengan kunci rilis yang konsisten (sehingga update APK bisa langsung di-install menimpa versi sebelumnya), konfigurasi *repository secrets* berikut:

- `KEYSTORE_BASE64` — isi file `.jks` dalam format Base64
- `KEYSTORE_PASSWORD` — password keystore
- `KEY_ALIAS` — alias kunci di dalam keystore
- `KEY_PASSWORD` — password alias kunci

Keempat secret bersifat **wajib**. Workflow tidak lagi membuat keystore sementara. Sebelum publish, workflow juga memverifikasi:

- sertifikat APK sama dengan kunci rilis AirWave yang stabil;
- `versionCode`/`versionName` di APK sesuai tag;
- `versionCode` lebih besar dari rilis terbaru di GitHub Releases.

## Spesifikasi Acuan

- [Product Requirements Document (PRD)](product_requirements_document_wi_fi_channel_signal_helper.md)
- [Panduan Desain UI & Arsitektur Tampilan](panduan_desain_ui_arsitektur_tampilan.md)
