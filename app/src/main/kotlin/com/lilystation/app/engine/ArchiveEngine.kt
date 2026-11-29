package com.lilystation.app.engine

import com.lilystation.core.model.ArchiveFormat
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import com.github.luben.zstd.ZstdInputStream
import com.github.luben.zstd.ZstdOutputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

data class ArchiveEntryInfo(
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
)

/**
 * Multi-format archive inspection, extraction (with Zip-Slip protection), and compression engine.
 */
object ArchiveEngine {

    private const val BUFFER_SIZE_BYTES = 64 * 1024

    private enum class DetectedArchiveKind {
        ZIP,
        SEVEN_Z,
        TAR_ZST,
        TAR_XZ,
        TAR_GZ,
        TAR_BZ2,
        TAR,
        RAR,
    }

    private data class ArchiveSourceItem(
        val file: File,
        val entryPath: String,
        val isDirectory: Boolean,
    )

    fun listEntries(
        archiveFile: File,
        password: String? = null,
    ): Result<List<ArchiveEntryInfo>> = runCatching {
        requireExistingFile(archiveFile)
        when (detectArchiveKind(archiveFile)) {
            DetectedArchiveKind.ZIP -> listZip(archiveFile, password)
            DetectedArchiveKind.SEVEN_Z -> listSevenZ(archiveFile, password)
            DetectedArchiveKind.TAR -> openTarStream(archiveFile, null).use(::listTar)
            DetectedArchiveKind.TAR_ZST -> openTarStream(archiveFile, ::ZstdInputStream).use(::listTar)
            DetectedArchiveKind.TAR_XZ -> openTarStream(archiveFile, ::XZCompressorInputStream).use(::listTar)
            DetectedArchiveKind.TAR_GZ -> openTarStream(archiveFile, ::GzipCompressorInputStream).use(::listTar)
            DetectedArchiveKind.TAR_BZ2 -> openTarStream(archiveFile, ::BZip2CompressorInputStream).use(::listTar)
            DetectedArchiveKind.RAR -> throw UnsupportedOperationException(
                "RAR archives are not supported for listing or extraction (proprietary format)",
            )
        }
    }

    fun extractArchive(
        archiveFile: File,
        destDir: File,
        password: String? = null,
        onProgress: (Int, String) -> Unit = { _, _ -> },
    ): Result<Int> = runCatching {
        requireExistingFile(archiveFile)
        if (!destDir.exists() && !destDir.mkdirs()) {
            throw IOException("Failed to create destination directory: ${destDir.absolutePath}")
        }
        require(destDir.isDirectory) {
            "Extraction destination is not a directory: ${destDir.absolutePath}"
        }

        when (detectArchiveKind(archiveFile)) {
            DetectedArchiveKind.ZIP -> extractZip(archiveFile, destDir, password, onProgress)
            DetectedArchiveKind.SEVEN_Z -> extractSevenZ(archiveFile, destDir, password, onProgress)
            DetectedArchiveKind.TAR -> openTarStream(archiveFile, null).use {
                extractTar(it, destDir, onProgress)
            }
            DetectedArchiveKind.TAR_ZST -> openTarStream(archiveFile, ::ZstdInputStream).use {
                extractTar(it, destDir, onProgress)
            }
            DetectedArchiveKind.TAR_XZ -> openTarStream(archiveFile, ::XZCompressorInputStream).use {
                extractTar(it, destDir, onProgress)
            }
            DetectedArchiveKind.TAR_GZ -> openTarStream(archiveFile, ::GzipCompressorInputStream).use {
                extractTar(it, destDir, onProgress)
            }
            DetectedArchiveKind.TAR_BZ2 -> openTarStream(archiveFile, ::BZip2CompressorInputStream).use {
                extractTar(it, destDir, onProgress)
            }
            DetectedArchiveKind.RAR -> throw UnsupportedOperationException(
                "RAR archives are not supported for extraction (proprietary format)",
            )
        }
    }

    fun compress(
        sources: List<File>,
        outputArchive: File,
        format: ArchiveFormat,
        password: String? = null,
        onProgress: (Int, String) -> Unit = { _, _ -> },
    ): Result<File> = runCatching {
        if (format == ArchiveFormat.RAR) {
            throw UnsupportedOperationException(
                "RAR compression is not supported (proprietary format)",
            )
        }
        require(sources.isNotEmpty()) { "No sources provided for compression" }

        val outputCanonical = outputArchive.canonicalFile
        for (src in sources) {
            if (!src.exists()) {
                throw FileNotFoundException("Source does not exist: ${src.absolutePath}")
            }
            if (src.isDirectory) {
                val srcCanonical = src.canonicalFile
                if (isDescendant(outputCanonical, srcCanonical)) {
                    throw IllegalArgumentException(
                        "Output archive cannot reside inside source directory '${src.name}'",
                    )
                }
            }
        }

        val items = collectSourceItems(sources)
        require(items.isNotEmpty()) { "No entries found to archive" }

        outputArchive.parentFile?.mkdirs()
        if (outputArchive.exists() && !outputArchive.delete()) {
            throw IOException("Cannot overwrite existing archive: ${outputArchive.absolutePath}")
        }

        try {
            when (format) {
                ArchiveFormat.ZIP -> compressZip(items, outputArchive, password, onProgress)
                ArchiveFormat.SEVEN_Z -> compressSevenZ(items, outputArchive, onProgress)
                ArchiveFormat.TAR_ZST -> compressTar(items, outputArchive, ::ZstdOutputStream, onProgress)
                ArchiveFormat.TAR_XZ -> compressTar(items, outputArchive, ::XZCompressorOutputStream, onProgress)
                ArchiveFormat.RAR -> error("Unreachable")
            }
            outputArchive
        } catch (t: Throwable) {
            outputArchive.delete()
            throw t
        }
    }

    private fun requireExistingFile(file: File) {
        if (!file.exists() || !file.isFile) {
            throw FileNotFoundException("Archive file does not exist: ${file.absolutePath}")
        }
    }

    private fun detectArchiveKind(file: File): DetectedArchiveKind {
        val lower = file.name.lowercase()
        return when {
            lower.endsWith(".tar.zst") || lower.endsWith(".tzst") -> DetectedArchiveKind.TAR_ZST
            lower.endsWith(".tar.xz") || lower.endsWith(".txz") -> DetectedArchiveKind.TAR_XZ
            lower.endsWith(".tar.gz") || lower.endsWith(".tgz") -> DetectedArchiveKind.TAR_GZ
            lower.endsWith(".tar.bz2") || lower.endsWith(".tbz2") || lower.endsWith(".tbz") ->
                DetectedArchiveKind.TAR_BZ2
            lower.endsWith(".tar") -> DetectedArchiveKind.TAR
            lower.endsWith(".zip") -> DetectedArchiveKind.ZIP
            lower.endsWith(".7z") -> DetectedArchiveKind.SEVEN_Z
            lower.endsWith(".rar") -> DetectedArchiveKind.RAR
            else -> throw UnsupportedOperationException("Unsupported archive format: ${file.name}")
        }
    }

    private fun openZipFile(archiveFile: File, password: String?): ZipFile =
        if (!password.isNullOrEmpty()) {
            ZipFile(archiveFile, password.toCharArray())
        } else {
            ZipFile(archiveFile)
        }

    private fun listZip(archiveFile: File, password: String?): List<ArchiveEntryInfo> {
        val zipFile = openZipFile(archiveFile, password)
        return zipFile.fileHeaders.map { header ->
            ArchiveEntryInfo(
                path = header.fileName.replace('\\', '/'),
                isDirectory = header.isDirectory,
                sizeBytes = header.uncompressedSize.coerceAtLeast(0L),
            )
        }
    }

    private fun extractZip(
        archiveFile: File,
        destDir: File,
        password: String?,
        onProgress: (Int, String) -> Unit,
    ): Int {
        val zipFile = openZipFile(archiveFile, password)
        val headers = zipFile.fileHeaders
        var extractedCount = 0
        for (header in headers) {
            val entryPath = header.fileName.replace('\\', '/')
            val target = resolveSafeDestFile(destDir, entryPath, header.isDirectory)
            if (header.isDirectory) {
                target.mkdirs()
            } else {
                target.parentFile?.mkdirs()
                zipFile.getInputStream(header).use { input ->
                    writeStreamToFile(input, target)
                }
            }
            extractedCount++
            onProgress(extractedCount, entryPath)
        }
        return extractedCount
    }

    private fun listSevenZ(archiveFile: File, password: String?): List<ArchiveEntryInfo> {
        val builder = SevenZFile.builder().setFile(archiveFile)
        if (!password.isNullOrEmpty()) {
            builder.setPassword(password.toCharArray())
        }
        builder.get().use { sevenZ ->
            val entries = mutableListOf<ArchiveEntryInfo>()
            var entry = sevenZ.nextEntry
            while (entry != null) {
                entries.add(
                    ArchiveEntryInfo(
                        path = entry.name.replace('\\', '/'),
                        isDirectory = entry.isDirectory,
                        sizeBytes = entry.size.coerceAtLeast(0L),
                    ),
                )
                entry = sevenZ.nextEntry
            }
            return entries
        }
    }

    private fun extractSevenZ(
        archiveFile: File,
        destDir: File,
        password: String?,
        onProgress: (Int, String) -> Unit,
    ): Int {
        val builder = SevenZFile.builder().setFile(archiveFile)
        if (!password.isNullOrEmpty()) {
            builder.setPassword(password.toCharArray())
        }
        builder.get().use { sevenZ ->
            var extractedCount = 0
            val buffer = ByteArray(BUFFER_SIZE_BYTES)
            var entry = sevenZ.nextEntry
            while (entry != null) {
                val entryPath = entry.name.replace('\\', '/')
                val target = resolveSafeDestFile(destDir, entryPath, entry.isDirectory)
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    FileOutputStream(target).use { output ->
                        while (true) {
                            val read = sevenZ.read(buffer)
                            if (read < 0) break
                            if (read > 0) output.write(buffer, 0, read)
                        }
                    }
                }
                extractedCount++
                onProgress(extractedCount, entryPath)
                entry = sevenZ.nextEntry
            }
            return extractedCount
        }
    }

    private fun openTarStream(
        archiveFile: File,
        compressorWrapper: ((InputStream) -> InputStream)?,
    ): TarArchiveInputStream {
        val buffered = BufferedInputStream(FileInputStream(archiveFile), BUFFER_SIZE_BYTES)
        val compressed = try {
            compressorWrapper?.invoke(buffered) ?: buffered
        } catch (t: Throwable) {
            buffered.close()
            throw t
        }
        return TarArchiveInputStream(compressed)
    }

    private fun listTar(tarIn: TarArchiveInputStream): List<ArchiveEntryInfo> {
        val entries = mutableListOf<ArchiveEntryInfo>()
        var entry: TarArchiveEntry? = tarIn.nextEntry
        while (entry != null) {
            entries.add(
                ArchiveEntryInfo(
                    path = entry.name.replace('\\', '/'),
                    isDirectory = entry.isDirectory,
                    sizeBytes = entry.size.coerceAtLeast(0L),
                ),
            )
            entry = tarIn.nextEntry
        }
        return entries
    }

    private fun extractTar(
        tarIn: TarArchiveInputStream,
        destDir: File,
        onProgress: (Int, String) -> Unit,
    ): Int {
        var extractedCount = 0
        var entry: TarArchiveEntry? = tarIn.nextEntry
        while (entry != null) {
            val entryPath = entry.name.replace('\\', '/')
            val target = resolveSafeDestFile(destDir, entryPath, entry.isDirectory)
            if (entry.isDirectory) {
                target.mkdirs()
            } else {
                target.parentFile?.mkdirs()
                writeStreamToFile(tarIn, target)
            }
            extractedCount++
            onProgress(extractedCount, entryPath)
            entry = tarIn.nextEntry
        }
        return extractedCount
    }

    private fun compressZip(
        items: List<ArchiveSourceItem>,
        outputArchive: File,
        password: String?,
        onProgress: (Int, String) -> Unit,
    ) {
        val hasPassword = !password.isNullOrEmpty()
        val zipFile = openZipFile(outputArchive, password)

        items.forEachIndexed { index, item ->
            if (item.isDirectory) {
                val dirParams = ZipParameters().apply {
                    fileNameInZip = if (item.entryPath.endsWith("/")) item.entryPath else "${item.entryPath}/"
                    isEncryptFiles = false
                }
                ByteArrayInputStream(ByteArray(0)).use { empty ->
                    zipFile.addStream(empty, dirParams)
                }
            } else {
                val fileParams = ZipParameters().apply {
                    fileNameInZip = item.entryPath
                    if (hasPassword) {
                        isEncryptFiles = true
                        encryptionMethod = EncryptionMethod.AES
                        aesKeyStrength = AesKeyStrength.KEY_STRENGTH_256
                    }
                }
                FileInputStream(item.file).use { input ->
                    zipFile.addStream(input, fileParams)
                }
            }
            onProgress(index + 1, item.entryPath)
        }
    }

    private fun compressSevenZ(
        items: List<ArchiveSourceItem>,
        outputArchive: File,
        onProgress: (Int, String) -> Unit,
    ) {
        SevenZOutputFile(outputArchive).use { sevenZOut ->
            val buffer = ByteArray(BUFFER_SIZE_BYTES)
            items.forEachIndexed { index, item ->
                val entryName = if (item.isDirectory && !item.entryPath.endsWith("/")) {
                    "${item.entryPath}/"
                } else {
                    item.entryPath
                }
                val entry = sevenZOut.createArchiveEntry(item.file, entryName)
                sevenZOut.putArchiveEntry(entry)
                if (!item.isDirectory) {
                    FileInputStream(item.file).use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read > 0) sevenZOut.write(buffer, 0, read)
                        }
                    }
                }
                sevenZOut.closeArchiveEntry()
                onProgress(index + 1, item.entryPath)
            }
            sevenZOut.finish()
        }
    }

    private fun compressTar(
        items: List<ArchiveSourceItem>,
        outputArchive: File,
        compressorWrapper: (OutputStream) -> OutputStream,
        onProgress: (Int, String) -> Unit,
    ) {
        val bufferedOut = BufferedOutputStream(FileOutputStream(outputArchive), BUFFER_SIZE_BYTES)
        val compressedOut = try {
            compressorWrapper(bufferedOut)
        } catch (t: Throwable) {
            bufferedOut.close()
            throw t
        }
        TarArchiveOutputStream(compressedOut).use { tarOut ->
            tarOut.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
            tarOut.setBigNumberMode(TarArchiveOutputStream.BIGNUMBER_POSIX)

            val buffer = ByteArray(BUFFER_SIZE_BYTES)
            items.forEachIndexed { index, item ->
                val entryName = if (item.isDirectory && !item.entryPath.endsWith("/")) {
                    "${item.entryPath}/"
                } else {
                    item.entryPath
                }
                val entry = TarArchiveEntry(item.file, entryName)
                if (!item.isDirectory) {
                    entry.size = item.file.length()
                }
                tarOut.putArchiveEntry(entry)
                if (!item.isDirectory) {
                    FileInputStream(item.file).use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read > 0) tarOut.write(buffer, 0, read)
                        }
                    }
                }
                tarOut.closeArchiveEntry()
                onProgress(index + 1, item.entryPath)
            }
            tarOut.finish()
        }
    }

    private fun collectSourceItems(sources: List<File>): List<ArchiveSourceItem> {
        val result = mutableListOf<ArchiveSourceItem>()
        val usedRootNames = mutableSetOf<String>()

        for (source in sources) {
            val baseName = sanitizeEntryComponent(source.name)
            require(usedRootNames.add(baseName)) {
                "Duplicate source entry name in archive root: $baseName"
            }
            if (source.isFile) {
                result.add(ArchiveSourceItem(file = source, entryPath = baseName, isDirectory = false))
                continue
            }

            if (source.isDirectory) {
                val visitedCanonical = mutableSetOf<String>()
                val stack = ArrayDeque<Pair<File, String>>()
                stack.addLast(source to baseName)
                result.add(ArchiveSourceItem(file = source, entryPath = baseName, isDirectory = true))

                while (stack.isNotEmpty()) {
                    val (dir, dirEntryPath) = stack.removeLast()
                    val canonical = runCatching { dir.canonicalPath }.getOrNull() ?: continue
                    if (!visitedCanonical.add(canonical)) continue

                    val children = dir.listFiles()?.sortedBy { it.name } ?: continue
                    for (child in children) {
                        val childName = sanitizeEntryComponent(child.name)
                        val entryPath = "$dirEntryPath/$childName"
                        if (child.isDirectory) {
                            result.add(ArchiveSourceItem(file = child, entryPath = entryPath, isDirectory = true))
                            stack.addLast(child to entryPath)
                        } else if (child.isFile) {
                            result.add(ArchiveSourceItem(file = child, entryPath = entryPath, isDirectory = false))
                        }
                    }
                }
            }
        }
        return result
    }

    private fun sanitizeEntryComponent(name: String): String {
        val clean = name.replace('\\', '/').trim('/')
        require(clean.isNotEmpty() && clean != "." && clean != "..") {
            "Unsafe source file name: $name"
        }
        return clean
    }

    private fun resolveSafeDestFile(destDir: File, entryName: String, isDirectory: Boolean): File {
        val normalized = entryName.replace('\\', '/')
        require(!normalized.contains('\u0000')) { "Invalid null byte in archive entry: $entryName" }
        require(!normalized.startsWith("/")) { "Blocked absolute archive entry path: $entryName" }
        require(!(normalized.length >= 2 && normalized[1] == ':')) {
            "Blocked drive-prefixed archive entry path: $entryName"
        }

        val trimmed = normalized.trimEnd('/')
        if (trimmed.isEmpty() || trimmed == ".") {
            if (isDirectory) return destDir.canonicalFile
            throw SecurityException("Blocked empty archive file entry: $entryName")
        }

        val canonicalDest = destDir.canonicalFile
        val destPrefix = canonicalDest.path.let {
            if (it.endsWith(File.separator)) it else it + File.separator
        }
        val candidate = File(canonicalDest, trimmed).canonicalFile
        val valid = if (isDirectory) {
            candidate.path == canonicalDest.path || candidate.path.startsWith(destPrefix)
        } else {
            candidate.path.startsWith(destPrefix)
        }
        if (!valid) {
            throw SecurityException("Blocked Zip-Slip path traversal entry: $entryName")
        }
        return candidate
    }

    private fun writeStreamToFile(input: InputStream, target: File) {
        val buffer = ByteArray(BUFFER_SIZE_BYTES)
        FileOutputStream(target).use { output ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (read > 0) output.write(buffer, 0, read)
            }
        }
    }

    private fun isDescendant(candidateCanonical: File, ancestorCanonical: File): Boolean {
        var current: File? = candidateCanonical.parentFile
        while (current != null) {
            if (current == ancestorCanonical) return true
            current = current.parentFile
        }
        return false
    }
}
