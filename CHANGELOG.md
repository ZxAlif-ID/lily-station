# Changelog

Semua perubahan penting pada proyek **Lily Station** dicatat di berkas ini.

## [0.2.0-alpha.2] - 2026-11-30

### Fixed
- Mengatasi crash `IllegalArgumentException: Can only use lower 16 bits for requestCode` saat menekan izin akses storage (`FragmentActivity` dari `androidx.fragment:1.2.5` via `biometric:1.1.0` bentrok dengan 32-bit `ActivityResultRegistry`) dengan mematok `androidx.fragment:fragment-ktx:1.8.5` dan `androidx.lifecycle:lifecycle-runtime-compose:2.8.7`.
- Memperkuat launcher izin *All Files Access* dengan rantai fallback aman untuk ROM Android OEM, menambahkan re-check izin otomatis pada `Lifecycle.Event.ON_RESUME`, serta membungkus pemindaian background dalam `try/catch` aman.

## [0.2.0-alpha.1] - 2026-11-30

### Added
- **Full File Manager (`Files` Tab):** Penjelajah direktori penuh (`FilesExplorerScreen`) dengan *quick-jump chips*, breadcrumb navigasi, penyortiran (`NAME_ASC`, `NAME_DESC`, `SIZE_DESC`, `SIZE_ASC`, `DATE_DESC`, `TYPE_ASC`), mode Grid/List, multi-pilih (`SelectionActionBar`), Copy/Move dengan *sticky Paste Here*, Rename, Create Folder, Share, dan Delete melalui `FileOpsEngine`.
- **Built-in Media & File Previews:** `FilePreviewDialog` layar penuh (gambar zoom/pan, pemutar audio `MediaPlayer`, viewer PDF multi-halaman `PdfRenderer`, penampil teks/kode hingga 512 KB, daftar isi arsip, inspektor & installer APK, serta pratinjau video) + `FileDetailsSheet` dengan checksum async **MD5 + SHA-256** (`ChecksumEngine`) dan `ThumbnailCache` LruCache.
- **Real Multi-Format Archive Engine (`ArchiveEngine`):** Kompresi & ekstraksi nyata dengan proteksi Zip-Slip untuk **TAR.ZST** (`zstd-jni`), **7Z LZMA2** (`commons-compress`), **ZIP AES-256** (`zip4j`), **TAR.XZ**, serta inspeksi & ekstraksi **TAR.GZ / TGZ / TAR.BZ2 / TAR**.
- **Smart Junk Cleaner & SHA-256 Duplicate Finder:** Indeks `audioFiles`, `docFiles`, `apkFiles`, `largeFiles`, dan `junkFiles` di `:core:model` (`StorageScanner`, `DynamicStorageClassifier.isJunkOrTempCandidate`) + pembersih file duplikat 2-tahap (ukuran + SHA-256) dan sampah/cache 0-byte pada tab **Backup**.
- **Biometric Vault Lock & Android Intents:** Dukungan kunci biometrik opsional (`BiometricPrompt` + `FragmentActivity`) pada tab **Vault**, `FileProvider` (`${applicationId}.fileprovider`), serta instalasi APK dan berbagi multi-file via `AndroidFileIntents`.

### Changed
- Redesain `StorageOverviewCard` (`:core:designsystem`) menampilkan kapasitas nyata perangkat (`StatFs`), bar animasi 3-segmen, pill legenda rapi, dan indikator scan inline tanpa tombol bertumpuk.
- Penghapusan FAB kamera ambigu dan tombol Sync duplikat; pembaruan progress scan dipindahkan ke `MutableStateFlow` yang thread-safe dan navigasi ditingkatkan menjadi 5 tab (`Home`, `Files`, `Media`, `Backup`, `Vault`).

## [0.1.0-alpha.1] - 2026-11-29

### Added
- Engine pemindaian dinamis (`StorageScanner`, `DynamicStorageClassifier`, `MediaFilenameParser`, `ScanRulesConfig`) pada modul `:core:model`.
- Tema **Material 3 Expressive** + Dynamic Color + `AnimatedWavyProgressBar` + komponen Icon-First pada modul `:core:designsystem`.
- Shell aplikasi 4 tab (`Home`, `Media`, `Backup`, `Vault`) dengan izin runtime adaptif Android 10–16 (`:app`).
- Aset merek kustom SVG (`lily-station-icon.svg`, `lily-station-banner.svg`) dan dokumentasi dwibahasa (`README.md` ID & `README.en.md` EN).
- Pipeline GitHub Actions (`ci.yml` dan `release.yml`) dengan gerbang unit test + lint, penamaan APK dinamis per tag SemVer, serta pembuatan dan verifikasi otomatis `SHA256SUMS.txt` & `MD5SUMS.txt`.
