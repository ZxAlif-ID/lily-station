# Changelog

Semua perubahan penting pada proyek **Lily Station** dicatat di berkas ini.

## [0.4.0-alpha.8] - 2026-12-11

### Added
- **Built-In On-Device Split APK Installer (`SplitApkInstallerEngine`, `SplitApkInstallReceiver`):** Mendukung pemasangan langsung di perangkat tanpa ADB untuk bundel `.apks`, `.apk+`, `.xapk`, `.apkm`, maupun `.apk` tunggal via `PackageInstaller.Session` (`MODE_FULL_INSTALL`, streaming `openWrite`/`fsync`, `PendingIntent` eksplisit `FLAG_MUTABLE` patuh Android 12–16, dan dialog konfirmasi sistem native pada `STATUS_PENDING_USER_ACTION`).
- **Bundle Metadata & Preview (`ThumbnailCache`, `FilePreviewDialog`, `FilesExplorerScreen`, `MainActivity`):** Menambahkan inspeksi ikon & metadata bundel split APK pada pratinjau/thumbnail, tombol `Install Bundle` langsung di pratinjau, menu `Install Split Bundle` di `Files`, aksi `Install` setelah ekstraksi pada `ApkExtractorSheet`, serta penanganan `ACTION_VIEW` untuk `.apks`/`.apk+`/`.xapk`/`.apkm`.

### Fixed
- **Split APK Bundle Extraction (`ApkExtractorEngine`, `AndroidManifest.xml`):** Menambahkan izin `QUERY_ALL_PACKAGES` untuk visibilitas aplikasi terinstal penuh, membaca `sourceDir`/`splitSourceDirs` (dengan fallback `splitPublicSourceDirs` agar array kosong tidak mengabaikan split), serta menulis arsip `.apks` menggunakan `ZipArchiveOutputStream` (`STORED`, UTF-8, Zip64 `AsNeeded`) lengkap dengan `meta.sai_v2.json`, `info.json`, dan `icon.png` agar valid di Lily Station, SAI, ZArchiver, maupun File Manager +.
- **Unit Tests (`Stage4EnginesTest`):** Menambahkan pengujian JVM untuk metadata SAI v2/icon pada `.apks`, ekstraksi dan pengurutan `.apkm`/`.apk+`, proteksi Zip-Slip, dan deteksi ekstensi bundel APK.

## [0.4.0-alpha.7] - 2026-12-11

### Fixed
- **Split APK Bundle Extraction (`ApkExtractorEngine`, `ApkExtractorSheet`):** Memperbaiki bug backup aplikasi Android App Bundle (Split APK) yang sebelumnya hanya menyalin `base.apk` dan kehilangan `splitPublicSourceDirs` / `splitSourceDirs` (seperti library native `split_config.*.apk` dan resource density). Aplikasi split kini diekspor lengkap sebagai arsip `.apks` (`ZipEntry.STORED` streaming + CRC32 dengan penulisan atomik `.tmp`), menampilkan jumlah APK dan total ukuran seluruh split pada daftar `ApkExtractorSheet`, sementara aplikasi tunggal tetap diekspor sebagai `.apk`.
- **Unit Tests (`Stage4EnginesTest`):** Menambahkan pengujian JVM untuk penyalinan APK tunggal (termasuk resolusi bentrok nama) dan pengemasan bundle Split APK `.apks`.

## [0.4.0-alpha.6] - 2026-12-07

### Added
- **Favorites Library (`FavoritesStore`, `FavoritesScreen`, `HomeScreen`):**
  - Penyimpanan favorit atomik (`StateFlow<List<FavoriteItem>>`) dengan klasifikasi otomatis **Media** (gambar/video) vs **Non-Media** (audio/PDF/dokumen/arsip/APK/lainnya), selalu diurutkan **Terbaru -> Terlama** (`addedAtMs` desc, tie-break `lastModifiedMs` desc).
  - Tombol Bintang (`★` / `☆`) tepat di sebelah kiri ikon Info pada `MediaGalleryViewer` dan `FilePreviewDialog`, serta opsi `"Add to Favorites"` / `"Remove from Favorites"` di menu `⋮` `FilesExplorerScreen`.
  - Layar **Favorites** diakses langsung dari kartu menonjol di tab **Home** (tetap menjaga 5 tab navigasi utama) dengan 3 sesi terisolasi ketat (**`Media`** | **`Non-Media`** | **`All`**) dan isolasi *swipe/queue* per sesi tanpa bocor lintas kategori.
- **Unified Diagnostics & Cross-Session Crash Recovery (`LilyDiagnostics`):**
  - Menyatukan laporan crash dan dump diagnostik ke satu file tunggal yang selalu menimpa versi sebelumnya: `/sdcard/Lily/lily-station-latest.txt` (fallback `${filesDir}/logs/lily-station-latest.txt`).
  - Mode rekam log langsung (**Start Log Capture** <-> **Stop & Save Log**) di menu `⋮` TopAppBar lengkap dengan indikator **`● REC`** di bilah atas.
  - Pemulihan otomatis crash OS/native/ANR sesi sebelumnya pada Android 11+ (`ActivityManager.getHistoricalProcessExitReasons`) + `logcat -d -b crash -t 200` terdeduplikasi.

### Fixed & Hardened
- **Android 10 Legacy Storage & Predictive Back (`AndroidManifest.xml`, `LilyStationApp`):** Menambahkan `android:requestLegacyExternalStorage="true"`, izin `WRITE_EXTERNAL_STORAGE` (API 29), serta `android:enableOnBackInvokedCallback="true"`.
- **Release Signing Guard (`app/build.gradle.kts`, `release.yml`):** Mewajibkan keystore rilis saat `REQUIRE_RELEASE_SIGNING=true` (diterapkan CI pada tag stabil tanpa `-`) dan membatasi fallback *preview-signed* hanya untuk tag pra-rilis (`-alpha`/`-beta`/`-rc`) dengan peringatan eksplisit.
- **Keamanan & Isolasi URI (`VaultScreen`, `LilyStationApp`, `file_paths.xml`, `GalleryProEngine`):** Mengunci ulang Vault otomatis saat aplikasi masuk background (`ON_STOP`), mempersempit `<cache-path>` dan `<files-path>` di `file_paths.xml` ke subfolder eksplisit (`shared/`, `logs/`, `exports/`), serta menjaga `createCleanShareCopy` dan fallback ekspor memakai subfolder tersebut.
- **Stabilitas Video `<= 360p` & Trash Atomik (`GalleryProEngine`, `TrashEngine`):** Memperbaiki crash `recycled bitmap` pada video `<= 360p` (`if (thumbBmp !== frame) frame.recycle()`), mengunci `manifest.tsv` dengan `Mutex` + penulisan atomik `.tmp`, dan memicu `MediaScannerConnection.scanFile` pada trash/restore/delete.
- **Media3 Audio Pro (`GlobalAudioPlayer`, `LilyAudioPlaybackService`):** Mengisi `MediaMetadata` untuk seluruh track `1..N`, memperbaiki bug antrean `attachOrPlay`, memindahkan *sleep timer* ke coroutine scope player, dan membersihkan `MediaController.releaseFuture` + `stopService` di `stopAndClear()`.
- **Performa Compose & Akurasi Scan (`LilyStationApp`, `FloatingPillNavBar`, `StorageScanner`, `MediaFilenameParser`, `FileDetailsSheet`, `FilePreviewDialog`):** Menjaga state tab via `rememberSaveableStateHolder()`, memindahkan `SnackbarHost` ke layer root `zIndex(20f)`, mengisolasi `scanProgressFlow`, memindahkan FUSE I/O sinkron (termasuk `PdfHolder.close()`) ke `Dispatchers.IO`, menyortir hasil `StorageScanner` sebelum pemangkasan batas, mengkompilasi ulang `Regex` di `MediaFilenameParser`, dan menganimasikan kapsul `FloatingPillNavBar` murni lewat `graphicsLayer`.

## [0.4.0-alpha.5] - 2026-11-30

### Added
- **Clean-Room Media3 Audio Pro (`LilyAudioPlaybackService`, `GlobalAudioPlayer`, `AudioPreviewPane`):**
  - **System Media Notification & Lockscreen Controls:** Layanan foreground `MediaSessionService` (`foregroundServiceType="mediaPlayback"`) dengan izin notifikasi Android 13+, kontrol play/pause/next/prev bawaan Android & Bluetooth, serta fallback lokal aman.
  - **Auto-Queue & Swipe Track Switching:** Memutar lagu dari `Files` atau `Media` otomatis memuat antrean folder/daftar; geser kiri/kanan pada sampul album (`HorizontalPager`) maupun `PersistentMiniAudioBar` untuk lompat lagu langsung.
  - **Embedded Artwork, Audio Spec Pill, Queue Sheet & Sleep Timer:** Ekstraksi cover art + gradien latar dinamis, badge codec/bitrate/sample-rate (`FLAC · kbps · kHz`), kontrol Shuffle/Repeat, sheet antrean *Up Next*, serta *Sleep Timer* (15m / 30m / 60m / akhir lagu).
- **AMOLED Pure Black Mode (`LilyPersonalization`, `LilyTheme`, `AppearanceScreen`):** Opsi permukaan `#000000` sejati saat Mode Gelap aktif.
- **Media Hub Albums Browser (`MediaScreen`):** Mode **Albums** 2 kolom per folder media (cover thumbnail + jumlah item) melengkapi timeline *All / Videos / Images / Audio*.
- **Vault Inline Search & Quick Trash (`VaultScreen`):** Bilah pencarian dokumen/konfigurasi di dalam tab Vault + tombol cepat pindah ke Recycle Bin pada daftar *Credentials Guard*.

### Changed
- **Global Chrome Declutter (`LilyStationApp`):** Merapikan TopAppBar menjadi header 3-bagian yang tenang (`Title + status ●`, `Search` kontekstual, dan menu `⋮` untuk Rescan), plus gradasi *bottom edge scrim* di belakang dock kaca cair.
- **Icon-First Home Dashboard (`HomeScreen`):** Memadatkan 4 kartu pilar, mengganti strip tool `3+2` menjadi **1 baris 5 ikon bulat simetris** (`Large`, `Dupes`, `Junk`, `Trash`, `APKs`), menghapus duplikasi blok teks *Treemap*, dan menyatukannya menjadi daftar **`Top Folders`** lengkap dengan *progress bar* proporsional.
- **Files Unified Path & Places Switcher (`FilesExplorerScreen`):** Menghapus tumpukan bar atas (`QuickJumpChipRow` + chip `Internal` ganda) menjadi **1 baris Path Switcher interaktif** (`[📱 Internal ▾] › Subfolder`) yang sekaligus memuat *Quick Places*, volume SD/USB OTG, dan *Pinned Folders*.
- **Backup Segmented Sub-Tabs & Scroll Fix (`BackupArchiveScreen`):** Memecah 10 kartu bertumpuk menjadi 2 sub-tab fokus (**`Clean & Intel`** | **`Archive & Rules`**), menambah *shortcut APK Extractor*, membatasi daftar awal `Large Files` (top 5 + ekspansi), memperbaiki bug indeks scroll shortcut dari `Home`, dan menghapus tombol placeholder non-aktif.

## [0.4.0-alpha.4] - 2026-11-30

### Added
- **Stage 4 Power-User File Manager & Storage Intelligence (`TrashAndPinsEngine`, `StorageIntelEngine`, `Stage4Sheets`):**
  - **Local Recycle Bin / Trash (30 Hari):** Penghapusan file dari `Files`, `Media`, dan `Gallery` memindahkan item secara aman ke `.lily_trash/` (terlindung `.nomedia`) dengan opsi **Restore**, **Erase Forever**, **Empty Trash**, serta pembersihan otomatis item kedaluwarsa (`> 30` hari).
  - **Pinned Folders & Installed App APK Extractor:** Pin folder favorit dari `Files` ke tab **Home**, dan backup APK aplikasi terinstal via `PackageManager` ke `/sdcard/Lily/APK-Backups/`.
  - **Batch Rename Engine (`BatchRenameDialog`):** Ubah nama massal dengan prefix/suffix, find & replace, transformasi huruf (`Keep` / `lower` / `UPPER` / `Title`), penomoran urut, token tanggal, serta eksekusi *two-pass* aman anti-bentrok nama.
  - **Interactive Storage Treemap (`StorageTreemapCard`):** Visualisasi proporsional folder pemakan ruang terbesar di `Home` (tap blok untuk membuka folder langsung).
  - **Similar Photo Finder (`dHash` 64-bit) & App Media Cleaner:** Deteksi grup foto mirip/burst tanpa dependensi C++, serta pembersih aman folder *Sent*/cache WhatsApp/Telegram & folder kosong di tab **Backup**.
- **Media Multi-Select & Files Oldest Sort:**
  - Tekan lama item di **Media Hub** masuk ke mode multi-pilih (`SelectionActionBar`) untuk **Copy**, **Move** (langsung lompat ke `Files` dengan *Paste Here*), **Batch Rename**, **Compress**, **Share**, dan **Trash/Delete**.
  - Menambahkan opsi urutkan **Oldest (`DATE_ASC`)** pada `FileOpsEngine` dan `FilesExplorerScreen`.

### Improved
- **Gallery Velocity Flick Dismiss & Seek Popup Position (`MediaGalleryViewer`):**
  - Gesture tutup 1 jari ala Recent Apps berbasis `VelocityTracker` dengan tarikan bebas 2D, pembulatan sudut dinamis, penyusutan latar mulus tanpa bayangan kotak hitam kaku, serta animasi masuk/keluar halus tanpa jeda diam di bawah layar.
  - Memindahkan pill indikator `-10s` / `+10s` ke atas kontrol tengah agar tidak bertabrakan dengan tombol Play/Pause serta memperbaiki bug tampilan `+0s` saat memudar.

## [0.4.0-alpha.3] - 2026-11-30

### Added
- **Video Orientation, Lock & Silent Screenshot Effect (`MediaGalleryViewer`, `GalleryProEngine`):**
  - Toggle orientasi Portrait <-> Landscape (`configChanges` tanpa mereset `ExoPlayer`) lengkap dengan **Auto-Fit** dan **Immersive Fullscreen**, mode **Lock Screen**, gesture **Hold-to-2x Speed**, serta **`VideoResumeStore`** yang melanjutkan timestamp untuk video `>= 2` menit.
  - Menata bottom bar video menjadi **1 baris tetap** (`Mute`, `Speed`, `Loop`, `Rotate`, `Share`, `⋮`) dengan aksi lanjutan di menu `⋮`, plus efek animasi screenshot 4 sudut kaca tanpa audio & kartu preview mengambang.
- **Liquid / Wrapping Glass Bottom Bar (`FloatingPillNavBar`):** Kapsul navigasi kaca cair kontinu bergaya ColorOS 17 / iOS dengan peregangan elastis pegas, dukungan geser jari antar-tab, konten mengalir di belakang dock, dan transisi tab anti-tembus bayangan.
- **Media Hub Declutter & Fast-Scroll (`MediaScreen`):** Header 2 baris ringkas + **Filter & Sort Bottom Sheet** (`Newest`, `Oldest`, `Largest`, `Name A-Z`, platform, `@creator`/`#tag`), pengalih kepadatan `2x` / `3x` / `4x` / `List`, filter background ber-debounce 180 ms, rel *Fast-Scroll* bergelembung `MMM yyyy`, dan tombol *Jump-to-Top*.
- **Diagnostics & Crash Catcher (`LilyDiagnostics`):** Penangkap crash global `UncaughtExceptionHandler` dan menu **"Dump Diagnostic Log (/sdcard/Lily/)"** untuk menyimpan info perangkat/RAM, crash terakhir, ring-buffer event, dan tail `logcat` proses aplikasi ke `/sdcard/Lily/`.

### Fixed
- **Audio Player Unification (`GlobalAudioPlayer`, `FilePreviewDialog`):** Menghapus `MediaPlayer` lokal terpisah sehingga pemutar penuh dan mini bar selalu berbagi satu instance `ExoPlayer` (nol desync & nol suara ganda), otomatis pause saat video dibuka.
- **Hardening Video Besar & Layering `±10s`:** Membatasi buffer memori `ExoPlayer` (`DefaultLoadControl` 16 MB), mengaktifkan decoder fallback, men-trim cache gambar untuk video `> 80 MB`, dan menaikkan z-order popup seek ke layer paling atas.

## [0.4.0-alpha.2] - 2026-11-30

### Added
- **Gallery Pro Engine (`GalleryProEngine`, `MediaGalleryViewer`):**
  - **1:1 Tiled Viewport Zoom (`BitmapRegionDecoder`):** Saat foto diperbesar (`> 1.6x`, hingga `8x`), area layar di-decode ulang langsung dari piksel mentah sumber secara *real-time* untuk ketajaman setara galeri bawaan tanpa membengkakkan RAM.
  - **Modern `ImageDecoder` Pipeline:** Dukungan warna lebar (Display P3), animasi GIF/WebP (`AnimatedImageDrawable`), **Ultra HDR Gainmap** (`ActivityInfo.COLOR_MODE_HDR` pada Android 14+), dan **Neighbor Pre-Cache (`±1`)** agar swipe halaman selalu instan.
  - **1-Tap Clean Share (`EXIF Stripper`):** Membagikan salinan bersih foto tanpa GPS, tipe perangkat, dan metadata kamera.
- **Video Pro Controls & Lossless MediaMuxer Tools:**
  - Toggle layar **Fit ↔ Fill (`RESIZE_MODE_ZOOM`)**, gesture vertikal tepi kiri/kanan untuk **Kecerahan & Volume**, **Video Frame Capture** (simpan PNG dari posisi aktif), serta dialog **Lossless Quick Trim / Mute** berbasis Android `MediaExtractor` + `MediaMuxer` tanpa re-encode dan tanpa FFmpeg.
- **Persistent Mini Audio Player (`GlobalAudioPlayer`, `PersistentMiniAudioBar`):** Pemutar mini melayang di atas nav dock yang tetap memutar audio sambil menjelajah tab dan folder.

## [0.4.0-alpha.1] - 2026-11-30

### Added
- **Appearance & Personalization Engine (`AppearanceScreen`, `LilyPersonalization`, `ExpressiveComponents`):** Sistem personalisasi visual terinspirasi [Liliya2727/AZenith](https://github.com/Liliya2727/AZenith) dengan pilihan Mode Tema (*System / Dark / Light*), 6 *Color Palette Presets* (*Dynamic, Soft Lilac, Gothic Rose, Forest Sage, Ocean Slate, Amber Dusk*), 4 tingkat **Accent Intensity** HSL (*Neutral* hingga *Vibrant*), 3 **Card Corner Style** (*Rounded / Smooth / Soft*), skala animasi, **Floating Pill Navigation Bar** (*Nav Scale* & *Label Mode*), serta **ThemeChangeBar** (*live preview* + `Discard / Save Theme` sebelum commit).
- **Custom Home Hero Banner & Chibi Adaptive Icon:** Ikon aplikasi adaptif chibi orisinal terinspirasi karakter *Lily* (*Wuthering Waves* v3.8) beserta *Hero Banner* di tab **Home** yang dapat diganti gambar kustom dari galeri atau disembunyikan.
- **About, Credits & Apache-2.0 Notice (`AboutCreditsSheet`, `NOTICE.md`):** Halaman *About & Licenses* di aplikasi serta file `NOTICE.md` yang mencantumkan atribusi terbuka, pustaka open-source, dan pernyataan *fan-art* non-komersial.

### Changed
- **Relicensed to Apache-2.0:** Memperbarui lisensi repositori dari MIT menjadi **Apache License 2.0** (`LICENSE`, `NOTICE.md`, `CITATION.cff`, dan dokumentasi README).
- Memperbarui `README.md` & `README.en.md` dengan hero banner baru (`docs/assets/lily-station-hero-banner.webp`).

## [0.3.0-alpha.3] - 2026-11-30

### Fixed
- **Swipe Kiri/Kanan `HorizontalPager` pada Foto & Video (`MediaGalleryViewer`):** Menghapus konsumsi `PointerEventPass.Final` pada container induk `MediaGalleryViewer` yang membatalkan seluruh deteksi swipe horizontal `HorizontalPager`, serta mengganti `detectVerticalDragGestures` dengan pendeteksi berdasar sudut & *touch slop* (`awaitEachGesture`) agar swipe horizontal/diagonal selalu langsung lolos ke pager.
- **Intersep Sentuhan Video (`InAppVideoPlayerPane`):** Menjadikan `PlayerView` *touch-transparent* (`isClickable = false`, `setOnTouchListener { _, _ -> false }`) dengan overlay tap/double-tap Compose di atasnya sehingga video dapat digeser ke media lain dengan mulus.
- **Hand-Off Tepi Gambar Zoom & Galeri dari Berbagai Tab:** Menjaga `HorizontalPager` tetap aktif selama foto di-zoom untuk *edge-handoff* tepi ke halaman berikutnya, serta memperluas `openSinglePreview` agar membuka daftar media satu folder dari `MediaStore` saat foto/video dibuka dari Home, Vault, atau Detail.

## [0.3.0-alpha.2] - 2026-11-30

### Fixed
- **Edge-to-Edge Media & File Preview Centering:** Memindahkan `MediaGalleryViewer` dan `FilePreviewDialog` keluar dari jendela `Dialog` sekunder ke root `Box` di `MainActivity` (beserta `BackHandler` dan kontrol ikon *status/navigation bar* otomatis via `WindowCompat`), mengatasi bug tombol aksi yang tenggelam di bawah navigation bar serta status bar abu-abu.
- **Swipe Gallery Foto Kiri/Kanan (`HorizontalPager`):** Mengganti `detectTransformGestures` yang memblokir geser horizontal dengan *handler* multi-touch terpadu (`awaitEachGesture`), sehingga geser antar foto pada zoom `1x` maupun saat mencapai tepi gambar zoom bekerja mulus, serta menambah penanganan orientasi EXIF penuh (`JPG/WebP/HEIC`).

### Changed
- **Redesain UI/UX Media3 Video Player & Photo Dock:** Menyatukan HUD video dan bar aksi ke satu *glass dock* bawah bebas tumpang-tindih lengkap dengan tombol `-10s` / `Play-Pause` / `+10s` tepat di tengah layar, *double-tap* kiri/kanan `±10s`, *custom slim Canvas seekbar*, toggle *Repeat/Loop*, serta *auto-hide* kontrol saat video diputar.
- **Tiga Varian R8 Release APK:** Mengaktifkan `isUniversalApk = true` pada `splits.abi` beserta pipeline rilis untuk menghasilkan **3 APK** (`arm64-v8a`, `armeabi-v7a`, dan `universal`) dengan verifikasi `SHA256SUMS.txt` dan `MD5SUMS.txt` multi-file.

## [0.3.0-alpha.1] - 2026-11-30

### Added
- **In-App Media3 ExoPlayer & Swipeable Photo/Video Gallery (`MediaGalleryViewer`):** Pemutar video bawaan (`androidx.media3:media3-exoplayer` + `view_lily_video_player.xml` TextureView) dengan seekbar, `-10s`/`+10s`, mute, kontrol kecepatan (`0.5x`–`2x`), `HorizontalPager` geser antar foto & video di folder/filter yang sama, zoom gambar dengan spring double-tap/pinch, serta *interruptible swipe-down to dismiss* terinspirasi **ColorOS 17**.
- **MediaStore Fast Indexer (`MediaStoreRepository`):** Indeks cepat foto, video (dengan badge durasi), dan audio langsung dari Android `MediaStore` di `Dispatchers.IO` (< 300 ms) plus cache thumbnail OS via `ContentResolver.loadThumbnail`.
- **R8 Release & ABI Split Pipeline:** Konfigurasi R8 full shrinking + `isShrinkResources = true`, filter resource (`en`, `in`), dan `splits.abi` (`arm64-v8a` & `armeabi-v7a`) agar ukuran APK rilis turun drastis ke **< 15–20 MB**.

### Changed
- **Fluid Motion Physics (`LilyMotion`):** Menambahkan token pegas terkalibrasi (`SpatialSpring`, `SpatialIntOffsetSpring`, `TactileSpring`, `EffectsSpring`, `ProgressSpring`) dan transisi tab direksional tanpa patah.
- **Zero Main-Thread Disk I/O & Frame Budget Optimization:** Menghapus pemanggilan `File.lastModified()` dari composables scroll (`FormatUtils.rememberAsyncThumbnail`), membungkus `rememberInfiniteTransition` agar non-aktif saat idle (`RescanIconButton`, `AnimatedWavyProgressBar`), membatasi decode serentak via `Semaphore(4)` + `RGB_565` pada `ThumbnailCache`, dan menambahkan `contentType` + `Modifier.animateItem()` pada daftar/grid.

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
