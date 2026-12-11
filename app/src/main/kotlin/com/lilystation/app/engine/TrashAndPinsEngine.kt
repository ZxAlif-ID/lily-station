package com.lilystation.app.engine

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.apache.commons.compress.archivers.zip.Zip64Mode
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Locale
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.ZipEntry

data class TrashEntry(
    val id: String,
    val originalPath: String,
    val originalName: String,
    val trashedName: String,
    val sizeBytes: Long,
    val deletedAtMs: Long,
    val isDirectory: Boolean,
)

/**
 * Local 30-day Recycle Bin storing soft-deleted files in `/sdcard/.lily_trash` (with `.nomedia`)
 * using pure Kotlin + Base64 line manifest so both Android runtime and JVM tests stay dependency-free.
 */
object TrashEngine {
    private const val TRASH_DIR_NAME = ".lily_trash"
    private const val MANIFEST_NAME = "manifest.tsv"
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private val manifestMutex = Mutex()

    fun defaultTrashDir(): File = File(Environment.getExternalStorageDirectory(), TRASH_DIR_NAME)

    fun listTrash(trashDir: File = defaultTrashDir()): List<TrashEntry> = runBlocking {
        manifestMutex.withLock {
            if (!trashDir.exists() || !trashDir.isDirectory) return@withLock emptyList()
            val entries = readManifest(trashDir)
            val live = entries.filter { File(trashDir, it.trashedName).exists() }
            if (live.size != entries.size) {
                writeManifestAtomic(trashDir, live)
            }
            live.sortedByDescending { it.deletedAtMs }
        }
    }

    fun moveToTrash(
        files: List<File>,
        trashDir: File = defaultTrashDir(),
        nowMs: Long = System.currentTimeMillis(),
        context: Context? = null,
    ): Result<Int> = runCatching {
        if (files.isEmpty()) return@runCatching 0
        val scannedPaths = mutableListOf<String>()
        val moved = runBlocking {
            manifestMutex.withLock {
                ensureTrashRoot(trashDir)
                val entries = readManifest(trashDir).toMutableList()
                var count = 0
                var dirty = false
                try {
                    for (src in files) {
                        if (!src.exists()) continue
                        val canonicalTrash = trashDir.canonicalFile
                        if (src.canonicalFile == canonicalTrash || src.canonicalFile.parentFile == canonicalTrash) {
                            continue
                        }
                        val id = UUID.randomUUID().toString().replace("-", "").take(12)
                        val safeName = src.name.ifBlank { "item" }
                        val trashedName = "${id}__$safeName"
                        val dest = File(trashDir, trashedName)
                        val bytes = measureSize(src)
                        val isDir = src.isDirectory

                        if (!movePath(src, dest)) {
                            throw IllegalStateException("Cannot move '${src.name}' to Trash")
                        }

                        entries.add(
                            TrashEntry(
                                id = id,
                                originalPath = src.absolutePath,
                                originalName = safeName,
                                trashedName = trashedName,
                                sizeBytes = bytes,
                                deletedAtMs = nowMs,
                                isDirectory = isDir,
                            ),
                        )
                        scannedPaths.add(src.absolutePath)
                        count++
                        dirty = true
                    }
                } finally {
                    if (dirty) {
                        writeManifestAtomic(trashDir, entries)
                    }
                }
                count
            }
        }
        notifyMediaScanner(context, scannedPaths)
        moved
    }

    fun restore(
        targets: List<TrashEntry>,
        trashDir: File = defaultTrashDir(),
        context: Context? = null,
    ): Result<Int> = runCatching {
        if (targets.isEmpty()) return@runCatching 0
        val targetIds = targets.map { it.id }.toSet()
        val restoredPaths = mutableListOf<String>()
        val restored = runBlocking {
            manifestMutex.withLock {
                val entries = readManifest(trashDir).toMutableList()
                var count = 0
                var dirty = false
                try {
                    val iterator = entries.iterator()
                    while (iterator.hasNext()) {
                        val entry = iterator.next()
                        if (entry.id !in targetIds) continue
                        val trashedFile = File(trashDir, entry.trashedName)
                        if (!trashedFile.exists()) {
                            iterator.remove()
                            dirty = true
                            continue
                        }
                        val origFile = File(entry.originalPath)
                        val parent = origFile.parentFile ?: continue
                        if (!parent.exists() && !parent.mkdirs()) {
                            throw IllegalStateException("Cannot recreate original folder: ${parent.absolutePath}")
                        }
                        val dest = resolveRestoreDestination(parent, entry.originalName)
                        if (!movePath(trashedFile, dest)) {
                            throw IllegalStateException("Failed to restore '${entry.originalName}'")
                        }
                        iterator.remove()
                        restoredPaths.add(dest.absolutePath)
                        count++
                        dirty = true
                    }
                } finally {
                    if (dirty) {
                        writeManifestAtomic(trashDir, entries)
                    }
                }
                count
            }
        }
        notifyMediaScanner(context, restoredPaths)
        restored
    }

    fun deletePermanently(
        targets: List<TrashEntry>,
        trashDir: File = defaultTrashDir(),
        context: Context? = null,
    ): Result<Int> = runCatching {
        if (targets.isEmpty()) return@runCatching 0
        val targetIds = targets.map { it.id }.toSet()
        val deletedPaths = mutableListOf<String>()
        val deleted = runBlocking {
            manifestMutex.withLock {
                val entries = readManifest(trashDir).toMutableList()
                var count = 0
                var dirty = false
                try {
                    val iterator = entries.iterator()
                    while (iterator.hasNext()) {
                        val entry = iterator.next()
                        if (entry.id !in targetIds) continue
                        val trashedFile = File(trashDir, entry.trashedName)
                        val ok = !trashedFile.exists() || trashedFile.deleteRecursively()
                        if (ok) {
                            iterator.remove()
                            deletedPaths.add(entry.originalPath)
                            count++
                            dirty = true
                        }
                    }
                } finally {
                    if (dirty) {
                        writeManifestAtomic(trashDir, entries)
                    }
                }
                count
            }
        }
        notifyMediaScanner(context, deletedPaths)
        deleted
    }

    fun emptyTrash(
        trashDir: File = defaultTrashDir(),
        context: Context? = null,
    ): Result<Int> = runCatching {
        val originalPaths = mutableListOf<String>()
        val removedCount = runBlocking {
            manifestMutex.withLock {
                if (!trashDir.exists()) return@withLock 0
                val entries = readManifest(trashDir)
                entries.forEach { originalPaths.add(it.originalPath) }
                var removed = 0
                trashDir.listFiles()?.forEach { child ->
                    if (child.name == ".nomedia" || child.name == MANIFEST_NAME || child.name == "$MANIFEST_NAME.tmp") {
                        return@forEach
                    }
                    if (child.deleteRecursively()) removed++
                }
                writeManifestAtomic(trashDir, emptyList())
                maxOf(removed, entries.size)
            }
        }
        notifyMediaScanner(context, originalPaths)
        removedCount
    }

    fun purgeExpired(
        maxAgeDays: Int = 30,
        nowMs: Long = System.currentTimeMillis(),
        trashDir: File = defaultTrashDir(),
        context: Context? = null,
    ): Int {
        if (!trashDir.exists()) return 0
        val maxAgeMs = maxAgeDays.coerceAtLeast(1) * DAY_MS
        val expired = runBlocking {
            manifestMutex.withLock {
                if (!trashDir.exists()) emptyList()
                else readManifest(trashDir).filter { (nowMs - it.deletedAtMs) > maxAgeMs }
            }
        }
        if (expired.isEmpty()) return 0
        return deletePermanently(expired, trashDir, context).getOrDefault(0)
    }

    fun daysRemaining(entry: TrashEntry, maxAgeDays: Int = 30, nowMs: Long = System.currentTimeMillis()): Int {
        val expiresAt = entry.deletedAtMs + maxAgeDays * DAY_MS
        val remainingMs = (expiresAt - nowMs).coerceAtLeast(0L)
        return ((remainingMs + DAY_MS - 1L) / DAY_MS).toInt()
    }

    private fun ensureTrashRoot(trashDir: File) {
        if (!trashDir.exists()) trashDir.mkdirs()
        val nomedia = File(trashDir, ".nomedia")
        if (!nomedia.exists()) runCatching { nomedia.createNewFile() }
    }

    private fun readManifest(trashDir: File): List<TrashEntry> {
        val file = File(trashDir, MANIFEST_NAME)
        if (!file.isFile) return emptyList()
        return runCatching {
            file.readLines(StandardCharsets.UTF_8).mapNotNull { line ->
                if (line.isBlank()) return@mapNotNull null
                val cols = line.split('\t')
                if (cols.size < 7) return@mapNotNull null
                TrashEntry(
                    id = cols[0],
                    deletedAtMs = cols[1].toLongOrNull() ?: 0L,
                    sizeBytes = cols[2].toLongOrNull() ?: 0L,
                    isDirectory = cols[3] == "1",
                    originalPath = decodeB64(cols[4]),
                    originalName = decodeB64(cols[5]),
                    trashedName = decodeB64(cols[6]),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun writeManifestAtomic(trashDir: File, entries: List<TrashEntry>) {
        ensureTrashRoot(trashDir)
        val file = File(trashDir, MANIFEST_NAME)
        val tmpFile = File(trashDir, "$MANIFEST_NAME.tmp")
        val payload = entries.joinToString("\n") { e ->
            listOf(
                e.id,
                e.deletedAtMs.toString(),
                e.sizeBytes.toString(),
                if (e.isDirectory) "1" else "0",
                encodeB64(e.originalPath),
                encodeB64(e.originalName),
                encodeB64(e.trashedName),
            ).joinToString("\t")
        }
        FileOutputStream(tmpFile).use { fos ->
            fos.write(payload.toByteArray(StandardCharsets.UTF_8))
            fos.flush()
            runCatching { fos.fd.sync() }
        }
        if (!tmpFile.renameTo(file)) {
            tmpFile.copyTo(file, overwrite = true)
            tmpFile.delete()
        }
    }

    private fun notifyMediaScanner(context: Context?, paths: List<String>) {
        if (context == null || paths.isEmpty()) return
        runCatching {
            MediaScannerConnection.scanFile(
                context.applicationContext,
                paths.distinct().toTypedArray(),
                null,
                null,
            )
        }
    }

    private fun encodeB64(text: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(text.toByteArray(StandardCharsets.UTF_8))

    private fun decodeB64(encoded: String): String =
        String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8)

    private fun movePath(src: File, dest: File): Boolean {
        if (src.renameTo(dest)) return true
        val ok = if (src.isDirectory) {
            src.copyRecursively(dest, overwrite = true)
        } else {
            runCatching { src.copyTo(dest, overwrite = true) }.isSuccess
        }
        if (!ok) return false
        return src.deleteRecursively()
    }

    private fun resolveRestoreDestination(parent: File, originalName: String): File {
        var candidate = File(parent, originalName)
        if (!candidate.exists()) return candidate
        val base = originalName.substringBeforeLast('.', originalName)
        val ext = originalName.substringAfterLast('.', "")
        var idx = 1
        while (candidate.exists()) {
            val nextName = if (ext.isNotEmpty() && base != originalName) {
                "${base}_restored_$idx.$ext"
            } else {
                "${originalName}_restored_$idx"
            }
            candidate = File(parent, nextName)
            idx++
        }
        return candidate
    }

    private fun measureSize(file: File): Long {
        if (file.isFile) return file.length().coerceAtLeast(0L)
        if (!file.isDirectory) return 0L
        var total = 0L
        file.walkTopDown().maxDepth(6).forEach { child ->
            if (child.isFile) total += child.length().coerceAtLeast(0L)
        }
        return total
    }
}

/**
 * Persists user-pinned folder paths on Home & Files using ordered LinkedHashSet strings.
 */
object PinnedFoldersStore {
    private const val PREF_NAME = "lily_pinned_folders"
    private const val KEY_PATHS = "pinned_paths"

    fun list(context: Context): List<String> {
        val prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_PATHS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return raw.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    fun isPinned(context: Context, path: String): Boolean = path in list(context)

    fun togglePin(context: Context, path: String): List<String> {
        val cur = list(context).toMutableList()
        if (path in cur) cur.remove(path) else cur.add(0, path)
        save(context, cur)
        return cur
    }

    fun remove(context: Context, path: String): List<String> {
        val cur = list(context).filterNot { it == path }
        save(context, cur)
        return cur
    }

    private fun save(context: Context, paths: List<String>) {
        context.applicationContext
            .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PATHS, paths.joinToString("\n"))
            .apply()
    }
}

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val sourceApkPath: String,
    val sizeBytes: Long,
    val isSystemApp: Boolean,
    val splitApkPaths: List<String> = emptyList(),
    val versionCode: Long = 1L,
    val minSdk: Int = 0,
    val targetSdk: Int = 0,
) {
    val isSplitBundle: Boolean get() = splitApkPaths.isNotEmpty()
    val totalApkCount: Int get() = 1 + splitApkPaths.size
}

data class ApkBundleMetadata(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val versionCode: Long = 1L,
    val minSdk: Int = 0,
    val targetSdk: Int = 0,
    val iconPngBytes: ByteArray? = null,
    val exportedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Queries installed packages via [PackageManager] and extracts standalone base APKs
 * or split APK bundles (`.apks`) into `/sdcard/Lily/APK-Backups/`.
 */
object ApkExtractorEngine {
    private const val STREAM_BUFFER_BYTES = 64 * 1024
    private const val ICON_MAX_PX = 192
    private val safeNameRegex = Regex("[^A-Za-z0-9._-]+")

    fun loadInstalledApps(context: Context, includeSystem: Boolean = false): List<InstalledAppInfo> {
        val pm = context.applicationContext.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolvedPkgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launchIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launchIntent, 0)
        }.mapNotNull { it.activityInfo?.packageName }.toSet()

        val installedPackages = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(0)
        }

        val byPkg = LinkedHashMap<String, android.content.pm.PackageInfo>(installedPackages.size + resolvedPkgs.size)
        for (pkgInfo in installedPackages) {
            byPkg[pkgInfo.packageName] = pkgInfo
        }
        for (pkg in resolvedPkgs) {
            if (pkg !in byPkg) {
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, 0)
                    }
                }.getOrNull()?.let { byPkg[pkg] = it }
            }
        }

        return byPkg.values.mapNotNull { pkgInfo ->
            val appInfo = pkgInfo.applicationInfo ?: return@mapNotNull null
            val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystem && isSys) return@mapNotNull null

            val apkPath = appInfo.sourceDir?.takeIf { it.isNotBlank() }
                ?: appInfo.publicSourceDir?.takeIf { it.isNotBlank() }
                ?: return@mapNotNull null
            val apkFile = File(apkPath)
            if (!apkFile.isFile) return@mapNotNull null
            val baseCanonical = runCatching { apkFile.canonicalPath }.getOrDefault(apkFile.absolutePath)

            // Prefer splitSourceDirs (as File Manager + does) and merge splitPublicSourceDirs
            // rather than `splitPublicSourceDirs ?: splitSourceDirs`, which can evaluate to an empty array.
            val rawSplits = buildList {
                appInfo.splitSourceDirs?.forEach { add(it) }
                appInfo.splitPublicSourceDirs?.forEach { add(it) }
            }
            val validSplits = rawSplits
                .asSequence()
                .filter { it.isNotBlank() }
                .map { File(it) }
                .filter { it.isFile }
                .distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
                .filter {
                    val splitCanonical = runCatching { it.canonicalPath }.getOrDefault(it.absolutePath)
                    splitCanonical != baseCanonical
                }
                .toList()

            val totalBytes = apkFile.length().coerceAtLeast(0L) +
                validSplits.sumOf { it.length().coerceAtLeast(0L) }
            val label = runCatching { pm.getApplicationLabel(appInfo)?.toString()?.trim().orEmpty() }
                .getOrDefault("")
                .ifEmpty { appInfo.packageName }
            val verName = pkgInfo.versionName?.trim().orEmpty().ifEmpty { "1.0" }
            val verCode = pkgInfo.longVersionCode

            InstalledAppInfo(
                packageName = appInfo.packageName,
                appName = label,
                versionName = verName,
                sourceApkPath = apkPath,
                sizeBytes = totalBytes,
                isSystemApp = isSys,
                splitApkPaths = validSplits.map { it.absolutePath },
                versionCode = verCode,
                minSdk = appInfo.minSdkVersion,
                targetSdk = appInfo.targetSdkVersion,
            )
        }
            .distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase(Locale.ROOT) }
    }

    fun extractApk(context: Context, app: InstalledAppInfo): Result<File> = runCatching {
        val src = File(app.sourceApkPath)
        val outDir = resolveBackupDir(context)
        val safeLabel = app.appName.replace(safeNameRegex, "_").trim('_').ifEmpty { app.packageName }
        val safeVer = app.versionName.replace(safeNameRegex, "_").trim('_').ifEmpty { "1.0" }
        val iconBytes = loadAppIconPngBytes(context.applicationContext, app.packageName)
        val metadata = ApkBundleMetadata(
            packageName = app.packageName,
            appName = app.appName,
            versionName = app.versionName,
            versionCode = app.versionCode,
            minSdk = app.minSdk,
            targetSdk = app.targetSdk,
            iconPngBytes = iconBytes,
        )
        val dest = extractAppFiles(
            baseApk = src,
            splitApks = app.splitApkPaths.map { File(it) },
            outDir = outDir,
            baseFileName = "${safeLabel}_v${safeVer}",
            metadata = metadata,
        )
        val mimeType = if (dest.extension.equals("apks", ignoreCase = true)) {
            "application/zip"
        } else {
            "application/vnd.android.package-archive"
        }
        MediaScannerConnection.scanFile(
            context.applicationContext,
            arrayOf(dest.absolutePath),
            arrayOf(mimeType),
            null,
        )
        dest
    }

    fun extractAppFiles(
        baseApk: File,
        splitApks: List<File>,
        outDir: File,
        baseFileName: String,
        metadata: ApkBundleMetadata? = null,
    ): File {
        require(baseApk.isFile) { "Source APK unreadable: ${baseApk.absolutePath}" }
        if (!outDir.exists()) outDir.mkdirs()

        val baseCanonical = baseApk.canonicalFile
        val validSplits = splitApks
            .filter { it.isFile && it.canonicalFile != baseCanonical }
            .distinctBy { it.canonicalPath }

        val ext = if (validSplits.isEmpty()) "apk" else "apks"
        var dest = File(outDir, "${baseFileName}.$ext")
        var idx = 1
        while (dest.exists()) {
            dest = File(outDir, "${baseFileName}_$idx.$ext")
            idx++
        }

        val tmpFile = File(outDir, "${dest.name}.tmp")
        try {
            if (tmpFile.exists()) tmpFile.delete()
            if (validSplits.isEmpty()) {
                baseApk.copyTo(tmpFile, overwrite = true)
            } else {
                writeStoredApksBundle(tmpFile, baseApk, validSplits, metadata)
            }
            if (!tmpFile.renameTo(dest)) {
                tmpFile.copyTo(dest, overwrite = true)
                tmpFile.delete()
            }
        } catch (t: Throwable) {
            tmpFile.delete()
            throw t
        }
        return dest
    }

    private fun writeStoredApksBundle(
        destFile: File,
        baseApk: File,
        splitApks: List<File>,
        metadata: ApkBundleMetadata?,
    ) {
        val usedNames = hashSetOf("base.apk")
        val buffer = ByteArray(STREAM_BUFFER_BYTES)
        ZipArchiveOutputStream(BufferedOutputStream(FileOutputStream(destFile), STREAM_BUFFER_BYTES)).use { zos ->
            zos.encoding = StandardCharsets.UTF_8.name()
            zos.setUseZip64(Zip64Mode.AsNeeded)
            zos.setCreateUnicodeExtraFields(ZipArchiveOutputStream.UnicodeExtraFieldPolicy.NOT_ENCODEABLE)

            writeStoredZipEntry(zos, "base.apk", baseApk, buffer)
            splitApks.forEachIndexed { index, splitFile ->
                val rawName = splitFile.name.ifBlank { "split_${index + 1}.apk" }
                val entryName = resolveUniqueEntryName(rawName, usedNames, index + 1)
                usedNames.add(entryName)
                writeStoredZipEntry(zos, entryName, splitFile, buffer)
            }

            if (metadata != null) {
                val totalApkBytes = baseApk.length().coerceAtLeast(0L) +
                    splitApks.sumOf { it.length().coerceAtLeast(0L) }
                writeStoredBytesEntry(zos, "meta.sai_v2.json", buildSaiV2MetadataJson(metadata, totalApkBytes))
                writeStoredBytesEntry(zos, "info.json", buildBundleInfoJson(metadata))
                metadata.iconPngBytes?.takeIf { it.isNotEmpty() }?.let { iconBytes ->
                    writeStoredBytesEntry(zos, "icon.png", iconBytes)
                }
            }
        }
    }

    private fun resolveUniqueEntryName(
        rawName: String,
        usedNames: Set<String>,
        fallbackIndex: Int,
    ): String {
        if (rawName !in usedNames) return rawName
        val stem = rawName.substringBeforeLast('.', rawName)
        val suffix = rawName.substringAfterLast('.', "")
        var attempt = fallbackIndex
        while (true) {
            val candidate = if (suffix.isNotEmpty() && stem != rawName) {
                "${stem}_${attempt}.$suffix"
            } else {
                "${rawName}_${attempt}"
            }
            if (candidate !in usedNames) return candidate
            attempt++
        }
    }

    private fun writeStoredZipEntry(
        zos: ZipArchiveOutputStream,
        entryName: String,
        sourceFile: File,
        buffer: ByteArray,
    ) {
        val fileSize = sourceFile.length().coerceAtLeast(0L)
        val entry = ZipArchiveEntry(entryName).apply {
            method = ZipEntry.STORED
            size = fileSize
            compressedSize = fileSize
            crc = computeCrc32(sourceFile, buffer)
        }
        zos.putArchiveEntry(entry)
        FileInputStream(sourceFile).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                zos.write(buffer, 0, read)
            }
        }
        zos.closeArchiveEntry()
    }

    private fun writeStoredBytesEntry(
        zos: ZipArchiveOutputStream,
        entryName: String,
        bytes: ByteArray,
    ) {
        val crc = CRC32().apply { update(bytes) }.value
        val entry = ZipArchiveEntry(entryName).apply {
            method = ZipEntry.STORED
            size = bytes.size.toLong()
            compressedSize = bytes.size.toLong()
            this.crc = crc
        }
        zos.putArchiveEntry(entry)
        zos.write(bytes)
        zos.closeArchiveEntry()
    }

    private fun buildSaiV2MetadataJson(meta: ApkBundleMetadata, apkBytes: Long): ByteArray {
        val json = buildString {
            append('{')
            append("\"meta_version\":2,")
            append("\"package\":\"${escapeJson(meta.packageName)}\",")
            append("\"label\":\"${escapeJson(meta.appName)}\",")
            append("\"version_code\":${meta.versionCode},")
            append("\"version_name\":\"${escapeJson(meta.versionName)}\",")
            append("\"min_sdk\":${meta.minSdk},")
            append("\"target_sdk\":${meta.targetSdk},")
            append("\"split_apk\":true,")
            append("\"export_timestamp\":${meta.exportedAtMs},")
            append("\"backup_components\":[{\"type\":\"apk_files\",\"size\":$apkBytes}]")
            append('}')
        }
        return json.toByteArray(StandardCharsets.UTF_8)
    }

    private fun buildBundleInfoJson(meta: ApkBundleMetadata): ByteArray {
        val json = buildString {
            append('{')
            append("\"app_name\":\"${escapeJson(meta.appName)}\",")
            append("\"package_name\":\"${escapeJson(meta.packageName)}\",")
            append("\"version_name\":\"${escapeJson(meta.versionName)}\",")
            append("\"version_code\":${meta.versionCode},")
            append("\"min_sdk_version\":${meta.minSdk},")
            append("\"target_sdk_version\":${meta.targetSdk}")
            append('}')
        }
        return json.toByteArray(StandardCharsets.UTF_8)
    }

    private fun escapeJson(value: String): String = buildString(value.length + 8) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) {
                    append("\\u%04x".format(Locale.US, ch.code))
                } else {
                    append(ch)
                }
            }
        }
    }

    private fun loadAppIconPngBytes(context: Context, packageName: String): ByteArray? = runCatching {
        val drawable = context.packageManager.getApplicationIcon(packageName)
        val bitmap: Bitmap
        val createdNew: Boolean
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (maxOf(src.width, src.height) <= ICON_MAX_PX) {
                bitmap = src
                createdNew = false
            } else {
                val scale = ICON_MAX_PX.toFloat() / maxOf(src.width, src.height)
                bitmap = Bitmap.createScaledBitmap(
                    src,
                    (src.width * scale).toInt().coerceAtLeast(1),
                    (src.height * scale).toInt().coerceAtLeast(1),
                    true,
                )
                createdNew = bitmap !== src
            }
        } else {
            val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(ICON_MAX_PX) ?: ICON_MAX_PX
            val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(ICON_MAX_PX) ?: ICON_MAX_PX
            bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            createdNew = true
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, w, h)
            drawable.draw(canvas)
        }
        try {
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        } finally {
            if (createdNew) bitmap.recycle()
        }
    }.getOrNull()

    private fun computeCrc32(file: File, buffer: ByteArray): Long {
        val crc = CRC32()
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                crc.update(buffer, 0, read)
            }
        }
        return crc.value
    }

    private fun resolveBackupDir(context: Context): File {
        val publicDir = File(Environment.getExternalStorageDirectory(), "Lily/APK-Backups")
        val ok = runCatching {
            if (!publicDir.exists()) publicDir.mkdirs()
            publicDir.isDirectory && publicDir.canWrite()
        }.getOrDefault(false)
        if (ok) return publicDir
        return (context.getExternalFilesDir("apk-backups") ?: File(context.filesDir, "apk-backups")).apply {
            mkdirs()
        }
    }
}
