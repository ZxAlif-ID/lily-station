package com.lilystation.app.engine

import com.lilystation.core.model.ArchiveFormat
import com.lilystation.core.model.DiscoveredFile
import com.lilystation.core.model.FileCategory
import com.lilystation.core.model.StorageTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ArchiveAndFileOpsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun checksumMatchesKnownVectors() {
        val sample = tempFolder.newFile("hello.txt")
        sample.writeText("lily-station", Charsets.UTF_8)

        val sha256 = ChecksumEngine.sha256(sample)
        val md5 = ChecksumEngine.md5(sample)

        assertEquals(64, sha256.length)
        assertEquals(32, md5.length)
        assertEquals(sha256, sha256.lowercase())
        assertEquals(md5, md5.lowercase())
        assertEquals("a591a6d40bf420404a011733cfb7b190d62c65bf0bcda32b57b277d9ad9f146e", sha256Of("Hello World"))
        assertEquals("b10a8db164e0754105b7a99be72e3fe5", md5Of("Hello World"))
    }

    @Test
    fun listDirectorySortsFoldersFirstAndFiltersHiddenAndQuery() {
        val root = tempFolder.newFolder("browser")
        File(root, "alpha.txt").writeText("a")
        File(root, "zeta.mp4").writeBytes(ByteArray(200))
        File(root, ".secret.txt").writeText("hidden")
        File(root, "BetaDir").mkdirs()
        File(root, ".hiddenDir").mkdirs()

        val defaultEntries = FileOpsEngine.listDirectory(root, showHidden = false, sortOrder = FileSortOrder.NAME_ASC)
        assertEquals(listOf("BetaDir", "alpha.txt", "zeta.mp4"), defaultEntries.map { it.name })
        assertTrue(defaultEntries.first().isDirectory)

        val allEntries = FileOpsEngine.listDirectory(root, showHidden = true, sortOrder = FileSortOrder.SIZE_DESC)
        assertEquals(listOf(".hiddenDir", "BetaDir", "zeta.mp4", ".secret.txt", "alpha.txt"), allEntries.map { it.name })

        val filtered = FileOpsEngine.listDirectory(root, showHidden = true, query = "zeta")
        assertEquals(listOf("zeta.mp4"), filtered.map { it.name })
    }

    @Test
    fun createFolderRenameCopyMoveDeleteAndGuards() {
        val workspace = tempFolder.newFolder("ops")
        assertTrue(FileOpsEngine.createFolder(workspace, "").isFailure)
        assertTrue(FileOpsEngine.createFolder(workspace, "..").isFailure)
        assertTrue(FileOpsEngine.createFolder(workspace, "a/b").isFailure)
        assertTrue(FileOpsEngine.createFolder(workspace, "a\\b").isFailure)

        val folder = FileOpsEngine.createFolder(workspace, "Projects").getOrThrow()
        assertTrue(folder.isDirectory)

        val srcFile = File(folder, "note.txt").apply { writeText("hello engine") }
        val renamed = FileOpsEngine.rename(srcFile, "readme.txt").getOrThrow()
        assertEquals("readme.txt", renamed.name)
        assertFalse(srcFile.exists())

        // Guard against copying directory into itself or descendant
        val childDir = File(folder, "nested").apply { mkdirs() }
        assertTrue(FileOpsEngine.copyTo(listOf(folder), folder).isFailure)
        assertTrue(FileOpsEngine.copyTo(listOf(folder), childDir).isFailure)
        assertTrue(FileOpsEngine.moveTo(listOf(folder), childDir).isFailure)

        // Copy & Move
        val destDir = File(workspace, "Backup").apply { mkdirs() }
        assertEquals(1, FileOpsEngine.copyTo(listOf(folder), destDir).getOrThrow())
        assertEquals("hello engine", File(destDir, "Projects/readme.txt").readText())

        val moveTarget = File(workspace, "ArchiveBin").apply { mkdirs() }
        assertEquals(1, FileOpsEngine.moveTo(listOf(renamed), moveTarget).getOrThrow())
        assertFalse(renamed.exists())
        assertTrue(File(moveTarget, "readme.txt").exists())

        assertEquals(1, FileOpsEngine.deleteAll(listOf(File(moveTarget, "readme.txt"))).getOrThrow())
        assertFalse(File(moveTarget, "readme.txt").exists())
    }

    @Test
    fun findDuplicatesUsesSizeThenSha256() {
        val dir = tempFolder.newFolder("dups")
        val f1 = File(dir, "a.bin").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val f2 = File(dir, "b.bin").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        val f3SameSizeDiffData = File(dir, "c.bin").apply { writeBytes(byteArrayOf(9, 8, 7, 6)) }
        val f4Zero = File(dir, "zero1.bin").apply { writeBytes(ByteArray(0)) }
        val f5Zero = File(dir, "zero2.bin").apply { writeBytes(ByteArray(0)) }

        val discovered = listOf(f1, f2, f3SameSizeDiffData, f4Zero, f5Zero).map { file ->
            DiscoveredFile(
                path = file.absolutePath,
                relativePath = file.name,
                folderPath = dir.absolutePath,
                fileName = file.name,
                sizeBytes = file.length(),
                lastModifiedMs = file.lastModified(),
                tier = StorageTier.MEDIA_COLLECTOR,
                category = FileCategory.OTHER,
            )
        }

        val groups = FileOpsEngine.findDuplicates(discovered)
        assertEquals(1, groups.size)
        assertEquals(setOf("a.bin", "b.bin"), groups.first().map { it.fileName }.toSet())
    }

    @Test
    fun archiveRoundtripZipAesTarZstSevenZAndTarXz() {
        val srcRoot = tempFolder.newFolder("archive_src")
        val sub = File(srcRoot, "docs").apply { mkdirs() }
        File(sub, "manifest.json").writeText("""{"app":"lily"}""")
        File(srcRoot, "payload.txt").writeText("stream-roundtrip-content-0123456789")

        val outDir = tempFolder.newFolder("archives")

        // 1. ZIP with AES-256 password
        val zipOut = File(outDir, "bundle.zip")
        ArchiveEngine.compress(listOf(srcRoot), zipOut, ArchiveFormat.ZIP, password = "secret-pass").getOrThrow()
        val zipEntries = ArchiveEngine.listEntries(zipOut, password = "secret-pass").getOrThrow()
        assertTrue(zipEntries.any { it.path.endsWith("archive_src/docs/manifest.json") })

        val badExtractDir = File(outDir, "bad_zip")
        assertTrue(ArchiveEngine.extractArchive(zipOut, badExtractDir, password = "wrong").isFailure)

        val zipExtractDir = File(outDir, "out_zip")
        ArchiveEngine.extractArchive(zipOut, zipExtractDir, password = "secret-pass").getOrThrow()
        assertEquals("""{"app":"lily"}""", File(zipExtractDir, "archive_src/docs/manifest.json").readText())
        assertEquals("stream-roundtrip-content-0123456789", File(zipExtractDir, "archive_src/payload.txt").readText())

        // 2. TAR.ZST roundtrip
        val tarZstOut = File(outDir, "bundle.tar.zst")
        ArchiveEngine.compress(listOf(srcRoot), tarZstOut, ArchiveFormat.TAR_ZST).getOrThrow()
        val zstEntries = ArchiveEngine.listEntries(tarZstOut).getOrThrow()
        assertTrue(zstEntries.any { it.path.endsWith("archive_src/payload.txt") })
        val zstExtractDir = File(outDir, "out_zst")
        ArchiveEngine.extractArchive(tarZstOut, zstExtractDir).getOrThrow()
        assertEquals("stream-roundtrip-content-0123456789", File(zstExtractDir, "archive_src/payload.txt").readText())

        // 3. 7Z roundtrip
        val sevenZOut = File(outDir, "bundle.7z")
        ArchiveEngine.compress(listOf(srcRoot), sevenZOut, ArchiveFormat.SEVEN_Z).getOrThrow()
        val sevenZEntries = ArchiveEngine.listEntries(sevenZOut).getOrThrow()
        assertTrue(sevenZEntries.any { it.path.endsWith("archive_src/docs/manifest.json") })
        val sevenZExtractDir = File(outDir, "out_7z")
        ArchiveEngine.extractArchive(sevenZOut, sevenZExtractDir).getOrThrow()
        assertEquals("""{"app":"lily"}""", File(sevenZExtractDir, "archive_src/docs/manifest.json").readText())

        // 4. TAR.XZ roundtrip
        val tarXzOut = File(outDir, "bundle.tar.xz")
        ArchiveEngine.compress(listOf(srcRoot), tarXzOut, ArchiveFormat.TAR_XZ).getOrThrow()
        val xzEntries = ArchiveEngine.listEntries(tarXzOut).getOrThrow()
        assertTrue(xzEntries.any { it.path.endsWith("archive_src/payload.txt") })
        val xzExtractDir = File(outDir, "out_xz")
        ArchiveEngine.extractArchive(tarXzOut, xzExtractDir).getOrThrow()
        assertEquals("stream-roundtrip-content-0123456789", File(xzExtractDir, "archive_src/payload.txt").readText())
    }

    @Test
    fun rejectsZipSlipPathTraversalAndRar() {
        val sandbox = tempFolder.newFolder("zipslip")
        val evilZip = File(sandbox, "evil.zip")
        ZipOutputStream(FileOutputStream(evilZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../escaped.txt"))
            zos.write("pwned".toByteArray())
            zos.closeEntry()
        }

        val destDir = File(sandbox, "target/inner").apply { mkdirs() }
        val result = ArchiveEngine.extractArchive(evilZip, destDir)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull() is SecurityException)
        assertFalse(File(sandbox, "escaped.txt").exists())

        val fakeRar = File(sandbox, "sample.rar").apply { writeBytes(byteArrayOf(0x52, 0x61, 0x72, 0x21)) }
        val rarList = ArchiveEngine.listEntries(fakeRar)
        assertTrue(rarList.isFailure)
        assertTrue(rarList.exceptionOrNull()?.message?.contains("RAR", ignoreCase = true) == true)

        val rarCompress = ArchiveEngine.compress(listOf(evilZip), File(sandbox, "out.rar"), ArchiveFormat.RAR)
        assertTrue(rarCompress.isFailure)
    }

    private fun sha256Of(text: String): String {
        val f = tempFolder.newFile()
        f.writeText(text, Charsets.UTF_8)
        return ChecksumEngine.sha256(f)
    }

    private fun md5Of(text: String): String {
        val f = tempFolder.newFile()
        f.writeText(text, Charsets.UTF_8)
        return ChecksumEngine.md5(f)
    }
}
