<div align="center">

<img src="docs/assets/lily-station-banner.svg" alt="Lily Station Banner" width="100%" />

<br />

**Workstation Pribadi Android Berbasis Material 3 Expressive untuk Media Hub, File Manager, Kompresi Arsip, dan Backup 4-Tier.**

<p>
  <a href="README.md">🇮🇩 <b>Bahasa Indonesia</b></a>
  &nbsp;·&nbsp;
  <a href="README.en.md">🇬🇧 English</a>
</p>

<p>
  <a href="https://github.com/ZxAlif-ID/lily-station/releases">
    <img src="https://img.shields.io/badge/Releases-Download%20APK-7EF29C.svg?style=flat-square&logo=github" alt="GitHub Releases" />
  </a>
  <a href="https://github.com/ZxAlif-ID/lily-station/actions/workflows/ci.yml">
    <img src="https://github.com/ZxAlif-ID/lily-station/actions/workflows/ci.yml/badge.svg" alt="Android CI" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-A8DAB5.svg?style=flat-square" alt="License: MIT" />
  </a>
  <img src="https://img.shields.io/badge/Kotlin-2.0.21-D0BCFF.svg?style=flat-square" alt="Kotlin 2.0.21" />
  <img src="https://img.shields.io/badge/UI-Material%203%20Expressive-4F378B.svg?style=flat-square" alt="Material 3" />
  <img src="https://img.shields.io/badge/Android-10%20--%2016%20(API%2029%2B)-244F32.svg?style=flat-square" alt="Android API 29+" />
</p>

</div>

---

## Apa dan Mengapa Lily Station?

Penyimpanan Android sering terpecah di berbagai folder unduhan, media sosial, dokumen, dan arsip berukuran besar. **Lily Station** hadir sebagai workstation pribadi yang:

1. **Dinamis Tanpa Hardcode:** memindai direktori perangkat secara otomatis dan mengelompokkan file berdasarkan tipe, ukuran, dan aturan yang dapat diatur pengguna.
2. **Icon-First & Ergonomis:** antarmuka ringkas **Material 3 Expressive** dengan Dynamic Color, animasi *spring physics*, dan navigasi 4 tab satu tangan.
3. **Siap untuk Skala Besar:** arsitektur modular Kotlin multi-module yang dipisahkan antara engine pemindaian (`:core:model`), sistem desain (`:core:designsystem`), dan aplikasi (`:app`).

---

## Fitur Utama

| Tab | Fokus | Kemampuan |
|---|---|---|
| **Home** | Ringkasan Dinamis | • Bar penyimpanan animasi tersegmen (*Media*, *Archive*, *Vault*)<br>• 4 kartu status dengan metrik langsung dari hasil auto-scan<br>• Kategori cepat (*Videos*, *Images*, *Audio*, *Docs*, *Archives*, *APKs*) & folder teratas |
| **Media** | Unified Media Hub | • Menggabungkan media lintas folder tanpa memindahkan file asli<br>• Pencarian real-time + filter platform & `@creator` / `#tag` otomatis saat pola nama cocok<br>• Deteksi salinan ganda (`(1)`) |
| **Backup** | Kompresi & Aturan | • Progress *wavy bar* beranimasi Material 3<br>• Engine arsip: **TAR.ZST** (`zstd-jni`), **7Z LZMA2**, **ZIP AES-256** (`zip4j`), dan **RAR**<br>• Pengaturan aturan scan dinamis (threshold ukuran Cold Archive, filter 0-byte/cache, enrichment) |
| **Vault** | Dokumen & Keamanan | • Daftar otomatis dokumen & arsip konfigurasi (`INSTANT_VAULT`)<br>• **Credentials Guard:** mendeteksi file sensitif (`cookies.txt`, `*apikey*`, `.pem`, `.key`) agar terisolasi dari sinkronisasi publik |

---

## Arsitektur Modul

```mermaid
flowchart LR
    APP[":app<br/>Navigation + Screens + Runtime Permissions"] --> DS[":core:designsystem<br/>Material 3 Theme + LilyMotion + Components"]
    APP --> MODEL[":core:model<br/>StorageScanner + DynamicStorageClassifier + MediaFilenameParser"]
```

- **`:core:model`** — Pure Kotlin JVM (*zero Android dependency*): mudah diuji cepat lewat unit test (`DynamicStorageScannerTest`).
- **`:core:designsystem`** — `LilyStationTheme` (Dynamic Color API 31+ & fallback Soft Lilac/Slate), `TierStatCard`, `StorageOverviewCard`, dan `AnimatedWavyProgressBar`.
- **`:app`** — Entry point `MainActivity` (`enableEdgeToEdge()`), izin storage adaptif Android 10–16, dan 4 layar utama berbasis hasil scan nyata.

---

## Unduh & Instalasi

### 1. Unduh APK dari GitHub Releases (Direkomendasikan — Tanpa CLI)
Pengguna biasa **tidak perlu** menginstal `gh` CLI atau Android SDK:

1. Buka halaman resmi [**GitHub Releases Lily Station**](https://github.com/ZxAlif-ID/lily-station/releases).
2. Pilih rilis terbaru (atau *Pre-release* bertanda `alpha`/`beta`/`rc` untuk fitur paling baru).
3. Di bagian **Assets**, unduh file `lily-station-v*.apk`.
4. *(Opsional, disarankan)* Unduh `SHA256SUMS.txt` atau `MD5SUMS.txt` untuk memverifikasi integritas file APK sebelum dipasang:
   ```bash
   # Linux / macOS / Termux
   sha256sum -c SHA256SUMS.txt
   md5sum -c MD5SUMS.txt
   ```
   ```powershell
   # Windows PowerShell
   Get-FileHash .\lily-station-v*.apk -Algorithm SHA256
   Get-FileHash .\lily-station-v*.apk -Algorithm MD5
   ```
5. Buka file `.apk` di perangkat Android 10+ (API 29+) dan izinkan pemasangan dari sumber tepercaya jika diminta.

<details>
<summary><b>2. Opsi Developer: GitHub CLI &amp; Build dari Source</b></summary>

#### Unduh via GitHub CLI (`gh`)
```bash
gh release download --repo ZxAlif-ID/lily-station
# atau unduh artifact CI terbaru:
gh run download --repo ZxAlif-ID/lily-station -n lily-station-debug-apk
```

#### Build dari Source
Prasyarat: **JDK 17**, **Android SDK (API 35)**, dan **Gradle 8.11.1**.

```bash
git clone https://github.com/ZxAlif-ID/lily-station.git
cd lily-station
gradle :core:model:test testDebugUnitTest
gradle lintDebug assembleDebug
```

Output APK berada di `app/build/outputs/apk/debug/app-debug.apk`.

</details>

---

## Kebijakan Versi & Rilis (Semantic Versioning)

Lily Station menerapkan **Semantic Versioning (`vMAJOR.MINOR.PATCH[-prerelease.N]`)** secara bertahap dan terukur tanpa lonjakan versi mendadak:

| Pola Versi | Kapan Dipakai | Status GitHub Release |
|---|---|---|
| `v0.1.0-alpha.N` / `beta.N` / `rc.N` | Iterasi awal, UI preview, atau kandidat rilis uji | **Pre-release** |
| `v0.1.x` (**PATCH**) | Perbaikan bug, penyempurnaan UI/animasi, optimisasi tanpa perubahan arsitektur besar | Release / Pre-release |
| `v0.x.0` (**MINOR**) | Penambahan modul/fitur inti baru yang signifikan (mis. Room DB, Archive Engine, Backup Pipeline) | Release |
| `v1.0.0+` (**MAJOR**) | Hanya setelah seluruh fitur inti lengkap, stabil, dan terverifikasi pada perangkat nyata | Release Stabil |

Setiap tag rilis wajib melewati **gerbang CI otomatis** (`:core:model:test`, `testDebugUnitTest`, `lintDebug`, build APK, serta verifikasi `SHA256SUMS.txt` dan `MD5SUMS.txt`) sebelum dipublikasikan ke halaman Releases.

---

## Penggunaan Singkat

1. Buka **Lily Station** di Android 10+ (API 29+).
2. Ketuk badge **Grant** atau tombol **Allow** pada kartu *Storage Access* untuk memberi izin pemindaian storage secara lokal.
3. Setelah pemindaian selesai otomatis di background (`Dispatchers.IO`):
   - Jelajahi folder & kategori di tab **Home**.
   - Filter video/foto berdasarkan sumber atau tag di tab **Media**.
   - Sesuaikan threshold *Cold Archive* dan aturan filter di tab **Backup**.
   - Pantau dokumen penting dan status *Credentials Guard* di tab **Vault**.

---

## Status Verifikasi (*Verified-On*)

- **Platform Target:** Android 10 – Android 16 (`minSdk = 29`, `targetSdk = 35`, `useLegacyPackaging = false` untuk kesiapan 16 KB page-size).
- **CI Verification:** Unit test (`:core:model:test`), Android Lint (`lintDebug`), dan build APK (`assembleDebug`) diverifikasi otomatis pada runner `ubuntu-latest` (JDK 17, Gradle 8.11.1) di setiap push ke `main` dan Pull Request.

---

## Kontribusi

Kontribusi sangat terbuka! Baca panduan singkat di [CONTRIBUTING.md](CONTRIBUTING.md), patuhi [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md), dan gunakan format **Conventional Commits** (`feat:`, `fix:`, `docs:`, `test:`, `ci:`).

---

## Lisensi

Dirilis di bawah lisensi [MIT License](LICENSE) © 2026 [ZxAlif-ID](https://github.com/ZxAlif-ID).
