<div align="center">

<img src="docs/assets/lily-station-hero-banner.webp" alt="Lily Station Banner" width="100%" />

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
    <img src="https://img.shields.io/badge/License-Apache--2.0-A8DAB5.svg?style=flat-square" alt="License: Apache-2.0" />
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
2. **Icon-First & Ergonomis:** antarmuka ringkas **Material 3 Expressive** dengan Dynamic Color, animasi *spring physics*, dan navigasi **5 tab** satu tangan (`Home`, `Files`, `Media`, `Backup`, `Vault`).
3. **Pratinjau & Engine Arsip Bawaan:** membuka gambar, audio, PDF, teks/kode, APK, hingga isi arsip multi-format langsung di dalam aplikasi tanpa harus keluar ke aplikasi eksternal.
4. **Siap untuk Skala Besar:** arsitektur modular Kotlin multi-module yang dipisahkan antara engine pemindaian (`:core:model`), sistem desain (`:core:designsystem`), dan engine file/preview/aplikasi (`:app`).

---

## Fitur Utama

| Tab | Fokus | Kemampuan |
|---|---|---|
| **Home** | Ringkasan & Banner | • *Hero Banner* maskot **Lily Station** (mendukung gambar kustom dari galeri melalui **Appearance & Theme**)<br>• `StorageOverviewCard` dengan kapasitas nyata perangkat (`StatFs`), bar animasi tersegmen (*Media*, *Archive*, *Vault*), dan indikator scan inline<br>• 4 kartu status interaktif + baris **Smart Clean & Tools** (*Large Files*, *Duplicates*, *Junk Cache*) + kategori cepat & folder teratas |
| **Files** | Full File Manager | • Penjelajah direktori internal lengkap dengan *quick-jump chips*, breadcrumb navigasi, pencarian lokal, dan tombol *Back* naik folder<br>• Thumbnail async real-time (`ThumbnailCache` untuk foto, video, halaman pertama PDF, dan ikon APK)<br>• Sortir (`Name`, `Size`, `Date`, `Type`), List/Grid toggle, Show Hidden, multi-pilih (`SelectionActionBar`), Copy/Move (*sticky Paste Here*), Rename, Create Folder, Share (`FileProvider`), Extract, dan Delete |
| **Media** | Unified Media Hub | • Menggabungkan video, foto, dan audio lintas folder tanpa memindahkan file asli<br>• Pencarian real-time + filter kategori, platform, dan `@creator` / `#tag`<br>• Tampilan Grid/List dengan thumbnail async, tap untuk pratinjau penuh, tahan untuk detail & checksum |
| **Backup** | Arsip & Pembersih | • Progress *wavy bar* Material 3 + daftar file besar (`largeFiles`)<br>• **Archive Engine Nyata:** kompresi & ekstraksi berproteksi Zip-Slip untuk **TAR.ZST** (`zstd-jni`), **7Z LZMA2** (`commons-compress`), **ZIP AES-256** (`zip4j`), **TAR.XZ**, serta inspeksi & ekstraksi **TAR.GZ / TGZ / TAR.BZ2 / TAR**<br>• **Smart Junk Cleaner** (file 0-byte/temp/cache) & **Duplicate Finder (SHA-256)** 2-tahap + aturan scan dinamis |
| **Vault** | Dokumen & Keamanan | • Daftar otomatis dokumen, `Docs`, dan file sensitif (`INSTANT_VAULT`)<br>• **Biometric Vault Lock:** kunci biometrik/PIN perangkat opsional (`BiometricPrompt`)<br>• **Credentials Guard:** mendeteksi dan meninjau file sensitif (`cookies.txt`, `*apikey*`, `.pem`, `.key`) + pratinjau & checksum MD5/SHA-256 |

### Pratinjau Bawaan & Detail File (`MediaGalleryViewer` & `FilePreviewDialog`)
- **Galeri Foto & Video Bawaan (`MediaGalleryViewer`):** geser kiri/kanan antar foto & video dalam folder/filter yang sama, zoom cubit/ketuk ganda *spring-physics*, *swipe-down* untuk tutup, serta pemutar video **Media3 ExoPlayer** dengan `-10s`/`+10s`, *double-tap seek*, kecepatan `0.5x`–`2x`, loop, dan *slim scrubber*.
- **Audio:** pemutar `MediaPlayer` bawaan dengan Play/Pause, seek slider, dan lompat ±10 detik.
- **PDF:** viewer multi-halaman `PdfRenderer` dengan navigasi halaman dan zoom.
- **Teks & Kode:** baca cepat hingga 512 KB (`.md`, `.json`, `.kt`, `.py`, `.log`, `.yaml`, dll.) dengan *Copy All*.
- **Arsip & APK:** daftar isi arsip + dukungan kata sandi + *Extract…*, serta inspeksi ikon, versi, SDK, SHA-256, dan tombol **Install APK**.
- **Sheet Detail (`FileDetailsSheet`):** ukuran folder async, izin baca/tulis, serta hitung & salin **MD5 + SHA-256** streaming (`ChecksumEngine`).

---

## Arsitektur Modul

```mermaid
flowchart LR
    APP[":app<br/>5-Tab UI + FileOpsEngine + ArchiveEngine + Preview/ThumbnailCache"] --> DS[":core:designsystem<br/>Material 3 Theme + LilyMotion + FileBrowserComponents"]
    APP --> MODEL[":core:model<br/>StorageScanner + DynamicStorageClassifier + MediaFilenameParser"]
```

- **`:core:model`** — Pure Kotlin JVM (*zero Android dependency*): pemindai dinamis, klasifikasi tier/kategori, kandidat sampah (`isJunkOrTempCandidate`), dan deteksi symlink-loop; terverifikasi via unit test (`DynamicStorageScannerTest`).
- **`:core:designsystem`** — `LilyStationTheme` (Dynamic Color API 31+ & fallback Soft Lilac/Slate), `StorageOverviewCard`, `TierStatCard`, `AnimatedWavyProgressBar`, dan komponen peramban file (`BreadcrumbPathBar`, `QuickJumpChipRow`, `FileListRow`, `FileGridTile`, `SelectionActionBar`, `EmptyStateCard`).
- **`:app`** — `MainActivity` (`FragmentActivity` + `enableEdgeToEdge()`), izin storage adaptif Android 10–16, `FileOpsEngine`, `ArchiveEngine`, `ChecksumEngine`, `ThumbnailCache`, `FilePreviewDialog`, `FileDetailsSheet`, dan 5 layar utama berbasis state nyata (`ArchiveAndFileOpsTest`).

---

## Unduh & Instalasi

### 1. Unduh APK dari GitHub Releases (Direkomendasikan — Tanpa CLI)
Pengguna biasa **tidak perlu** menginstal `gh` CLI atau Android SDK:

1. Buka halaman resmi [**GitHub Releases Lily Station**](https://github.com/ZxAlif-ID/lily-station/releases).
2. Pilih rilis terbaru (atau *Pre-release* bertanda `alpha`/`beta`/`rc` untuk fitur paling baru).
3. Di bagian **Assets**, tersedia **3 build APK R8**: unduh `lily-station-v*-arm64-v8a.apk` (**direkomendasikan** untuk hampir semua HP Android modern), `lily-station-v*-armeabi-v7a.apk` (perangkat 32-bit lama), atau `lily-station-v*-universal.apk` (kompatibel semua arsitektur CPU).
4. *(Opsional, disarankan)* Unduh `SHA256SUMS.txt` atau `MD5SUMS.txt` untuk memverifikasi integritas file APK sebelum dipasang:
   ```bash
   # Linux / macOS / Termux
   sha256sum -c SHA256SUMS.txt
   md5sum -c MD5SUMS.txt
   ```
   ```powershell
   # Windows PowerShell
   Get-FileHash .\lily-station-v*-arm64-v8a.apk -Algorithm SHA256
   Get-FileHash .\lily-station-v*-arm64-v8a.apk -Algorithm MD5
   ```
5. Buka file `.apk` di perangkat Android 10+ (API 29+) dan izinkan pemasangan dari sumber tepercaya jika diminta.

<details>
<summary><b>2. Opsi Developer: GitHub CLI &amp; Build dari Source</b></summary>

#### Unduh via GitHub CLI (`gh`)
```bash
gh release download --repo ZxAlif-ID/lily-station
# atau unduh artifact CI terbaru:
gh run download --repo ZxAlif-ID/lily-station -n lily-station-release-apks
```

#### Build dari Source
Prasyarat: **JDK 17**, **Android SDK (API 35)**, dan **Gradle 8.11.1**.

```bash
git clone https://github.com/ZxAlif-ID/lily-station.git
cd lily-station
gradle :core:model:test testDebugUnitTest
gradle lintDebug assembleRelease
```

Output APK R8 berada di `app/build/outputs/apk/release/` (`app-arm64-v8a-release.apk`, `app-armeabi-v7a-release.apk`, dan `app-universal-release.apk`).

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
   - Pantau kapasitas, tools pembersih, kategori, dan folder teratas di tab **Home**.
   - Kelola direktori, salin/pindah, ekstrak/kompres, dan pratinjau file secara langsung di tab **Files**.
   - Filter video/foto/audio berdasarkan kategori, platform, atau `@creator`/`#tag` di tab **Media**.
   - Kompres/ekstrak arsip nyata, jalankan *Smart Junk Cleaner* & *Duplicate Finder (SHA-256)*, dan atur rule scan di tab **Backup**.
   - Kelola dokumen penting, kunci biometrik opsional, dan peringatan *Credentials Guard* di tab **Vault**.

---

## Status Verifikasi (*Verified-On*)

- **Platform Target:** Android 10 – Android 16 (`minSdk = 29`, `targetSdk = 35`, `useLegacyPackaging = false` untuk kesiapan 16 KB page-size).
- **CI Verification:** Unit test (`:core:model:test`), Android Lint (`lintDebug`), dan build APK (`assembleDebug`) diverifikasi otomatis pada runner `ubuntu-latest` (JDK 17, Gradle 8.11.1) di setiap push ke `main` dan Pull Request.

---

## Kontribusi

Kontribusi sangat terbuka! Baca panduan singkat di [CONTRIBUTING.md](CONTRIBUTING.md), patuhi [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md), dan gunakan format **Conventional Commits** (`feat:`, `fix:`, `docs:`, `test:`, `ci:`).

---

## Kredit, Inspirasi & Lisensi

- **Inspirasi Desain:** Pola personalisasi UI (*accent intensity*, *corner style presets*, *staged live preview*, *floating pill dock*) terinspirasi dari [Liliya2727/AZenith](https://github.com/Liliya2727/AZenith) (*Apache-2.0*) serta prinsip *Material 3 Expressive* & *ColorOS 17 motion*.
- **Pemberitahuan Artwork:** Ikon chibi dan banner maskot adalah *fan-art* orisinal non-komersial yang terinspirasi karakter **Lily** dari *Wuthering Waves* (*Kuro Games*). Proyek ini independen dan tidak berafiliasi dengan Kuro Games. Lihat detail lengkap di [NOTICE.md](NOTICE.md).

Dirilis di bawah lisensi [Apache License 2.0](LICENSE) © 2026 [ZxAlif-ID](https://github.com/ZxAlif-ID).
