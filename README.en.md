<div align="center">

<img src="docs/assets/lily-station-hero-banner.webp" alt="Lily Station Banner" width="100%" />

<br />

**Modern Android Material 3 Expressive Personal Workstation for Unified Media Hub, File Management, Archive Compression, and 4-Tier Backup.**

<p>
  <a href="README.md">🇮🇩 Bahasa Indonesia</a>
  &nbsp;·&nbsp;
  <a href="README.en.md">🇬🇧 <b>English</b></a>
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

## What & Why

Android storage quickly fragments across social downloads, camera rolls, documents, and large archives. **Lily Station** provides a clean, single-device personal workstation that:

1. **Discovers Dynamically (Zero Hardcode):** scans any device storage layout automatically and groups files by type, size, and user-configurable rules.
2. **Icon-First & Fluid:** built with **Material 3 Expressive**, Dynamic Color (Android 12+), spring-physics transitions, and a thumb-friendly **5-tab** layout (`Home`, `Files`, `Media`, `Backup`, `Vault`).
3. **Built-in Previews & Real Archive Engine:** inspect images, audio, PDFs, text/code, APKs, and multi-format archives directly inside the app without leaving your workflow.
4. **Modular & Maintainable:** cleanly split across pure-Kotlin scanning/classification (`:core:model`), UI design system (`:core:designsystem`), and file engines/previews/app shell (`:app`).

---

## Key Features

| Tab | Focus | Capabilities |
|---|---|---|
| **Home** | Overview & Banner | • **Lily Station** chibi hero banner (customizable via **Appearance & Theme** with custom gallery art)<br>• Redesigned `StorageOverviewCard` with real device capacity (`StatFs`), animated 3-segment bar (*Media*, *Archive*, *Vault*), and inline scan indicator<br>• 4 clickable status cards + **Smart Clean & Tools** row (*Large Files*, *Duplicates*, *Junk Cache*) + quick categories & discovered folders |
| **Files** | Full File Manager | • Full internal storage directory browser with quick-jump chips, scrollable breadcrumbs, local filter search, and directory-up `BackHandler`<br>• Real async thumbnails (`ThumbnailCache` for images, videos, PDF page 0, and APK icons)<br>• Sorting (`Name`, `Size`, `Date`, `Type`), List/Grid toggle, Show Hidden, multi-select (`SelectionActionBar`), Copy/Move (*sticky Paste Here*), Rename, Create Folder, Share (`FileProvider`), Extract, and Delete |
| **Media** | Unified Media Hub | • Aggregates videos, photos, and audio across folders without moving original files<br>• Real-time search + category, platform, and `@creator` / `#tag` filters<br>• Grid/List toggle with async thumbnails, tap to preview, long-press for details & checksums |
| **Backup** | Archives & Cleaner | • Material 3 animated wavy scan bar + large files review (`largeFiles`)<br>• **Real Archive Engine:** Zip-Slip-safe compression & extraction for **TAR.ZST** (`zstd-jni`), **7Z LZMA2** (`commons-compress`), **ZIP AES-256** (`zip4j`), **TAR.XZ**, plus inspect/extract for **TAR.GZ / TGZ / TAR.BZ2 / TAR**<br>• **Smart Junk Cleaner** (0-byte/temp/cache) & 2-stage **Duplicate Finder (SHA-256)** + dynamic scan rules |
| **Vault** | Docs & Security | • Auto-indexed vault items, documents, and configuration backups (`INSTANT_VAULT`)<br>• **Biometric Vault Lock:** optional device biometric/PIN gate (`BiometricPrompt`)<br>• **Credentials Guard:** expandable alert card for sensitive files (`cookies.txt`, `*apikey*`, `.pem`, `.key`) with built-in preview & MD5/SHA-256 verification |

### Built-in Previews & File Details (`MediaGalleryViewer` & `FilePreviewDialog`)
- **Photo & Video Gallery (`MediaGalleryViewer`):** swipe seamlessly across photos & videos in the same folder/filter, pinch/double-tap spring zoom, swipe-down dismiss, and built-in **Media3 ExoPlayer** video playback with `±10s` seek, double-tap scrubbing, `0.5x`–`2x` speed, repeat loop, and slim progress scrubber.
- **Audio:** built-in `MediaPlayer` controls with Play/Pause, seek slider, and ±10s skip.
- **PDF:** multi-page `PdfRenderer` viewer with page controls and pinch-to-zoom.
- **Text & Code:** async reader up to 512 KB (`.md`, `.json`, `.kt`, `.py`, `.log`, `.yaml`, etc.) with *Copy All*.
- **Archives & APKs:** archive entry browser with password unlock + *Extract…*, plus APK icon, version, SDK info, SHA-256, and **Install APK**.
- **Details Sheet (`FileDetailsSheet`):** async folder sizing, R/W permissions, and streaming **MD5 + SHA-256** (`ChecksumEngine`) with one-tap copy.

---

## Module Architecture

```mermaid
flowchart LR
    APP[":app<br/>5-Tab UI + FileOpsEngine + ArchiveEngine + Preview/ThumbnailCache"] --> DS[":core:designsystem<br/>Material 3 Theme + LilyMotion + FileBrowserComponents"]
    APP --> MODEL[":core:model<br/>StorageScanner + DynamicStorageClassifier + MediaFilenameParser"]
```

- **`:core:model`** — Pure Kotlin JVM module with zero Android framework coupling, covering dynamic scanning, category/tier classification, `isJunkOrTempCandidate`, and symlink-loop protection (`DynamicStorageScannerTest`).
- **`:core:designsystem`** — `LilyStationTheme`, `LilyMotion`, `StorageOverviewCard`, `TierStatCard`, `AnimatedWavyProgressBar`, and file-browser primitives (`BreadcrumbPathBar`, `QuickJumpChipRow`, `FileListRow`, `FileGridTile`, `SelectionActionBar`, `EmptyStateCard`).
- **`:app`** — `MainActivity` (`FragmentActivity` + `enableEdgeToEdge()`), adaptive Android 10–16 storage permissions, `FileOpsEngine`, `ArchiveEngine`, `ChecksumEngine`, `ThumbnailCache`, `FilePreviewDialog`, `FileDetailsSheet`, and 5 live screens (`ArchiveAndFileOpsTest`).

---

## Download & Installation

### 1. Direct APK Download from GitHub Releases (Recommended — No CLI)
End users do **not** need `gh` CLI or Android Studio:

1. Open the [**Lily Station GitHub Releases**](https://github.com/ZxAlif-ID/lily-station/releases) page.
2. Pick the latest release (or a tagged `alpha`/`beta`/`rc` **Pre-release** to preview upcoming builds).
3. Under **Assets**, **3 R8 APK builds** are provided: download `lily-station-v*-arm64-v8a.apk` (**recommended** for almost all modern Android phones), `lily-station-v*-armeabi-v7a.apk` (legacy 32-bit devices), or `lily-station-v*-universal.apk` (universal fallback for any CPU ABI).
4. *(Optional, recommended)* Download `SHA256SUMS.txt` or `MD5SUMS.txt` to verify APK integrity before installing:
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
5. Open the `.apk` file on Android 10+ (API 29+) and allow installation from your browser/file manager if prompted.

<details>
<summary><b>2. Developer Options: GitHub CLI &amp; Build from Source</b></summary>

#### Download via GitHub CLI (`gh`)
```bash
gh release download --repo ZxAlif-ID/lily-station
# or download the latest CI build artifact:
gh run download --repo ZxAlif-ID/lily-station -n lily-station-release-apks
```

#### Build from Source
Requirements: **JDK 17**, **Android SDK (API 35)**, and **Gradle 8.11.1**.

```bash
git clone https://github.com/ZxAlif-ID/lily-station.git
cd lily-station
gradle :core:model:test testDebugUnitTest
gradle lintDebug assembleRelease
```

Generated R8 APKs are output to `app/build/outputs/apk/release/` (`app-arm64-v8a-release.apk`, `app-armeabi-v7a-release.apk`, and `app-universal-release.apk`).

</details>

---

## Versioning & Release Policy (Semantic Versioning)

Lily Station follows incremental **Semantic Versioning (`vMAJOR.MINOR.PATCH[-prerelease.N]`)** with zero arbitrary version jumps:

| Version Pattern | When Used | GitHub Release Type |
|---|---|---|
| `v0.1.0-alpha.N` / `beta.N` / `rc.N` | Early milestones, UI previews, or test release candidates | **Pre-release** |
| `v0.1.x` (**PATCH**) | Bug fixes, UI/animation polish, and optimizations | Release / Pre-release |
| `v0.x.0` (**MINOR**) | Significant new modules or core features (e.g., Room DB, Archive Engine, Backup Pipeline) | Release |
| `v1.0.0+` (**MAJOR**) | Only after all core capabilities are complete and verified on physical devices | Stable Release |

Every tagged release passes an **automated CI quality gate** (`:core:model:test`, `testDebugUnitTest`, `lintDebug`, APK packaging, plus `SHA256SUMS.txt` & `MD5SUMS.txt` self-verification) before publishing to Releases.

---

## Usage

1. Launch **Lily Station** on Android 10+ (API 29+).
2. Tap **Grant** / **Allow** to grant local storage scan access.
3. Once background scanning (`Dispatchers.IO`) completes:
   - Monitor live capacity, smart tools, categories, and discovered folders in **Home**.
   - Browse directories, copy/move, compress/extract, and preview files directly in **Files**.
   - Search and filter discovered clips/photos/audio by category, platform, or `@creator`/`#tag` in **Media**.
   - Run real multi-format archive compression/extraction, *Smart Junk Cleaner*, *SHA-256 Duplicate Finder*, and rule toggles in **Backup**.
   - Inspect vault documents, optional biometric lock, and **Credentials Guard** warnings in **Vault**.

---

## Verified-On

- **Target OS:** Android 10 – Android 16 (`minSdk = 29`, `targetSdk = 35`, `useLegacyPackaging = false` for 16 KB page-size readiness).
- **CI Runner:** Verified automatically on GitHub Actions `ubuntu-latest` (Temurin JDK 17, Gradle 8.11.1) running `:core:model:test`, `testDebugUnitTest`, `lintDebug`, and `assembleDebug`.

---

## Contributing

Contributions are welcome. Please review [CONTRIBUTING.md](CONTRIBUTING.md), follow [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md), and use **Conventional Commits** (`feat:`, `fix:`, `docs:`, `test:`, `ci:`).

---

## Credits, Inspirations & License

- **Design Inspirations:** UI personalization patterns (accent intensity, corner presets, staged `Save / Discard` confirmation bar, and floating pill navigation dock) are inspired by [Liliya2727/AZenith](https://github.com/Liliya2727/AZenith) (*Apache-2.0*) alongside Material 3 Expressive and ColorOS 17 motion principles.
- **Artwork Notice:** Chibi mascot & banner illustrations are original non-commercial fan-art inspired by **Lily** from *Wuthering Waves* (*Kuro Games*). Lily Station is an independent open-source project and is unaffiliated with Kuro Games. See [NOTICE.md](NOTICE.md) for full third-party credits.

Released under the [Apache License 2.0](LICENSE) © 2026 [ZxAlif-ID](https://github.com/ZxAlif-ID).
