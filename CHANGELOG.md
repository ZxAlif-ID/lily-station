# Changelog

Semua perubahan penting pada proyek **Lily Station** dicatat di berkas ini.

## [0.1.0-alpha.1] - 2026-11-29

### Added
- Engine pemindaian dinamis (`StorageScanner`, `DynamicStorageClassifier`, `MediaFilenameParser`, `ScanRulesConfig`) pada modul `:core:model`.
- Tema **Material 3 Expressive** + Dynamic Color + `AnimatedWavyProgressBar` + komponen Icon-First pada modul `:core:designsystem`.
- Shell aplikasi 4 tab (`Home`, `Media`, `Backup`, `Vault`) dengan izin runtime adaptif Android 10–16 (`:app`).
- Aset merek kustom SVG (`lily-station-icon.svg`, `lily-station-banner.svg`) dan dokumentasi dwibahasa (`README.md` ID & `README.en.md` EN).
- Pipeline GitHub Actions (`ci.yml` dan `release.yml`) dengan gerbang unit test + lint, penamaan APK dinamis per tag SemVer, serta pembuatan dan verifikasi otomatis `SHA256SUMS.txt` & `MD5SUMS.txt`.
