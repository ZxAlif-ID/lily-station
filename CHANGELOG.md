# Changelog

Semua perubahan penting pada proyek **Lily Station** dicatat di berkas ini.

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
