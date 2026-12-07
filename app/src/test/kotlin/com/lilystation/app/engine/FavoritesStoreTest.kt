package com.lilystation.app.engine

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class FavoritesStoreTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Before
    fun resetStore() {
        FavoritesStore.clearInMemoryForTest()
    }

    @Test
    fun classifiesMediaVsNonMediaAccurately() {
        assertTrue(FavoritesStore.isMediaFile("photo.jpg"))
        assertTrue(FavoritesStore.isMediaFile("portrait.HEIC"))
        assertTrue(FavoritesStore.isMediaFile("clip.mp4"))
        assertTrue(FavoritesStore.isMediaFile("movie.mkv"))

        assertFalse(FavoritesStore.isMediaFile("song.flac"))
        assertFalse(FavoritesStore.isMediaFile("report.pdf"))
        assertFalse(FavoritesStore.isMediaFile("notes.md"))
        assertFalse(FavoritesStore.isMediaFile("backup.tar.zst"))
        assertFalse(FavoritesStore.isMediaFile("installer.apk"))
        assertFalse(FavoritesStore.isMediaFile("archive.bin"))
    }

    @Test
    fun sortsNewestFirstWithLastModifiedTieBreakerAndIsolatesSessions() = runBlocking {
        val dir = tempFolder.newFolder("fav_files")
        val storeFile = File(tempFolder.root, "favorites.tsv")

        val oldPhoto = File(dir, "old.jpg").apply {
            writeText("img1")
            setLastModified(1_000L)
        }
        val tieOlderAudio = File(dir, "track_old.mp3").apply {
            writeText("aud1")
            setLastModified(2_000L)
        }
        val tieNewerDoc = File(dir, "doc_new.pdf").apply {
            writeText("doc1")
            setLastModified(9_000L)
        }
        val newestVideo = File(dir, "newest.mp4").apply {
            writeText("vid1")
            setLastModified(3_000L)
        }

        FavoritesStore.add(oldPhoto, nowMs = 100L, storeFile = storeFile)
        FavoritesStore.add(tieOlderAudio, nowMs = 200L, storeFile = storeFile)
        FavoritesStore.add(tieNewerDoc, nowMs = 200L, storeFile = storeFile)
        FavoritesStore.add(newestVideo, nowMs = 300L, storeFile = storeFile)

        val allSession = FavoritesStore.filterSession(FavoriteSession.ALL)
        assertEquals(
            listOf("newest.mp4", "doc_new.pdf", "track_old.mp3", "old.jpg"),
            allSession.map { it.name },
        )

        val mediaSession = FavoritesStore.filterSession(FavoriteSession.MEDIA)
        assertEquals(listOf("newest.mp4", "old.jpg"), mediaSession.map { it.name })
        assertTrue(mediaSession.all { it.isMedia })

        val nonMediaSession = FavoritesStore.filterSession(FavoriteSession.NON_MEDIA)
        assertEquals(listOf("doc_new.pdf", "track_old.mp3"), nonMediaSession.map { it.name })
        assertTrue(nonMediaSession.none { it.isMedia })
    }

    @Test
    fun persistsAtomicallyAcrossReloadsAndSupportsToggleAndRename() = runBlocking {
        val dir = tempFolder.newFolder("fav_persist")
        val storeFile = File(tempFolder.root, "favorites_persist.tsv")

        val doc = File(dir, "notes.txt").apply {
            writeText("hello")
            setLastModified(4_000L)
        }
        val photo = File(dir, "cover.png").apply {
            writeText("png")
            setLastModified(5_000L)
        }

        assertTrue(FavoritesStore.toggle(doc, nowMs = 1_000L, storeFile = storeFile))
        assertTrue(FavoritesStore.toggle(photo, nowMs = 2_000L, storeFile = storeFile))
        assertFalse(File(tempFolder.root, "favorites_persist.tsv.tmp").exists())

        FavoritesStore.clearInMemoryForTest()
        val reloaded = FavoritesStore.load(storeFile)
        assertEquals(listOf("cover.png", "notes.txt"), reloaded.map { it.name })

        val renamedDoc = File(dir, "notes_renamed.md").apply { writeText("hello") }
        assertTrue(FavoritesStore.renamePath(doc.absolutePath, renamedDoc, storeFile = storeFile))
        assertFalse(FavoritesStore.isFavorite(doc.absolutePath))
        assertTrue(FavoritesStore.isFavorite(renamedDoc.absolutePath))

        assertFalse(FavoritesStore.toggle(photo, nowMs = 3_000L, storeFile = storeFile))
        assertEquals(listOf("notes_renamed.md"), FavoritesStore.favorites.value.map { it.name })
    }
}
