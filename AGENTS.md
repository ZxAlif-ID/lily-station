# AGENTS.md — Lily Station Engineering & UX Contract

Standar arsitektur dan disiplin pengembangan untuk repositori **Lily Station**.

---

## 1. UX & Design Contract
- **Icon-First, Minimal Text:** Utamakan ikon Material Symbols Rounded (`Icons.Rounded.*`) dan visual bersih; label maksimal 1–3 kata. Detail teknis masuk *Bottom Sheet*.
- **Material 3 Expressive + Dynamic Color:** Gunakan `LilyStationTheme` (Dynamic Color Android 12+ dengan fallback Soft Lilac / Deep Slate) dan *spring-physics motion* (`LilyMotion`).
- **Ergonomi Satu Tangan:** `enableEdgeToEdge()`, 4 tab utama (`Home`, `Media`, `Backup`, `Vault`), FAB & filter berada di zona jangkauan jempol.

## 2. Prinsip Engine Dinamis (Zero Hardcode)
- **Dynamic Auto-Discovery:** `StorageScanner` wajib memindai storage perangkat secara dinamis pada `Dispatchers.IO` tanpa bergantung pada daftar path statis.
- **Configurable Rules (`ScanRulesConfig`):** Threshold ukuran Cold Archive, daftar direktori ignore, ekstensi vault, dan enrichment parser harus dapat dikonfigurasi user.
- **Optional Enrichment:** Parser `@creator` / `#tags` / deteksi duplikat (`(1)`) memperkaya katalog tanpa menyembunyikan folder atau file yang tidak berpola.
- **Files & ZArchiver Engine:** Mendukung file explorer lintas kategori serta kompresi/ekstraksi multi-format (`tar.zst`, `.7z`, `.zip` AES-256, `.rar`) dengan native 16 KB page-size alignment.

## 3. Disiplin Kerja Repo
- **Zero Stubs / No TODOs:** Setiap commit/PR harus utuh dan terkompilasi penuh.
- **Conventional Commits:** `feat:`, `fix:`, `refactor:`, `test:`, `docs:`, `ci:`, `chore:`.
- **1 PR = 1 Tujuan:** Wajib lolos GitHub Actions (`:core:model:test`, `testDebugUnitTest`, `lintDebug`, `assembleDebug`) sebelum merge ke `main`.
- **Zero Secrets / Private Data:** Keystore (`.jks`), token, `cookies.txt`, dan path pribadi tidak pernah di-commit ke Git.
