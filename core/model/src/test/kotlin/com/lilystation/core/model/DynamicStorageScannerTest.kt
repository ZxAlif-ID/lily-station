package com.lilystation.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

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

    private fun createFile(root: File, relPath: String, sizeBytes: Int) {
        val file = File(root, relPath)
        file.parentFile?.mkdirs()
        file.writeBytes(ByteArray(sizeBytes) { 1 })
    }
}
