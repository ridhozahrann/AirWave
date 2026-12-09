<p align="center">
  <img src="docs/logo.svg" width="120" height="120" alt="AirWave logo">
</p>

<h1 align="center">AirWave</h1>

<p align="center">Wi-Fi channel analysis and signal diagnostics for Android.</p>

<p align="center">
  <a href="https://github.com/ridhozahrann/AirWave/releases/latest"><img src="https://img.shields.io/github/v/release/ridhozahrann/AirWave?style=flat-square&label=release" alt="Latest release"></a>
  <a href="https://github.com/ridhozahrann/AirWave/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/ridhozahrann/AirWave/ci.yml?branch=main&style=flat-square&label=CI" alt="CI status"></a>
  <img src="https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Android 8.0 or newer">
  <img src="https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.1">
</p>

## Overview

AirWave reads the Wi-Fi network the device is connected to and the access points visible around it. It shows channel occupancy on 2.4, 5 and 6 GHz, recommends the least congested channel, measures latency to the local gateway and public resolvers, and records signal strength while you move through a building. Every metric is paired with a plain-language explanation, and the collected data can be exported as CSV.

The app is written in Kotlin with Jetpack Compose and uses no third-party charting or networking libraries. The in-app copy is currently in Indonesian.

## Features

### Connection status

- Active SSID, band, channel, security type, gateway address, local IP, DNS servers, link speed, channel width and signal strength, with a semantic color indicator.
- Three-minute signal history so a drop can be tied to a change of position.
- On-demand health check that pings the gateway and public DNS resolvers, measures jitter and packet loss, and separates local Wi-Fi problems from upstream or ISP problems.
- Routers that drop ICMP or common probe ports are reported as inconclusive instead of being counted as weak Wi-Fi.
- Optional throughput test (download/upload/latency) against Cloudflare's public speed-test endpoints, with a plain-language verdict and a data-usage note before it runs.
- Every test result shows its age ("Terakhir tes: 3 menit lalu") so a stale reading is never mistaken for a fresh one.

### Channel analysis

- Overlap curve for 2.4 GHz and density charts for 5 and 6 GHz, drawn directly on a Compose `Canvas`.
- Congestion score and recommended channel: 1, 6 or 11 on 2.4 GHz, non-DFS channels on 5 GHz, and clear channels on 6 GHz.
- Warning when a 40 MHz channel width is used on 2.4 GHz.
- Preferred Scanning Channel (PSC) recommendations on 6 GHz so Wi-Fi 6E/7 clients can discover the network quickly.
- Warning when channels 1, 6 and 11 on 2.4 GHz are all saturated, and crowded-channel warnings on 5 and 6 GHz.
- A rolling scan history of the last 50 scans (access point count, connected SSID, channel and RSSI) shown on the Channel screen, with a trend sparkline and a "show all" toggle.
- Sticky-AP detection when the device stays on a weak access point while a stronger one with the same SSID is available.
- Security warnings when the connected network is Open, WEP or legacy WPA, plus a count of nearby Open/WEP networks strong enough to matter.
- Vendor label derived from the BSSID OUI when a match exists.

### Walk test

- Record signal strength at labelled locations, such as next to the router, the middle of the room and the far room.
- Compare the strongest and weakest points and the average across the run, plus the best and worst gateway ping per point.
- Results are stored on the device and included in the CSV report. Existing points can still be exported or deleted while Wi-Fi is off.

### Settings

- Light, dark or system theme, persisted across restarts.
- Optional auto-refresh that rescans once a minute while the app is open, so changes in the radio environment show up without pressing the scan button.
- Version info and a privacy note (everything runs on-device; no server, account or ads) with a shortcut to the system app settings.

### Reports and shortcuts

- CSV export covering the current connection, channel analysis, nearby access points and walk-test points.
- One-tap shortcut to the router administration page, using the detected gateway address.

### Updates

- Checks the GitHub Releases API, downloads the published APK, verifies its SHA-256 digest and signer certificate, and opens the system installer. If installing from unknown sources is disabled, it opens the right settings page and resumes the install when you return.
- Release builds are signed with a stable key and a monotonically increasing `versionCode`, so an update installs over the existing app without uninstalling it first.

### Glossary

- Plain-language entries for dBm, channel overlap, the differences between 2.4, 5 and 6 GHz, ping, jitter, packet loss, link speed, OUI and vendor names, and changing the channel on a router.

### Android behaviour

- Distinguishes fine from coarse location permission and explains why a scan needs fine location.
- Detects when system location is disabled.
- Shows the last scan time and explains scan throttling applied by the OS.

## Requirements

| Component | Version |
| --- | --- |
| JDK | 21 |
| Android SDK Platform | 36 |
| Minimum Android | 8.0 (API 26) |
| Target Android | 16 (API 36) |

## Install

Download `AirWave-vX.Y.Z.apk` from the [latest release](https://github.com/ridhozahrann/AirWave/releases/latest) and open it on the device. Android 8.0 or newer is required.

Published APKs use the same signing certificate and an increasing `versionCode`, so a new release can be installed directly over an older one. Debug builds use the `.debug` application ID suffix and can be installed alongside the release build.

## Build

```bash
# Unit tests
./gradlew testDebugUnitTest

# Debug APK
./gradlew assembleDebug

# Release APK (minified, resources shrunk, signed)
./gradlew assembleRelease
```

On Windows PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

### Versioning

`version.properties` is the source of truth for local builds:

```properties
versionName=1.2.1
versionCode=10201
```

`versionCode` is derived from the semantic version as `major * 10000 + minor * 100 + patch`. A version can be overridden for a one-off build:

```bash
./gradlew assembleRelease -PversionName=1.2.1 -PversionCode=10201
```

### Release signing

Create `keystore/keystore-credentials.txt` (ignored by Git):

```text
KEYSTORE_PATH=C:\path\keystore\airwave-release.jks
KEY_ALIAS=airwave
PASSWORD=keystore-and-key-password
```

`assembleRelease` fails when these credentials are missing. This is intentional: an APK signed with a different key cannot be installed over the existing app, so the build never falls back to a temporary keystore.

## Continuous integration

Two workflows live in `.github/workflows/`:

- `ci.yml` runs on every push to `main` and on pull requests. It executes the unit tests and builds a debug APK.
- `release.yml` runs on a `v*` tag or from the Actions tab. It runs the tests, builds and signs the release APK, verifies it, and publishes it to GitHub Releases.

### Cutting a release

1. Set `versionName` and `versionCode` in `version.properties` to the new version.
2. Commit the change and push it to `main`.
3. Create and push the tag:

   ```bash
   git tag -a v1.2.1 -m "Release v1.2.1"
   git push origin v1.2.1
   ```

   Alternatively, open **Actions → Release APK → Run workflow** and enter the version without the `v` prefix.

The workflow rejects a tag whose version does not match `version.properties`.

### Required secrets

| Secret | Purpose |
| --- | --- |
| `KEYSTORE_BASE64` | Release keystore encoded as Base64 |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias inside the keystore |
| `KEY_PASSWORD` | Password for the key alias |

All four are required. Before publishing, the workflow verifies that:

- the APK is signed with the stable AirWave certificate;
- the manifest `versionCode` and `versionName` match the tag;
- the `versionCode` is higher than the latest published release, so Android will accept the update.

The release contains the APK and a matching `.sha256` checksum file.

## Project structure

```text
app/src/main/java/com/airwave/wifianalyzer/
├── domain/    # Models, channel analysis, roaming detection, latency statistics, glossary
├── data/      # Wi-Fi repository, health tester, update checker, CSV exporter, walk-test storage
└── ui/        # Jetpack Compose screens, components and Canvas charts
```

## Tech stack

- Kotlin 2.1 and Jetpack Compose with Material 3
- Android Gradle Plugin 8.9, `compileSdk`/`targetSdk` 36, R8 minification and resource shrinking for release builds
- Kotlin coroutines and AndroidX Lifecycle
- JUnit 4 unit tests covering channel analysis, latency statistics, roaming detection and update version parsing

## Documentation

- [Product requirements](product_requirements_document_wi_fi_channel_signal_helper.md)
- [UI design and screen architecture](panduan_desain_ui_arsitektur_tampilan.md)

Both documents are written in Indonesian.

## License

Released under the [MIT License](LICENSE).
