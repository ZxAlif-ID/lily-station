<div align="center">

<img src="docs/assets/lily-station-banner.svg" alt="Lily Station Banner" width="100%" />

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
    <img src="https://img.shields.io/badge/License-MIT-A8DAB5.svg?style=flat-square" alt="License: MIT" />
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
2. **Icon-First & Fluid:** built with **Material 3 Expressive**, Dynamic Color (Android 12+), spring-physics transitions, and a thumb-friendly 4-tab layout.
3. **Modular & Maintainable:** cleanly split across pure-Kotlin scanning/classification (`:core:model`), UI design system (`:core:designsystem`), and app shell (`:app`).

---

## Key Features

| Tab | Focus | Capabilities |
|---|---|---|
| **Home** | Dynamic Overview | • Animated segmented storage bar (*Media*, *Archive*, *Vault*)<br>• 4 live status cards populated directly from storage auto-scan<br>• Quick category chips (*Videos*, *Images*, *Audio*, *Docs*, *Archives*, *APKs*) & discovered folders |
| **Media** | Unified Media Hub | • Aggregates media across folders without moving original files<br>• Real-time search + dynamic platform & `@creator` / `#tag` enrichment filters<br>• Duplicate copy detection (`(1)`) |
| **Backup** | Compression & Rules | • Animated Material 3 wavy progress indicator<br>• Archive formats: **TAR.ZST** (`zstd-jni`), **7Z LZMA2**, **ZIP AES-256** (`zip4j`), and **RAR**<br>• Live rule toggles (Cold Archive threshold, 0-byte/cache filter, tag enrichment) |
| **Vault** | Docs & Guardrails | • Auto-indexed documents, markdown notes, and configuration backups (`INSTANT_VAULT`)<br>• **Credentials Guard:** flags sensitive files (`cookies.txt`, `*apikey*`, `.pem`, `.key`) so they remain isolated from unencrypted sync |

---

## Module Architecture

```mermaid
flowchart LR
    APP[":app<br/>Navigation + Screens + Runtime Permissions"] --> DS[":core:designsystem<br/>Material 3 Theme + LilyMotion + Components"]
    APP --> MODEL[":core:model<br/>StorageScanner + DynamicStorageClassifier + MediaFilenameParser"]
```

- **`:core:model`** — Pure Kotlin JVM module with zero Android framework coupling, verified via fast JUnit tests (`DynamicStorageScannerTest`).
- **`:core:designsystem`** — `LilyStationTheme`, `LilyMotion`, `TierStatCard`, `StorageOverviewCard`, and `AnimatedWavyProgressBar`.
- **`:app`** — `MainActivity` (`enableEdgeToEdge()`), adaptive Android 10–16 storage permissions, and 4 live screens.

---

## Download & Installation

### 1. Direct APK Download from GitHub Releases (Recommended — No CLI)
End users do **not** need `gh` CLI or Android Studio:

1. Open the [**Lily Station GitHub Releases**](https://github.com/ZxAlif-ID/lily-station/releases) page.
2. Pick the latest release (or a tagged `alpha`/`beta`/`rc` **Pre-release** to preview upcoming builds).
3. Under **Assets**, download `lily-station-v*.apk`.
4. *(Optional, recommended)* Download `SHA256SUMS.txt` or `MD5SUMS.txt` to verify APK integrity before installing:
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
5. Open the `.apk` file on Android 10+ (API 29+) and allow installation from your browser/file manager if prompted.

<details>
<summary><b>2. Developer Options: GitHub CLI &amp; Build from Source</b></summary>

#### Download via GitHub CLI (`gh`)
```bash
gh release download --repo ZxAlif-ID/lily-station
# or download the latest CI build artifact:
gh run download --repo ZxAlif-ID/lily-station -n lily-station-debug-apk
```

#### Build from Source
Requirements: **JDK 17**, **Android SDK (API 35)**, and **Gradle 8.11.1**.

```bash
git clone https://github.com/ZxAlif-ID/lily-station.git
cd lily-station
gradle :core:model:test testDebugUnitTest
gradle lintDebug assembleDebug
```

Generated APK path: `app/build/outputs/apk/debug/app-debug.apk`.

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
   - Browse live storage tiers, categories, and top folders in **Home**.
   - Search and filter discovered clips/photos by platform or `@creator`/`#tag` in **Media**.
   - Adjust Cold Archive thresholds and smart-ignore rules in **Backup**.
   - Inspect vault documents and **Credentials Guard** warnings in **Vault**.

---

## Verified-On

- **Target OS:** Android 10 – Android 16 (`minSdk = 29`, `targetSdk = 35`, `useLegacyPackaging = false` for 16 KB page-size readiness).
- **CI Runner:** Verified automatically on GitHub Actions `ubuntu-latest` (Temurin JDK 17, Gradle 8.11.1) running `:core:model:test`, `testDebugUnitTest`, `lintDebug`, and `assembleDebug`.

---

## Contributing

Contributions are welcome. Please review [CONTRIBUTING.md](CONTRIBUTING.md), follow [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md), and use **Conventional Commits** (`feat:`, `fix:`, `docs:`, `test:`, `ci:`).

---

## License

Released under the [MIT License](LICENSE) © 2026 [ZxAlif-ID](https://github.com/ZxAlif-ID).
