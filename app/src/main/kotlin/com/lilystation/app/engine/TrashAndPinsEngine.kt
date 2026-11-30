package com.lilystation.app.engine

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Locale
import java.util.UUID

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

    fun defaultTrashDir(): File = File(Environment.getExternalStorageDirectory(), TRASH_DIR_NAME)

    fun listTrash(trashDir: File = defaultTrashDir()): List<TrashEntry> {
        if (!trashDir.exists() || !trashDir.isDirectory) return emptyList()
        val entries = readManifest(trashDir)
        val live = entries.filter { File(trashDir, it.trashedName).exists() }
        if (live.size != entries.size) {
            writeManifest(trashDir, live)
        }
        return live.sortedByDescending { it.deletedAtMs }
    }

    fun moveToTrash(
        files: List<File>,
        trashDir: File = defaultTrashDir(),
        nowMs: Long = System.currentTimeMillis(),
    ): Result<Int> = runCatching {
        if (files.isEmpty()) return@runCatching 0
        ensureTrashRoot(trashDir)
        val entries = readManifest(trashDir).toMutableList()
        var moved = 0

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
            moved++
        }
        writeManifest(trashDir, entries)
        moved
    }

    fun restore(
        targets: List<TrashEntry>,
        trashDir: File = defaultTrashDir(),
    ): Result<Int> = runCatching {
        if (targets.isEmpty()) return@runCatching 0
        val targetIds = targets.map { it.id }.toSet()
        val entries = readManifest(trashDir).toMutableList()
        var restored = 0

        val iterator = entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.id !in targetIds) continue
            val trashedFile = File(trashDir, entry.trashedName)
            if (!trashedFile.exists()) {
                iterator.remove()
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
            restored++
        }
        writeManifest(trashDir, entries)
        restored
    }

    fun deletePermanently(
        targets: List<TrashEntry>,
        trashDir: File = defaultTrashDir(),
    ): Result<Int> = runCatching {
        if (targets.isEmpty()) return@runCatching 0
        val targetIds = targets.map { it.id }.toSet()
        val entries = readManifest(trashDir).toMutableList()
        var deleted = 0

        val iterator = entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (entry.id !in targetIds) continue
            val trashedFile = File(trashDir, entry.trashedName)
            val ok = !trashedFile.exists() || trashedFile.deleteRecursively()
            if (ok) {
                iterator.remove()
                deleted++
            }
        }
        writeManifest(trashDir, entries)
        deleted
    }

    fun emptyTrash(trashDir: File = defaultTrashDir()): Result<Int> = runCatching {
        if (!trashDir.exists()) return@runCatching 0
        val entries = readManifest(trashDir)
        var removed = 0
        trashDir.listFiles()?.forEach { child ->
            if (child.name == ".nomedia" || child.name == MANIFEST_NAME) return@forEach
            if (child.deleteRecursively()) removed++
        }
        writeManifest(trashDir, emptyList())
        maxOf(removed, entries.size)
    }

    fun purgeExpired(
        maxAgeDays: Int = 30,
        nowMs: Long = System.currentTimeMillis(),
        trashDir: File = defaultTrashDir(),
    ): Int {
        if (!trashDir.exists()) return 0
        val maxAgeMs = maxAgeDays.coerceAtLeast(1) * DAY_MS
        val entries = readManifest(trashDir)
        val expired = entries.filter { (nowMs - it.deletedAtMs) > maxAgeMs }
        if (expired.isEmpty()) return 0
        return deletePermanently(expired, trashDir).getOrDefault(0)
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

    private fun writeManifest(trashDir: File, entries: List<TrashEntry>) {
        ensureTrashRoot(trashDir)
        val file = File(trashDir, MANIFEST_NAME)
        val lines = entries.map { e ->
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
        file.writeText(lines.joinToString("\n"), StandardCharsets.UTF_8)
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
)

/**
 * Queries launchable installed packages via [PackageManager] and extracts standalone base APKs
 * into `/sdcard/Lily/APK-Backups/`.
 */
object ApkExtractorEngine {
    fun loadInstalledApps(context: Context, includeSystem: Boolean = false): List<InstalledAppInfo> {
        val pm = context.applicationContext.packageManager
        val launchIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolvedPkgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(launchIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(launchIntent, 0)
        }.mapNotNull { it.activityInfo?.packageName }.toSet()

        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledApplications(0)
        }

        val candidates = if (apps.size > resolvedPkgs.size) apps else {
            resolvedPkgs.mapNotNull { pkg ->
                runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull()
            }
        }

        return candidates.mapNotNull { appInfo ->
            val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystem && isSys && appInfo.packageName !in resolvedPkgs) {
                return@mapNotNull null
            }
            if (!includeSystem && isSys) return@mapNotNull null
            val apkPath = appInfo.publicSourceDir ?: appInfo.sourceDir ?: return@mapNotNull null
            val apkFile = File(apkPath)
            if (!apkFile.isFile) return@mapNotNull null
            val label = pm.getApplicationLabel(appInfo)?.toString()?.trim().orEmpty()
                .ifEmpty { appInfo.packageName }
            val ver = runCatching {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(appInfo.packageName, 0).versionName
            }.getOrNull().orEmpty().ifEmpty { "1.0" }
            InstalledAppInfo(
                packageName = appInfo.packageName,
                appName = label,
                versionName = ver,
                sourceApkPath = apkPath,
                sizeBytes = apkFile.length().coerceAtLeast(0L),
                isSystemApp = isSys,
            )
        }
            .distinctBy { it.packageName }
            .sortedBy { it.appName.lowercase(Locale.ROOT) }
    }

    fun extractApk(context: Context, app: InstalledAppInfo): Result<File> = runCatching {
        val src = File(app.sourceApkPath)
        require(src.isFile) { "Source APK unreadable: ${app.sourceApkPath}" }

        val outDir = resolveBackupDir(context)
        val safeLabel = app.appName.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_').ifEmpty { app.packageName }
        val safeVer = app.versionName.replace(Regex("[^A-Za-z0-9._-]+"), "_")
        var dest = File(outDir, "${safeLabel}_v${safeVer}.apk")
        var idx = 1
        while (dest.exists()) {
            dest = File(outDir, "${safeLabel}_v${safeVer}_$idx.apk")
            idx++
        }

        src.copyTo(dest, overwrite = false)
        MediaScannerConnection.scanFile(
            context.applicationContext,
            arrayOf(dest.absolutePath),
            arrayOf("application/vnd.android.package-archive"),
            null,
        )
        dest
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
