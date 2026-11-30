# NOTICE — Lily Station

Copyright 2026 [ZxAlif-ID](https://github.com/ZxAlif-ID)

This product includes software developed for **Lily Station**, licensed under the Apache License, Version 2.0 (see [LICENSE](LICENSE)).

---

## Design & Architectural Inspirations

Lily Station gratefully acknowledges the following open-source projects and design systems whose ideas helped shape its UI architecture and motion design:

- **[Liliya2727/AZenith](https://github.com/Liliya2727/AZenith)** (*Apache License 2.0*) — Inspiration for the Material 3 Expressive personalization workflow: color scheme presets, HSL accent intensity scaling, corner style presets, staged live-preview `Save / Discard` confirmation bar, floating pill navigation dock patterns, and custom home media banner support.
- **[mornyeapp/Mornye](https://github.com/mornyeapp/Mornye)** (*AGPL-3.0, conceptual UI/UX inspiration only*) — Inspiration for clean-room pure-Kotlin/Compose + Media3 audio UX concepts (AMOLED Pure Black option, swipeable album artwork & mini-player bar, audio format/bitrate/sample-rate pill badge, up-next queue sheet, and sleep timer). Zero code or visual assets were copied from Mornye; all Kotlin/Compose implementation in Lily Station is original under Apache License 2.0.
- **Material Design 3 Expressive** — Tonal surface hierarchy, dynamic color tokens (Android 12+), and pill-shaped containers.
- **ColorOS 17 Motion Concepts** — Calibrated spring physics (`LilyMotion`) and interruptible swipe-to-dismiss gallery interactions.

---

## Third-Party Open-Source Components

Lily Station bundles or builds upon the following open-source libraries:

| Component | License | Purpose |
|---|---|---|
| AndroidX Core / Fragment / Activity / Lifecycle / WorkManager | Apache-2.0 | Edge-to-edge Activity host, lifecycle, background work, permissions |
| Jetpack Compose & Material 3 | Apache-2.0 | Declarative UI, animations, `HorizontalPager`, Material icons |
| AndroidX Biometric (`androidx.biometric`) | Apache-2.0 | Hardware-backed biometric / device credential prompt for Vault |
| AndroidX Media3 (`media3-exoplayer`, `media3-session`, `media3-ui`) | Apache-2.0 | Hardware-accelerated video playback & background MediaSession audio notifications |
| Apache Commons Compress | Apache-2.0 | 7z (LZMA2) & TAR family archive inspection and extraction |
| Zip4j | Apache-2.0 | AES-256 encrypted ZIP archive creation & extraction |
| `zstd-jni` | BSD-2-Clause | Native Zstandard (`.tar.zst`) streaming compression |
| XZ for Java (Tukaani) | Public Domain | `.tar.xz` compression & decompression |
| JUnit 4 | EPL-1.0 | JVM unit testing (`:core:model` & `:app`) |

---

## Artwork & Fan-Art Disclaimer

The chibi mascot artwork used in Lily Station's application launcher icon, emblem badge, and README/Home banners is original, non-commercial fan-art inspired by the character **Lily** from *Wuthering Waves*.

*"Wuthering Waves"* and all related character names and designs are trademarks or copyrights of **Kuro Games**. Lily Station is an independent, non-commercial open-source project and is not affiliated with, sponsored by, or endorsed by Kuro Games.
