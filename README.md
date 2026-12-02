# AirWave — Wi-Fi Channel & Signal Helper

Aplikasi Android **ringan, cepat, dan mudah dipahami** untuk mengecek kondisi jaringan Wi-Fi, menemukan *channel* 2.4 GHz / 5 GHz yang paling sepi, serta mendiagnosis masalah sinyal maupun latensi — lengkap dengan **Penjelasan Gampang** dalam bahasa sehari-hari untuk setiap metrik teknis.

## Fitur Utama (MVP)

- **Status Koneksi Saat Ini**
  - Menampilkan SSID aktif, pita frekuensi (`2.4 GHz` / `5 GHz`), nomor *channel*, jenis keamanan (`WPA2`/`WPA3`), alamat IP router (*gateway*), *link speed* (`Mbps`), lebar jalur (`20/40/80 MHz`), dan kekuatan sinyal (`dBm` + persentase + indikator warna semantik).
  - **Cek Kesehatan Koneksi** (*on-demand*, hemat baterai): menguji *ping* ke router lokal (*gateway*) dan DNS publik (`1.1.1.1` / `9.9.9.9`), mengukur *jitter* dan *packet loss*, serta menyimpulkan apakah kendala berasal dari Wi-Fi lokal atau koneksi internet/ISP.
- **Analisis Channel & Rekomendasi Optimal**
  - Visualisasi berbasis `Canvas` Compose (ringan tanpa pustaka grafik eksternal): kurva *overlap* *channel* 1–13 untuk `2.4 GHz` dan grafik kepadatan untuk `5 GHz`.
  - Perhitungan skor *congestion/overlap* dan rekomendasi *channel* terbaik (`1 / 6 / 11` untuk `2.4 GHz`, non-DFS untuk `5 GHz`).
  - Peringatan otomatis bila router memakai lebar jalur `40 MHz` di pita `2.4 GHz`.
- **Kamus Penjelasan Gampang (Interaktif)**
  - Penjelasan bahasa awam untuk istilah *dBm*, *Channel & Overlap*, perbedaan *2.4 GHz vs 5 GHz*, *Ping/Jitter/Packet Loss*, *Link Speed*, serta panduan mengganti *channel* router (otomatis menampilkan IP *gateway* router Anda).
- **Patuh Aturan Android**
  - Penjelasan jujur soal izin Lokasi, deteksi jika GPS/Lokasi sistem mati, serta informasi *last updated* dan pemberitahuan wajar saat OS menahan pemindaian (*scan throttling*).

## Struktur Proyek

```text
app/src/main/java/com/airwave/wifianalyzer/
├── domain/         # Model murni, kalkulator channel, statistik latensi, kamus & penasihat bahasa awam
├── data/           # WifiRepository (BroadcastReceiver aktif saat UI terbuka) & NetworkHealthTester
└── ui/             # Jetpack Compose + Material 3 (Clean Telemetry, tabular numbers, Canvas chart)
```

## Build Lokal

Prasyarat: **JDK 21** dan **Android SDK (API 35)**.

```bash
# Jalankan unit test
./gradlew testDebugUnitTest

# Build APK Debug
./gradlew assembleDebug

# Build APK Release (minified + shrinkResources)
./gradlew assembleRelease -PversionName=1.0.0 -PversionCode=10000
```

Di Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

## Otomatisasi Release APK (GitHub Actions)

Proyek ini memiliki dua *workflow* di `.github/workflows/`:

1. **`ci.yml`** — Berjalan otomatis di setiap `push` ke `main` dan *pull request* untuk menjalankan unit test serta memverifikasi kompilasi APK debug.
2. **`release.yml`** — Membangun APK *release* yang sudah di-*minify*, di-*sign*, dihitung *checksum* SHA-256-nya, lalu dipublikasikan otomatis ke **GitHub Releases**.

### Cara Memicu Release Baru

- **Opsi 1 — Push Git Tag (`vX.Y.Z`):**
  ```bash
  git tag -a v1.0.1 -m "Release v1.0.1"
  git push origin v1.0.1
  ```
- **Opsi 2 — Manual dari Tab Actions:**
  Buka **Actions → Release APK → Run workflow**, masukkan nomor versi (mis. `1.0.1`), lalu jalankan.

### Signing Keystore (GitHub Secrets)

Agar seluruh rilis APK ditandatangani dengan kunci rilis yang konsisten (sehingga update APK bisa langsung di-install menimpa versi sebelumnya), konfigurasi *repository secrets* berikut:

- `KEYSTORE_BASE64` — isi file `.jks` dalam format Base64
- `KEYSTORE_PASSWORD` — password keystore
- `KEY_ALIAS` — alias kunci di dalam keystore
- `KEY_PASSWORD` — password alias kunci

*(Jika secrets belum diisi, workflow tetap menghasilkan APK yang ditandatangani dengan keystore sementara agar tetap bisa langsung di-install.)*

## Spesifikasi Acuan

- [Product Requirements Document (PRD)](product_requirements_document_wi_fi_channel_signal_helper.md)
- [Panduan Desain UI & Arsitektur Tampilan](panduan_desain_ui_arsitektur_tampilan.md)
