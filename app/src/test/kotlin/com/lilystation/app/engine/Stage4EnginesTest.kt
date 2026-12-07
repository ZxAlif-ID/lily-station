package com.lilystation.app.engine

import com.lilystation.app.preview.GalleryProEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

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
}
