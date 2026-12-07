package com.lilystation.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class DynamicStorageScannerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun scansUnknownAndKnownFoldersDynamically() {
        val root = tempFolder.root
        createFile(root, "Movies/TikTok/creator_alpha_2026-08-17-18-01-05_1786964465301.mp4", 4096)
        createFile(root, "Downloads/Clips/Sample Edit #gaming #edit [9876543210].mp4", 2048)
        createFile(root, "Downloads/Social/sample_user_20260825_160139945 (1).jpg", 1024)
        createFile(root, "CustomCollection/vacation_clip.mp4", 8192)
        createFile(root, "Documents/notes.md", 512)
        createFile(root, "Documents/cookies.txt", 128)
        createFile(root, "Backups/snapshot.tar.zst", 16384)
        createFile(root, "Movies/.thumbnails/101279.jpg", 700)
        createFile(root, "EmptyNoise/zero.bin", 0)

        val result = StorageScanner.scan(root)

        assertEquals(9, result.totalScannedFiles)
        assertEquals(2, result.ignoredCount)
        assertEquals(700L, result.ignoredBytes)
        assertEquals(1, result.duplicateCount)
        assertEquals(1, result.sensitiveFiles.size)
        assertEquals("cookies.txt", result.sensitiveFiles.first().fileName)

        assertTrue((result.categoryCounts[FileCategory.VIDEOS] ?: 0) == 3)
        assertTrue((result.categoryCounts[FileCategory.IMAGES] ?: 0) == 1)
        assertTrue((result.categoryCounts[FileCategory.DOCUMENTS] ?: 0) == 2)
        assertTrue((result.categoryCounts[FileCategory.ARCHIVES] ?: 0) == 1)

        // Custom unknown folder is discovered dynamically without any hardcoding
        assertTrue(result.topFolders.any { it.name == "CustomCollection" && it.totalBytes == 8192L })

        assertEquals(1, result.platformCounts[MediaPlatform.TIKTOK])
        assertEquals(1, result.platformCounts[MediaPlatform.YTDLP])
        assertEquals(1, result.platformCounts[MediaPlatform.DOWNLOADS])
        assertEquals(1, result.platformCounts[MediaPlatform.OTHER])
    }

    @Test
    fun parsesMetadataWithoutHardcodedUsernames() {
        val tiktok = MediaFilenameParser.parse("/storage/emulated/0/Movies/TikTok/creator_alpha_2026-08-17-18-01-05_1786964465301.mp4")
        assertEquals(MediaPlatform.TIKTOK, tiktok.platform)
        assertEquals("creator_alpha", tiktok.creator)
        assertEquals("2026-08-17", tiktok.capturedDate)
        assertEquals("1786964465301", tiktok.externalId)

        val ytdlp = MediaFilenameParser.parse("/storage/emulated/0/Downloads/Clips/Demo #travel #vlog [AbCdEf12345].mp4")
        assertEquals(MediaPlatform.YTDLP, ytdlp.platform)
        assertEquals("AbCdEf12345", ytdlp.externalId)
        assertEquals(listOf("#travel", "#vlog"), ytdlp.tags)

        val dup = MediaFilenameParser.parse("/storage/emulated/0/Pictures/Social/sample_user_20260825_160139945 (1).jpg")
        assertEquals("sample_user", dup.creator)
        assertTrue(dup.isDuplicateCopy)
    }

    @Test
    fun honorsCustomScanRulesThreshold() {
        val customConfig = ScanRulesConfig(coldArchiveThresholdBytes = 1024L)
        assertEquals(
            StorageTier.COLD_ARCHIVE,
            DynamicStorageClassifier.classifyTier("/storage/emulated/0/Custom/big.mp4", 2048L, customConfig),
        )
        assertFalse(DynamicStorageClassifier.shouldIgnore("/storage/emulated/0/Custom/big.mp4", 2048L, customConfig))
    }

    @Test
    fun selectsLatestRollingDatabase() {
        val dbs = listOf(
            "msgstore-2026-11-21.1.db.crypt14",
            "msgstore-2026-11-27.1.db.crypt14",
            "msgstore-2026-11-23.1.db.crypt14",
        )
        assertEquals("msgstore-2026-11-27.1.db.crypt14", DynamicStorageClassifier.selectLatestRollingDb(dbs))
    }

    @Test
    fun indexesAudioDocsApksLargeAndJunkLists() {
        val root = tempFolder.root
        createFile(root, "Music/track.flac", 2048)
        createFile(root, "Podcasts/episode.opus", 1024)
        createFile(root, "Code/Main.kt", 640)
        createFile(root, "Documents/spec.pdf", 3072)
        createFile(root, "Installers/lily.apk", 4096)
        createFile(root, "Installers/bundle.apks", 8192)
        createFile(root, "Videos/big_clip.mp4", 16384)
        createFile(root, "Downloads/partial.crdownload", 512)
        createFile(root, "Downloads/Thumbs.db", 256)
        createFile(root, "Empty/zero.dat", 0)
        createFile(root, "Pictures/.nomedia", 0)

        val customConfig = ScanRulesConfig(
            coldArchiveThresholdBytes = 10_000L,
            largeFileFloorBytes = 5_000L,
        )
        val progressEvents = mutableListOf<Pair<Int, String>>()
        val result = StorageScanner.scan(root, config = customConfig) { count, folder ->
            progressEvents.add(count to folder)
        }

        assertEquals(2, result.audioFiles.size)
        assertEquals(2, result.docFiles.size)
        assertEquals(2, result.apkFiles.size)
        assertEquals(result.audioFiles, result.filesForCategory(FileCategory.AUDIO))
        assertEquals(result.docFiles, result.filesForCategory(FileCategory.DOCUMENTS))
        assertEquals(result.apkFiles, result.filesForCategory(FileCategory.APKS))

        // largeFiles >= min(10_000, 5_000) = 5_000 sorted desc: 16384, 8192
        assertEquals(listOf("big_clip.mp4", "bundle.apks"), result.largeFiles.map { it.fileName })

        // junkFiles includes zero.dat, partial.crdownload, Thumbs.db, excludes .nomedia
        val junkNames = result.junkFiles.map { it.fileName }.toSet()
        assertTrue("partial.crdownload" in junkNames)
        assertTrue("Thumbs.db" in junkNames)
        assertTrue("zero.dat" in junkNames)
        assertFalse(".nomedia" in junkNames)
        assertTrue(progressEvents.isNotEmpty())
    }

    @Test
    fun detectsExtensionsAndJunkCandidatesCorrectly() {
        assertEquals(FileCategory.DOCUMENTS, DynamicStorageClassifier.detectCategory("Engine.kt"))
        assertEquals(FileCategory.DOCUMENTS, DynamicStorageClassifier.detectCategory("config.toml"))
        assertEquals(FileCategory.ARCHIVES, DynamicStorageClassifier.detectCategory("backup.tar.zst"))
        assertEquals(FileCategory.APKS, DynamicStorageClassifier.detectCategory("app.xapk"))
        assertEquals(FileCategory.AUDIO, DynamicStorageClassifier.detectCategory("voice.m4a"))
        assertEquals(FileCategory.IMAGES, DynamicStorageClassifier.detectCategory("photo.heic"))
        assertEquals(FileCategory.VIDEOS, DynamicStorageClassifier.detectCategory("movie.mkv"))

        assertTrue(DynamicStorageClassifier.isJunkOrTempCandidate("/sdcard/Download/file.part", 1024))
        assertTrue(DynamicStorageClassifier.isJunkOrTempCandidate("/sdcard/cache/item.bin", 512))
        assertTrue(DynamicStorageClassifier.isJunkOrTempCandidate("/sdcard/notes.txt", 0))
        assertFalse(DynamicStorageClassifier.isJunkOrTempCandidate("/sdcard/Pictures/.nomedia", 0))
        assertFalse(DynamicStorageClassifier.isJunkOrTempCandidate("/sdcard/Documents/report.pdf", 2048))
    }

    @Test
    fun handlesSymlinkCyclesWithoutInfiniteLoop() {
        val root = tempFolder.root
        val dirA = File(root, "dirA").apply { mkdirs() }
        createFile(root, "dirA/sample.txt", 128)
        val linkInside = File(dirA, "loopBack").toPath()
        val linkCreated = runCatching {
            Files.createSymbolicLink(linkInside, root.toPath())
            true
        }.getOrDefault(false)

        val result = StorageScanner.scan(root)
        assertEquals(1, result.totalScannedFiles)
        if (linkCreated) {
            assertEquals(1, result.docFiles.size)
        }
    }

    @Test
    fun sortsBeforeTruncatingLimitsAcrossCategories() {
        val root = tempFolder.root
        createFileWithTime(root, "A_Older/old_photo.jpg", 100, mtimeMs = 1_000L)
        createFileWithTime(root, "A_Older/mid_photo.jpg", 100, mtimeMs = 2_000L)
        createFileWithTime(root, "Z_Newer/newest_photo.jpg", 100, mtimeMs = 9_000L)
        createFileWithTime(root, "Z_Newer/second_newest.jpg", 100, mtimeMs = 8_000L)

        createFileWithTime(root, "Archives/small.zip", 128, mtimeMs = 1_000L)
        createFileWithTime(root, "Archives/tiny.7z", 64, mtimeMs = 2_000L)
        createFileWithTime(root, "Archives/huge.tar.zst", 8192, mtimeMs = 3_000L)
        createFileWithTime(root, "Archives/big.tar.xz", 4096, mtimeMs = 4_000L)

        val result = StorageScanner.scan(
            root = root,
            config = ScanRulesConfig(maxIndexedItems = 2),
            maxMediaPreviewItems = 2,
        )

        assertEquals(
            listOf("newest_photo.jpg", "second_newest.jpg"),
            result.mediaFiles.map { it.fileName },
        )
        assertEquals(
            listOf("huge.tar.zst", "big.tar.xz"),
            result.archiveFiles.map { it.fileName },
        )
    }

    @Test
    fun parsesDateOnlyPrefixWithPrecompiledRegex() {
        val parsed = MediaFilenameParser.parse("/storage/emulated/0/DCIM/Camera/2026_08_17_20260817_123456.jpg")
        assertEquals(null, parsed.creator)
        assertEquals("2026-08-17", parsed.capturedDate)

        val imgPrefix = MediaFilenameParser.parse("/storage/emulated/0/DCIM/Camera/IMG_20260817_123456.jpg")
        assertEquals(null, imgPrefix.creator)
        assertEquals("2026-08-17", imgPrefix.capturedDate)
    }

    private fun createFileWithTime(root: File, relPath: String, sizeBytes: Int, mtimeMs: Long) {
        val file = File(root, relPath)
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(sizeBytes) { 1 })
        file.setLastModified(mtimeMs)
    }

    private fun createFile(root: File, relPath: String, sizeBytes: Int) {
        val file = File(root, relPath)
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(sizeBytes) { 1 })
    }
}
