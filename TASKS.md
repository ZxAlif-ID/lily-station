# TASKS.md — Lily Station Roadmap

## Fase 1 — Dynamic Core & Material 3 Shell (Aktif)
- [x] Kontrak `AGENTS.md`, `TASKS.md`, bilingual `README.md` (ID) & `README.en.md` (EN), dan standar komunitas GitHub
- [x] Version catalog `libs.versions.toml` & multi-module Gradle (`:app`, `:core:model`, `:core:designsystem`)
- [x] Dynamic `StorageScanner`, `DynamicStorageClassifier`, `MediaFilenameParser`, dan unit tests (`:core:model`)
- [x] Material 3 Expressive theme, Dynamic Color, `AnimatedWavyProgressBar`, & komponen Icon-First (`:core:designsystem`)
- [x] UI 4 tab terhubung ke auto-scanner nyata + izin runtime (`:app`)
- [x] GitHub Actions `ci.yml` (`test`, `lintDebug`, `assembleDebug`) & `release.yml`

## Fase 2 — Room Index & Media Player
- [ ] `:core:database` (Room SQLite untuk katalog media incremental, hash `SHA-256`, virtual tags, status Cold Stub)
- [ ] Integrasi `MediaScreen` dengan `Paging 3`, `Coil 3` (`coil-video`), & `Media3 ExoPlayer`

## Fase 3 — File Manager & ZArchiver Compression Engine
- [ ] `:core:archive` (`.tar.zst` via `zstd-jni` + `commons-compress`, `.zip` AES-256 via `zip4j`, `.7z`/`.rar` via NDK 7-Zip/libarchive 16 KB aligned)
- [ ] File browser dual-mode (SAF / `MANAGE_EXTERNAL_STORAGE` + opsional Root `su` / Shizuku)
- [ ] Smart Cleaner untuk cache `.thumbnails`, `.tmp`, `.part`, dan deteksi duplikat

## Fase 4 — Backup Pipeline & Encrypted Vault
- [ ] `WorkManager` + `ForegroundService(dataSync)`
- [ ] Atomic snapshot `.tar.zst + MANIFEST.json + MANIFEST.sha256` ke USB OTG / SFTP / Rclone
- [ ] `BiometricPrompt` Vault + Credentials Guard
