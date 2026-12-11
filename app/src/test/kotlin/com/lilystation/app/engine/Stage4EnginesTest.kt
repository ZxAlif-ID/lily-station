package com.lilystation.app.engine

import com.lilystation.app.preview.GalleryProEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

class Stage4EnginesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun fileSortOrderDateAscPlacesOldestFirst() {
        val dir = tempFolder.newFolder("sort_oldest")
        val older = File(dir, "old.txt").apply {
            writeText("old")
            setLastModified(1_000_000L)
        }
        val newer = File(dir, "new.txt").apply {
            writeText("new")
            setLastModified(5_000_000L)
        }

        val oldestSorted = FileOpsEngine.listDirectory(dir, sortOrder = FileSortOrder.DATE_ASC)
        assertEquals(listOf(older.name, newer.name), oldestSorted.map { it.name })

        val newestSorted = FileOpsEngine.listDirectory(dir, sortOrder = FileSortOrder.DATE_DESC)
        assertEquals(listOf(newer.name, older.name), newestSorted.map { it.name })
    }

    @Test
    fun trashEngineMovesRestoresAndPurgesExpired() {
        val trashDir = tempFolder.newFolder(".lily_trash")
        val workDir = tempFolder.newFolder("work")
        val target = File(workDir, "photo.jpg").apply { writeText("img-bytes") }

        val moveCount = TrashEngine.moveToTrash(listOf(target), trashDir = trashDir, nowMs = 10_000L).getOrThrow()
        assertEquals(1, moveCount)
        assertFalse(target.exists())
        assertTrue(File(trashDir, ".nomedia").exists())

        val listed = TrashEngine.listTrash(trashDir)
        assertEquals(1, listed.size)
        assertEquals("photo.jpg", listed.first().originalName)

        val restored = TrashEngine.restore(listed, trashDir = trashDir).getOrThrow()
        assertEquals(1, restored)
        assertTrue(target.exists())
        assertTrue(TrashEngine.listTrash(trashDir).isEmpty())

        // Purge expired > 30 days
        val oldItem = File(workDir, "stale.log").apply { writeText("stale") }
        TrashEngine.moveToTrash(listOf(oldItem), trashDir = trashDir, nowMs = 1_000L).getOrThrow()
        val thirtyOneDaysMs = 31L * 24L * 60L * 60L * 1000L
        val purged = TrashEngine.purgeExpired(maxAgeDays = 30, nowMs = 1_000L + thirtyOneDaysMs, trashDir = trashDir)
        assertEquals(1, purged)
        assertTrue(TrashEngine.listTrash(trashDir).isEmpty())
    }

    @Test
    fun batchRenameEnginePreviewsAndExecutesTwoPassSafely() {
        val dir = tempFolder.newFolder("rename_batch")
        val a = File(dir, "img_a.jpg").apply { writeText("A") }
        val b = File(dir, "img_b.jpg").apply { writeText("B") }

        val rule = BatchRenameRule(
            prefix = "lily_",
            findText = "img_",
            replaceText = "",
            caseMode = BatchRenameCaseMode.UPPER,
            useSequence = true,
            startNumber = 1,
            padDigits = 2,
        )
        val plan = BatchRenameEngine.preview(listOf(a, b), rule)
        assertEquals(listOf("lily_A_01.jpg", "lily_B_02.jpg"), plan.map { it.second })

        val count = BatchRenameEngine.execute(plan).getOrThrow()
        assertEquals(2, count)
        assertTrue(File(dir, "lily_A_01.jpg").exists())
        assertTrue(File(dir, "lily_B_02.jpg").exists())
    }

    @Test
    fun similarPhotoEngineDetectsGradientHashDistance() {
        val gradient = IntArray(72) { idx -> (idx % 9) * 25 }
        val hashA = SimilarPhotoEngine.computeDHash64(gradient)
        val slightShift = gradient.copyOf().apply { this[0] = this[0] + 1 }
        val hashB = SimilarPhotoEngine.computeDHash64(slightShift)
        val inverted = IntArray(72) { idx -> 255 - (idx % 9) * 25 }
        val hashC = SimilarPhotoEngine.computeDHash64(inverted)

        assertEquals(0, SimilarPhotoEngine.hammingDistance(hashA, hashB))
        assertTrue(SimilarPhotoEngine.hammingDistance(hashA, hashC) >= 32)
    }

    @Test
    fun trashEngineWritesManifestAtomicallyAndResolvesRestoreCollision() {
        val trashDir = tempFolder.newFolder(".lily_trash_atomic")
        val workDir = tempFolder.newFolder("work_atomic")
        val target = File(workDir, "clip.mp4").apply { writeText("original") }

        TrashEngine.moveToTrash(listOf(target), trashDir = trashDir, nowMs = 50_000L).getOrThrow()
        assertFalse(File(trashDir, "manifest.tsv.tmp").exists())
        assertTrue(File(trashDir, "manifest.tsv").isFile)

        // Create a conflicting file at the original location before restoring
        val blocker = File(workDir, "clip.mp4").apply { writeText("replacement") }
        val entries = TrashEngine.listTrash(trashDir)
        assertEquals(1, entries.size)
        val restoredCount = TrashEngine.restore(entries, trashDir = trashDir).getOrThrow()
        assertEquals(1, restoredCount)
        assertEquals("replacement", blocker.readText())
        val restoredCopy = File(workDir, "clip_restored_1.mp4")
        assertTrue(restoredCopy.isFile)
        assertEquals("original", restoredCopy.readText())
    }

    @Test
    fun galleryProEngineGuardsSmallVideoFrameBitmapRecycling() {
        assertEquals(320 to 240, GalleryProEngine.computeVideoPreviewSize(320, 240))
        assertEquals(360 to 202, GalleryProEngine.computeVideoPreviewSize(1920, 1080))

        val sameBitmapRef = Any()
        val scaledBitmapRef = Any()
        assertFalse(GalleryProEngine.shouldRecycleSourceBitmap(sameBitmapRef, sameBitmapRef))
        assertTrue(GalleryProEngine.shouldRecycleSourceBitmap(sameBitmapRef, scaledBitmapRef))
    }

    @Test
    fun apkExtractorCopiesStandaloneApkAndResolvesCollision() {
        val srcDir = tempFolder.newFolder("apk_src_single")
        val outDir = tempFolder.newFolder("apk_out_single")
        val payload = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x01, 0x02, 0x03, 0x04)
        val baseApk = File(srcDir, "base.apk").apply { writeBytes(payload) }

        val first = ApkExtractorEngine.extractAppFiles(baseApk, emptyList(), outDir, "Sample_v1.0")
        val second = ApkExtractorEngine.extractAppFiles(baseApk, emptyList(), outDir, "Sample_v1.0")

        assertEquals("Sample_v1.0.apk", first.name)
        assertEquals("Sample_v1.0_1.apk", second.name)
        assertEquals(payload.toList(), first.readBytes().toList())
        assertEquals(payload.toList(), second.readBytes().toList())
        assertTrue(outDir.listFiles().orEmpty().none { it.name.endsWith(".tmp") })
    }

    @Test
    fun apkExtractorBundlesSplitApksAsStoredApksArchive() {
        val srcDir = tempFolder.newFolder("apk_src_split")
        val outDir = tempFolder.newFolder("apk_out_split")
        val baseBytes = "BASE_APK_BYTES".toByteArray() + ByteArray(256) { (it % 251).toByte() }
        val abiBytes = "ABI_SPLIT_BYTES".toByteArray() + ByteArray(512) { ((it * 7) % 251).toByte() }
        val densityBytes = "DENSITY_SPLIT_BYTES".toByteArray() + ByteArray(128) { ((it * 13) % 251).toByte() }

        val baseApk = File(srcDir, "base.apk").apply { writeBytes(baseBytes) }
        val abiSplit = File(srcDir, "split_config.arm64_v8a.apk").apply { writeBytes(abiBytes) }
        val densitySplit = File(srcDir, "split_config.xxhdpi.apk").apply { writeBytes(densityBytes) }

        val bundle = ApkExtractorEngine.extractAppFiles(
            baseApk = baseApk,
            splitApks = listOf(abiSplit, densitySplit),
            outDir = outDir,
            baseFileName = "BRImo_v2.102.0",
        )

        assertEquals("BRImo_v2.102.0.apks", bundle.name)
        assertTrue(bundle.isFile)
        assertTrue(outDir.listFiles().orEmpty().none { it.name.endsWith(".tmp") })

        ZipFile(bundle).use { zip ->
            val entries = zip.entries().toList()
            assertEquals(
                listOf("base.apk", "split_config.arm64_v8a.apk", "split_config.xxhdpi.apk"),
                entries.map { it.name },
            )
            entries.forEach { entry ->
                assertEquals(ZipEntry.STORED, entry.method)
            }
            assertEquals(baseBytes.toList(), zip.getInputStream(zip.getEntry("base.apk")).readBytes().toList())
            assertEquals(abiBytes.toList(), zip.getInputStream(zip.getEntry("split_config.arm64_v8a.apk")).readBytes().toList())
            assertEquals(densityBytes.toList(), zip.getInputStream(zip.getEntry("split_config.xxhdpi.apk")).readBytes().toList())
        }
    }

    @Test
    fun apkExtractorWritesSaiV2MetadataInfoJsonAndIconWhenMetadataProvided() {
        val srcDir = tempFolder.newFolder("apk_src_meta")
        val outDir = tempFolder.newFolder("apk_out_meta")
        val baseApk = File(srcDir, "base.apk").apply { writeBytes(ByteArray(64) { 0x11 }) }
        val abiSplit = File(srcDir, "split_config.arm64_v8a.apk").apply { writeBytes(ByteArray(48) { 0x22 }) }
        val pngStub = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

        val meta = ApkBundleMetadata(
            packageName = "com.example.demo",
            appName = "Demo \"App\"",
            versionName = "2.4.1",
            versionCode = 42L,
            minSdk = 26,
            targetSdk = 35,
            iconPngBytes = pngStub,
            exportedAtMs = 1_700_000_000_000L,
        )

        val bundle = ApkExtractorEngine.extractAppFiles(
            baseApk = baseApk,
            splitApks = listOf(abiSplit),
            outDir = outDir,
            baseFileName = "Demo_v2.4.1",
            metadata = meta,
        )

        ZipFile(bundle).use { zip ->
            val names = zip.entries().toList().map { it.name }
            assertEquals(
                listOf("base.apk", "split_config.arm64_v8a.apk", "meta.sai_v2.json", "info.json", "icon.png"),
                names,
            )
            zip.entries().toList().forEach { entry ->
                assertEquals(ZipEntry.STORED, entry.method)
            }
            val saiJson = String(zip.getInputStream(zip.getEntry("meta.sai_v2.json")).readBytes(), StandardCharsets.UTF_8)
            assertTrue(saiJson.contains("\"meta_version\":2"))
            assertTrue(saiJson.contains("\"package\":\"com.example.demo\""))
            assertTrue(saiJson.contains("\"label\":\"Demo \\\"App\\\"\""))
            assertTrue(saiJson.contains("\"version_code\":42"))
            assertTrue(saiJson.contains("\"split_apk\":true"))

            val infoJson = String(zip.getInputStream(zip.getEntry("info.json")).readBytes(), StandardCharsets.UTF_8)
            assertTrue(infoJson.contains("\"package_name\":\"com.example.demo\""))
            assertTrue(infoJson.contains("\"min_sdk_version\":26"))
            assertEquals(pngStub.toList(), zip.getInputStream(zip.getEntry("icon.png")).readBytes().toList())
        }
    }

    @Test
    fun splitApkInstallerExtractsAndSortsBundleFormatsSafely() {
        val workRoot = tempFolder.newFolder("split_bundles")

        // 1. .apkm layout with splits/ subfolder + reverse entry order
        val apkmFile = File(workRoot, "Sample.apkm")
        ZipOutputStream(FileOutputStream(apkmFile)).use { zos ->
            zos.putNextEntry(ZipEntry("splits/split_config.xxhdpi.apk"))
            zos.write("DENSITY".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("splits/split_config.arm64_v8a.apk"))
            zos.write("ARM64".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("splits/base-master.apk"))
            zos.write("BASE_MASTER".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("info.json"))
            zos.write("""{"app_name":"Sample App","package_name":"org.sample.apkm","version_name":"3.1.0","version_code":310,"min_sdk_version":24}""".toByteArray())
            zos.closeEntry()
        }

        val apkmOut = File(workRoot, "extract_apkm")
        val apkmBundle = SplitApkInstallerEngine.extractApksFromBundle(apkmFile, apkmOut)
        assertEquals(
            listOf("base-master.apk", "split_config.arm64_v8a.apk", "split_config.xxhdpi.apk"),
            apkmBundle.apkFiles.map { it.name },
        )
        assertEquals("Sample App", apkmBundle.metadata?.appName)
        assertEquals("org.sample.apkm", apkmBundle.metadata?.packageName)
        assertEquals(310L, apkmBundle.metadata?.versionCode)

        // 2. .apk+ layout (File Manager + format)
        val apkPlusFile = File(workRoot, "App.apk+")
        ZipOutputStream(FileOutputStream(apkPlusFile)).use { zos ->
            zos.putNextEntry(ZipEntry("split_config.en.apk"))
            zos.write("EN".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("base.apk"))
            zos.write("BASE".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("apk+.json"))
            zos.write("""{"app_name":"Plus App","package_name":"org.sample.plus","version_name":"1.2","version_code":12,"min_sdk_version":29}""".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("icon.png"))
            zos.write(byteArrayOf(1, 2, 3, 4))
            zos.closeEntry()
        }

        val apkPlusOut = File(workRoot, "extract_apkplus")
        val apkPlusBundle = SplitApkInstallerEngine.extractApksFromBundle(apkPlusFile, apkPlusOut)
        assertEquals(listOf("base.apk", "split_config.en.apk"), apkPlusBundle.apkFiles.map { it.name })
        assertEquals("Plus App", apkPlusBundle.metadata?.appName)
        assertEquals(listOf<Byte>(1, 2, 3, 4), apkPlusBundle.iconBytes?.toList())
    }

    @Test
    fun splitApkInstallerBlocksZipSlipTraversal() {
        val dir = tempFolder.newFolder("zip_slip_bundle")
        val evilBundle = File(dir, "evil.apks")
        ZipOutputStream(FileOutputStream(evilBundle)).use { zos ->
            zos.putNextEntry(ZipEntry("../../escaped.apk"))
            zos.write("BAD".toByteArray())
            zos.closeEntry()
        }

        var blocked = false
        try {
            SplitApkInstallerEngine.extractApksFromBundle(evilBundle, File(dir, "out"))
        } catch (_: SecurityException) {
            blocked = true
        }
        assertTrue("Expected Zip-Slip traversal to throw SecurityException", blocked)
        assertFalse(File(dir.parentFile, "escaped.apk").exists())
    }

    @Test
    fun splitApkInstallerRecognizesSupportedExtensionsAndParsesMetadata() {
        assertTrue(SplitApkInstallerEngine.isSupportedInstallerFile(File("app.apk")))
        assertTrue(SplitApkInstallerEngine.isSupportedInstallerFile(File("app.APKS")))
        assertTrue(SplitApkInstallerEngine.isSupportedInstallerFile(File("app.apk+")))
        assertTrue(SplitApkInstallerEngine.isSupportedInstallerFile(File("app.xapk")))
        assertTrue(SplitApkInstallerEngine.isSupportedInstallerFile(File("app.apkm")))
        assertFalse(SplitApkInstallerEngine.isSupportedInstallerFile(File("archive.zip")))
        assertFalse(SplitApkInstallerEngine.isSplitBundleFile(File("app.apk")))
        assertTrue(SplitApkInstallerEngine.isSplitBundleFile(File("app.apks")))

        val parsed = SplitApkInstallerEngine.parseBundleMetadataJson(
            """{"meta_version":2,"package":"com.demo.app","label":"Demo","version_code":99,"version_name":"9.9","min_sdk":26,"target_sdk":35}""",
        )
        assertEquals("com.demo.app", parsed?.packageName)
        assertEquals("Demo", parsed?.appName)
        assertEquals("9.9", parsed?.versionName)
        assertEquals(99L, parsed?.versionCode)
        assertEquals(26, parsed?.minSdk)
        assertEquals(35, parsed?.targetSdk)
    }
}
