package com.lilystation.app.engine

import com.lilystation.core.model.DiscoveredFile
import com.lilystation.core.model.DynamicStorageClassifier
import com.lilystation.core.model.FileCategory
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

enum class FileSortOrder {
    NAME_ASC,
    NAME_DESC,
    SIZE_DESC,
    SIZE_ASC,
    DATE_DESC,
    DATE_ASC,
    TYPE_ASC,
}

data class BrowserEntry(
    val file: File,
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val category: FileCategory,
    val itemCount: Int? = null,
    val isHidden: Boolean = false,
)

/**
 * Local file-management operations for the Explorer UI and Cleaner/Duplicate tools.
 */
object FileOpsEngine {

    fun listDirectory(
        dir: File,
        showHidden: Boolean = false,
        sortOrder: FileSortOrder = FileSortOrder.NAME_ASC,
        query: String = "",
    ): List<BrowserEntry> {
        if (!dir.exists() || !dir.isDirectory) return emptyList()
        val children = dir.listFiles() ?: return emptyList()
        val trimmedQuery = query.trim()

        return children
            .asSequence()
            .mapNotNull { child ->
                val name = child.name
                val hidden = name.startsWith(".") || child.isHidden
                if (!showHidden && hidden) return@mapNotNull null
                if (trimmedQuery.isNotEmpty() && !name.contains(trimmedQuery, ignoreCase = true)) {
                    return@mapNotNull null
                }

                val isDir = child.isDirectory
                BrowserEntry(
                    file = child,
                    name = name,
                    path = child.absolutePath,
                    isDirectory = isDir,
                    sizeBytes = if (isDir) 0L else child.length().coerceAtLeast(0L),
                    lastModifiedMs = child.lastModified(),
                    category = if (isDir) FileCategory.OTHER else DynamicStorageClassifier.detectCategory(name),
                    itemCount = if (isDir) child.list()?.size else null,
                    isHidden = hidden,
                )
            }
            .sortedWith(entryComparator(sortOrder))
            .toList()
    }

    fun createFolder(parent: File, name: String): Result<File> = runCatching {
        val validName = validateSingleName(name)
        require(parent.exists() && parent.isDirectory) {
            "Parent directory does not exist: ${parent.absolutePath}"
        }
        val target = File(parent, validName)
        if (target.exists()) {
            throw IllegalStateException("Folder or file already exists: $validName")
        }
        if (!target.mkdir()) {
            throw IOException("Failed to create directory: ${target.absolutePath}")
        }
        target
    }

    fun rename(target: File, newName: String): Result<File> = runCatching {
        val validName = validateSingleName(newName)
        if (!target.exists()) {
            throw FileNotFoundException("Target does not exist: ${target.absolutePath}")
        }
        val parent = target.parentFile
            ?: throw IllegalStateException("Cannot rename root directory: ${target.absolutePath}")
        if (target.name == validName) {
            return@runCatching target
        }
        val dest = File(parent, validName)
        if (dest.exists() && !target.name.equals(validName, ignoreCase = true)) {
            throw IllegalStateException("Destination already exists: $validName")
        }
        if (!target.renameTo(dest)) {
            throw IOException("Failed to rename ${target.name} to $validName")
        }
        dest
    }

    /**
     * Copies [sources] into [destDir], returning the count of top-level source items copied.
     * Guards against copying a directory into itself or any of its descendants.
     */
    fun copyTo(sources: List<File>, destDir: File, overwrite: Boolean = false): Result<Int> = runCatching {
        if (sources.isEmpty()) return@runCatching 0
        require(destDir.exists() && destDir.isDirectory) {
            "Destination directory does not exist: ${destDir.absolutePath}"
        }
        val destCanonical = destDir.canonicalFile

        var copiedCount = 0
        for (source in sources) {
            if (!source.exists()) {
                throw FileNotFoundException("Source does not exist: ${source.absolutePath}")
            }
            val srcCanonical = source.canonicalFile
            if (source.isDirectory && (destCanonical == srcCanonical || isDescendant(destCanonical, srcCanonical))) {
                throw IllegalArgumentException(
                    "Cannot copy directory '${source.name}' into itself or its descendant",
                )
            }
            val target = File(destDir, source.name)
            if (srcCanonical == target.canonicalFile) {
                throw IllegalArgumentException("Source and destination are identical: ${target.absolutePath}")
            }
            copySingle(source, target, overwrite)
            copiedCount++
        }
        copiedCount
    }

    /**
     * Moves [sources] into [destDir] using a fast [File.renameTo] path when possible and
     * falling back to copy + delete across filesystems. Returns top-level item count moved.
     */
    fun moveTo(sources: List<File>, destDir: File, overwrite: Boolean = false): Result<Int> = runCatching {
        if (sources.isEmpty()) return@runCatching 0
        require(destDir.exists() && destDir.isDirectory) {
            "Destination directory does not exist: ${destDir.absolutePath}"
        }
        val destCanonical = destDir.canonicalFile

        var movedCount = 0
        for (source in sources) {
            if (!source.exists()) {
                throw FileNotFoundException("Source does not exist: ${source.absolutePath}")
            }
            val srcCanonical = source.canonicalFile
            if (source.isDirectory && (destCanonical == srcCanonical || isDescendant(destCanonical, srcCanonical))) {
                throw IllegalArgumentException(
                    "Cannot move directory '${source.name}' into itself or its descendant",
                )
            }
            val target = File(destDir, source.name)
            if (srcCanonical == target.canonicalFile) {
                movedCount++
                continue
            }
            if (target.exists() && !overwrite) {
                throw IllegalStateException("Destination already exists: ${target.absolutePath}")
            }

            if (!target.exists() && source.renameTo(target)) {
                movedCount++
                continue
            }

            // Fallback: copy then delete source only after copy succeeds
            copySingle(source, target, overwrite)
            if (!source.deleteRecursively()) {
                throw IOException("Copied '${source.name}' but failed to remove original")
            }
            movedCount++
        }
        movedCount
    }

    fun deleteAll(targets: List<File>): Result<Int> = runCatching {
        if (targets.isEmpty()) return@runCatching 0
        var deletedCount = 0
        for (target in targets) {
            if (!target.exists()) {
                throw FileNotFoundException("Target does not exist: ${target.absolutePath}")
            }
            if (!target.deleteRecursively()) {
                throw IOException("Failed to delete: ${target.absolutePath}")
            }
            deletedCount++
        }
        deletedCount
    }

    /**
     * Two-stage duplicate detector:
     * 1. Groups candidate files by exact non-zero [DiscoveredFile.sizeBytes].
     * 2. Verifies byte-identical content via SHA-256 streaming digest in [ChecksumEngine].
     */
    fun findDuplicates(files: List<DiscoveredFile>): List<List<DiscoveredFile>> {
        val sizeBuckets = files
            .asSequence()
            .filter { it.sizeBytes > 0L }
            .groupBy { it.sizeBytes }
            .values
            .filter { it.size > 1 }

        val duplicateGroups = mutableListOf<List<DiscoveredFile>>()
        for (bucket in sizeBuckets) {
            val hashBuckets = mutableMapOf<String, MutableList<DiscoveredFile>>()
            for (item in bucket) {
                val file = File(item.path)
                val hash = runCatching { ChecksumEngine.sha256(file) }.getOrNull() ?: continue
                hashBuckets.getOrPut(hash) { mutableListOf() }.add(item)
            }
            for (group in hashBuckets.values) {
                if (group.size > 1) {
                    duplicateGroups.add(group.sortedBy { it.path })
                }
            }
        }

        return duplicateGroups.sortedByDescending { group ->
            (group.size - 1).toLong() * group.first().sizeBytes
        }
    }

    private fun entryComparator(sortOrder: FileSortOrder): Comparator<BrowserEntry> {
        val secondary: Comparator<BrowserEntry> = when (sortOrder) {
            FileSortOrder.NAME_ASC -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FileSortOrder.NAME_DESC -> compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.name }
            FileSortOrder.SIZE_DESC -> compareByDescending<BrowserEntry> { it.sizeBytes }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FileSortOrder.SIZE_ASC -> compareBy<BrowserEntry> { it.sizeBytes }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FileSortOrder.DATE_DESC -> compareByDescending<BrowserEntry> { it.lastModifiedMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FileSortOrder.DATE_ASC -> compareBy<BrowserEntry> { it.lastModifiedMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FileSortOrder.TYPE_ASC -> compareBy<BrowserEntry> { it.category.label }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name.substringAfterLast('.', "") }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        return compareByDescending<BrowserEntry> { it.isDirectory }.then(secondary)
    }

    private fun validateSingleName(rawName: String): String {
        val trimmed = rawName.trim()
        require(trimmed.isNotEmpty()) { "Name cannot be empty" }
        require(trimmed != "." && trimmed != "..") { "Invalid name: $trimmed" }
        require(!trimmed.contains('/') && !trimmed.contains('\\') && !trimmed.contains('\u0000')) {
            "Name cannot contain path separators: $trimmed"
        }
        return trimmed
    }

    private fun isDescendant(candidateCanonical: File, ancestorCanonical: File): Boolean {
        var current: File? = candidateCanonical.parentFile
        while (current != null) {
            if (current == ancestorCanonical) return true
            current = current.parentFile
        }
        return false
    }

    private fun copySingle(source: File, target: File, overwrite: Boolean) {
        if (source.isFile) {
            if (target.exists() && !overwrite) {
                throw IllegalStateException("Destination already exists: ${target.absolutePath}")
            }
            if (target.isDirectory) {
                if (!overwrite || !target.deleteRecursively()) {
                    throw IllegalStateException("Cannot overwrite directory with file: ${target.absolutePath}")
                }
            }
            target.parentFile?.mkdirs()
            source.copyTo(target, overwrite = overwrite)
            return
        }

        if (target.exists() && target.isFile) {
            if (!overwrite || !target.delete()) {
                throw IllegalStateException("Cannot overwrite file with directory: ${target.absolutePath}")
            }
        }
        val ok = source.copyRecursively(
            target = target,
            overwrite = overwrite,
            onError = { _, exception -> throw exception },
        )
        if (!ok) {
            throw IOException("Failed to copy directory '${source.name}' to '${target.absolutePath}'")
        }
    }
}
