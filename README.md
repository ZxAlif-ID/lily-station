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
| **Home** | Ringkasan & Akses Cepat | • *Hero Banner* maskot **Lily Station** (mendukung gambar kustom + **AMOLED Pure Black** di Appearance)<br>• `StorageOverviewCard` real (`StatFs`), kartu **Favorites** (3 sesi terisolasi: `Media`, `Non-Media`, `All`), 4 kartu pilar ringkas, **5 Quick Tools Icon-First** (`Large`, `Dupes`, `Junk`, `Trash`, `APKs`), **Pinned Folders**, & **`Top Folders`** ber-*progress bar* |
| **Files** | Full File Manager | • **Unified Path & Places Switcher** (1 baris dropdown `Internal / SD / USB / Quick Places / Pinned Folders` + breadcrumb), sortir (`Name`, `Size`, `Newest`/`Oldest`, `Type`), List/Grid, Show Hidden<br>• Multi-pilih (`SelectionActionBar`), Copy/Move (*sticky Paste Here*), Rename & **Batch Rename**, Compress, Share, Move to Trash (30d) |
| **Media** | Unified Media Hub | • Menggabungkan foto, video, dan audio lintas folder; mode **Albums** per folder, header 2-bar + **Filter & Sort Sheet** + `2x`/`3x`/`4x`/`List` + *Fast-Scroll Rail* (`MMM yyyy`)<br>• Tekan lama masuk mode multi-pilih untuk **Copy / Move ke `Files`**, **Batch Rename**, **Compress**, **Share**, atau **Trash** |
| **Backup** | Clean Intel & Arsip | • Terorganisir rapi dalam 2 sub-tab (**`Clean & Intel`** & **`Archive & Rules`**)<br>• **Archive Engine Nyata:** **TAR.ZST** (`zstd-jni`), **7Z LZMA2**, **ZIP AES-256**, **TAR.XZ**, **TAR.GZ/BZ2** aman Zip-Slip; **Recycle Bin (30d)**, **Similar Photo Finder (`dHash`)**, **Duplicate Finder (SHA-256)**, & **App Media Cleaner** |
| **Vault** | Dokumen & Keamanan | • Daftar otomatis dokumen, `Docs`, dan file sensitif (`INSTANT_VAULT`) dengan bilah filter/search langsung<br>• **Biometric Vault Lock** (`BiometricPrompt`, auto-lock saat `ON_STOP`) + **Credentials Guard** (aksi cepat pindah ke Trash) & verifikasi MD5/SHA-256 |

### Pratinjau Bawaan, Diagnostik & Detail File (`MediaGalleryViewer`, `FilePreviewDialog`, `LilyDiagnostics`)
- **Favorites & Gallery Pro Viewer (`MediaGalleryViewer`, `FavoritesScreen`):** `ImageDecoder` (Display P3, EXIF, animated GIF/WebP, Ultra HDR Gainmap Android 14+), 1:1 `BitmapRegionDecoder` tile zoom (`1x`–`8x`), 1-tap EXIF/GPS Clean Share, tombol Bintang (`★`/`☆`) di Viewer, Preview & `Files`, serta tutup 1-jari 2D berbasis kecepatan ala Recent Apps.
- **Media3 Video Player & Editor:** Portrait <-> Landscape fullscreen (`Auto-Fit`), Hold-to-2x speed, *Lock Screen*, resume otomatis video `>= 2` menit, efek screenshot kaca hening + *Video Frame Capture PNG*, serta **Lossless Quick Trim / Mute** (`MediaMuxer`).
- **Media3 Audio Pro (`MediaSessionService`):** Notifikasi pemutar sistem & layar kunci dengan metadata penuh track `1..N`, *auto-queue* folder/sesi, geser kiri/kanan pada cover art (`HorizontalPager`) & **Persistent Mini Audio Bar**, ekstraksi sampul album, spec badge (`kbps`/`kHz`), queue sheet, dan *Sleep Timer* di background — plus PDF `PdfRenderer`, teks/kode 512 KB, daftar isi arsip, inspektor APK, serta **Unified Diagnostic Log & Live `● REC` Capture** (`/sdcard/Lily/lily-station-latest.txt`) dengan pemulihan crash lintas sesi (`ApplicationExitInfo`).
- **Navigasi Liquid Glass:** Dock kapsul kaca cair bergaya ColorOS 17 / iOS dengan peregangan elastis, gradasi *bottom scrim*, dan gestur geser jari antar-tab.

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
