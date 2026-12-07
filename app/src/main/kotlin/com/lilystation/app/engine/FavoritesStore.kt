package com.lilystation.app.engine

import android.content.Context
import androidx.compose.runtime.Immutable
import com.lilystation.core.model.DynamicStorageClassifier
import com.lilystation.core.model.FileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Locale

enum class FavoriteSession(val label: String) {
    MEDIA("Media"),
    NON_MEDIA("Non-Media"),
    ALL("All"),
}

@Immutable
data class FavoriteItem(
    val path: String,
    val name: String,
    val isMedia: Boolean,
    val addedAtMs: Long,
    val lastModifiedMs: Long,
    val sizeBytes: Long,
)

/**
 * Atomic, thread-safe Favorites persistence and reactive [StateFlow] store.
 * Classifies images/videos as `isMedia = true` and all other file types as `isMedia = false`,
 * always sorted strictly Newest -> Oldest (`addedAtMs` desc, tie-break `lastModifiedMs` desc).
 */
object FavoritesStore {
    private const val STORE_FILENAME = "favorites.tsv"
    private val mutex = Mutex()
    private val _favorites = MutableStateFlow<List<FavoriteItem>>(emptyList())
    val favorites: StateFlow<List<FavoriteItem>> = _favorites.asStateFlow()

    @Volatile
    private var defaultStoreFile: File? = null

    private val newestFirstComparator = compareByDescending<FavoriteItem> { it.addedAtMs }
        .thenByDescending { it.lastModifiedMs }
        .thenBy { it.name.lowercase(Locale.ROOT) }

    fun isMediaFile(fileName: String): Boolean {
        val cat = DynamicStorageClassifier.detectCategory(fileName)
        return cat == FileCategory.IMAGES || cat == FileCategory.VIDEOS
    }

    suspend fun init(context: Context) {
        val target = File(context.applicationContext.filesDir, STORE_FILENAME)
        defaultStoreFile = target
        load(target)
    }

    suspend fun load(storeFile: File): List<FavoriteItem> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val loaded = readStore(storeFile).sortedWith(newestFirstComparator)
            _favorites.value = loaded
            loaded
        }
    }

    fun isFavorite(path: String): Boolean = _favorites.value.any { it.path == path }

    fun filterSession(
        session: FavoriteSession,
        items: List<FavoriteItem> = _favorites.value,
    ): List<FavoriteItem> = when (session) {
        FavoriteSession.MEDIA -> items.filter { it.isMedia }
        FavoriteSession.NON_MEDIA -> items.filter { !it.isMedia }
        FavoriteSession.ALL -> items
    }.sortedWith(newestFirstComparator)

    suspend fun toggle(
        file: File,
        nowMs: Long = System.currentTimeMillis(),
        storeFile: File? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val targetStore = resolveStoreFile(storeFile)
            val current = readOrCurrentLocked(targetStore)
            val existingIdx = current.indexOfFirst { it.path == file.absolutePath }
            val added: Boolean
            val next = if (existingIdx >= 0) {
                added = false
                current.filterNot { it.path == file.absolutePath }
            } else {
                added = true
                val item = FavoriteItem(
                    path = file.absolutePath,
                    name = file.name.ifBlank { file.absolutePath },
                    isMedia = isMediaFile(file.name),
                    addedAtMs = nowMs,
                    lastModifiedMs = runCatching { file.lastModified() }.getOrDefault(0L),
                    sizeBytes = runCatching { file.length().coerceAtLeast(0L) }.getOrDefault(0L),
                )
                (current + item).sortedWith(newestFirstComparator)
            }
            if (targetStore != null) {
                writeStoreAtomic(targetStore, next)
            }
            _favorites.value = next
            added
        }
    }

    suspend fun add(
        file: File,
        nowMs: Long = System.currentTimeMillis(),
        storeFile: File? = null,
    ): FavoriteItem = withContext(Dispatchers.IO) {
        mutex.withLock {
            val targetStore = resolveStoreFile(storeFile)
            val current = readOrCurrentLocked(targetStore)
            val item = FavoriteItem(
                path = file.absolutePath,
                name = file.name.ifBlank { file.absolutePath },
                isMedia = isMediaFile(file.name),
                addedAtMs = nowMs,
                lastModifiedMs = runCatching { file.lastModified() }.getOrDefault(0L),
                sizeBytes = runCatching { file.length().coerceAtLeast(0L) }.getOrDefault(0L),
            )
            val next = (current.filterNot { it.path == file.absolutePath } + item)
                .sortedWith(newestFirstComparator)
            if (targetStore != null) {
                writeStoreAtomic(targetStore, next)
            }
            _favorites.value = next
            item
        }
    }

    suspend fun remove(path: String, storeFile: File? = null): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val targetStore = resolveStoreFile(storeFile)
            val current = readOrCurrentLocked(targetStore)
            val next = current.filterNot { it.path == path }
            if (next.size == current.size) return@withLock false
            if (targetStore != null) {
                writeStoreAtomic(targetStore, next)
            }
            _favorites.value = next
            true
        }
    }

    suspend fun removeAll(paths: Collection<String>, storeFile: File? = null): Int = withContext(Dispatchers.IO) {
        if (paths.isEmpty()) return@withContext 0
        val pathSet = paths.toSet()
        mutex.withLock {
            val targetStore = resolveStoreFile(storeFile)
            val current = readOrCurrentLocked(targetStore)
            val next = current.filterNot { it.path in pathSet }
            val removed = current.size - next.size
            if (removed > 0) {
                if (targetStore != null) {
                    writeStoreAtomic(targetStore, next)
                }
                _favorites.value = next
            }
            removed
        }
    }

    suspend fun renamePath(
        oldPath: String,
        newFile: File,
        storeFile: File? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock {
            val targetStore = resolveStoreFile(storeFile)
            val current = readOrCurrentLocked(targetStore)
            var updated = false
            val next = current.map { item ->
                if (item.path == oldPath) {
                    updated = true
                    item.copy(
                        path = newFile.absolutePath,
                        name = newFile.name.ifBlank { newFile.absolutePath },
                        isMedia = isMediaFile(newFile.name),
                        lastModifiedMs = runCatching { newFile.lastModified() }.getOrDefault(item.lastModifiedMs),
                        sizeBytes = runCatching { newFile.length().coerceAtLeast(0L) }.getOrDefault(item.sizeBytes),
                    )
                } else {
                    item
                }
            }.sortedWith(newestFirstComparator)
            if (updated) {
                if (targetStore != null) {
                    writeStoreAtomic(targetStore, next)
                }
                _favorites.value = next
            }
            updated
        }
    }

    fun clearInMemoryForTest() {
        _favorites.value = emptyList()
    }

    private fun resolveStoreFile(override: File?): File? = override ?: defaultStoreFile

    private fun readOrCurrentLocked(storeFile: File?): List<FavoriteItem> {
        val existing = _favorites.value
        if (existing.isNotEmpty() || storeFile == null || !storeFile.isFile) {
            return existing
        }
        return readStore(storeFile)
    }

    private fun readStore(storeFile: File): List<FavoriteItem> {
        if (!storeFile.isFile) return emptyList()
        return runCatching {
            storeFile.readLines(StandardCharsets.UTF_8).mapNotNull { line ->
                if (line.isBlank()) return@mapNotNull null
                val cols = line.split('\t')
                if (cols.size < 6) return@mapNotNull null
                val path = decodeB64(cols[0])
                val name = decodeB64(cols[1])
                if (path.isBlank()) return@mapNotNull null
                FavoriteItem(
                    path = path,
                    name = name.ifBlank { File(path).name },
                    isMedia = cols[2] == "1",
                    addedAtMs = cols[3].toLongOrNull() ?: 0L,
                    lastModifiedMs = cols[4].toLongOrNull() ?: 0L,
                    sizeBytes = cols[5].toLongOrNull() ?: 0L,
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeStoreAtomic(storeFile: File, items: List<FavoriteItem>) {
        storeFile.parentFile?.mkdirs()
        val tmpFile = File(storeFile.parentFile, "${storeFile.name}.tmp")
        val payload = items.joinToString("\n") { item ->
            listOf(
                encodeB64(item.path),
                encodeB64(item.name),
                if (item.isMedia) "1" else "0",
                item.addedAtMs.toString(),
                item.lastModifiedMs.toString(),
                item.sizeBytes.toString(),
            ).joinToString("\t")
        }
        FileOutputStream(tmpFile).use { fos ->
            fos.write(payload.toByteArray(StandardCharsets.UTF_8))
            fos.flush()
            runCatching { fos.fd.sync() }
        }
        if (!tmpFile.renameTo(storeFile)) {
            tmpFile.copyTo(storeFile, overwrite = true)
            tmpFile.delete()
        }
    }

    private fun encodeB64(text: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray(StandardCharsets.UTF_8))

    private fun decodeB64(encoded: String): String =
        String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8)
}
