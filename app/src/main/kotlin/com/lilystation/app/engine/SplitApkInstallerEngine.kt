package com.lilystation.app.engine

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.OpenableColumns
import com.lilystation.app.util.LilyDiagnostics
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.apache.commons.compress.archivers.zip.ZipFile
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

sealed interface SplitInstallState {
    data object Idle : SplitInstallState
    data class Preparing(val fileName: String) : SplitInstallState
    data class PendingUserAction(val fileName: String) : SplitInstallState
    data class Success(val packageName: String?) : SplitInstallState
    data object Cancelled : SplitInstallState
    data class Failed(val message: String) : SplitInstallState
}

sealed interface InstallLaunchResult {
    data object NeedsInstallPermission : InstallLaunchResult
    data class SessionCommitted(val sessionId: Int, val apkCount: Int) : InstallLaunchResult
}

data class BundleMetadata(
    val appName: String? = null,
    val packageName: String? = null,
    val versionName: String? = null,
    val versionCode: Long? = null,
    val minSdk: Int? = null,
    val targetSdk: Int? = null,
)

data class ExtractedApkBundle(
    val apkFiles: List<File>,
    val metadata: BundleMetadata? = null,
    val iconBytes: ByteArray? = null,
    val obbFilesCopied: Int = 0,
)

data class BundleInspectionResult(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val apkCount: Int,
    val iconBytes: ByteArray?,
)

/**
 * Built-in on-device APK & Split APK Bundle installer using Android's [PackageInstaller.Session].
 * Supports `.apks`, `.apk+`, `.xapk`, `.apkm`, and standalone `.apk` files without ADB.
 */
object SplitApkInstallerEngine {
    private const val STREAM_BUFFER_BYTES = 64 * 1024
    private const val TMP_ROOT_DIR = "apks-tmp"

    val splitBundleExtensions: Set<String> = setOf("apks", "apk+", "xapk", "apkm")
    val supportedExtensions: Set<String> = setOf("apk") + splitBundleExtensions

    private val _state = MutableStateFlow<SplitInstallState>(SplitInstallState.Idle)
    val state: StateFlow<SplitInstallState> = _state.asStateFlow()

    private val sessionTempDirs = ConcurrentHashMap<Int, File>()

    fun isSupportedInstallerFile(file: File): Boolean =
        file.extension.lowercase(Locale.ROOT) in supportedExtensions

    fun isSplitBundleFile(file: File): Boolean =
        file.extension.lowercase(Locale.ROOT) in splitBundleExtensions

    fun isSupportedInstallerName(fileName: String): Boolean =
        fileName.substringAfterLast('.', "").lowercase(Locale.ROOT) in supportedExtensions

    fun resetState() {
        _state.value = SplitInstallState.Idle
    }

    /**
     * Installs a local `.apk`, `.apks`, `.apk+`, `.xapk`, or `.apkm` file using
     * [PackageInstaller.Session] (`MODE_FULL_INSTALL`). Must be called off the main thread.
     */
    fun install(context: Context, file: File): Result<InstallLaunchResult> = runCatching {
        val appContext = context.applicationContext
        require(file.isFile) { "Package file not found: ${file.absolutePath}" }
        require(isSupportedInstallerFile(file)) { "Unsupported package format: ${file.name}" }

        if (!appContext.packageManager.canRequestPackageInstalls()) {
            return@runCatching InstallLaunchResult.NeedsInstallPermission
        }

        _state.value = SplitInstallState.Preparing(file.name)
        cleanupStaleTempDirs(appContext)

        val workDir = if (isSplitBundleFile(file)) {
            File(
                File(appContext.cacheDir, TMP_ROOT_DIR),
                "${file.absolutePath.hashCode()}_${System.currentTimeMillis()}",
            )
        } else {
            null
        }

        val packageInstaller = appContext.packageManager.packageInstaller
        var sessionId = -1
        var committed = false

        try {
            val apkFiles: List<File> = if (workDir == null) {
                listOf(file)
            } else {
                extractApksFromBundle(file, workDir).apkFiles
            }
            require(apkFiles.isNotEmpty()) { "No installable APK entries found in ${file.name}" }

            val totalSize = apkFiles.sumOf { it.length().coerceAtLeast(0L) }
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                if (totalSize > 0L) setSize(totalSize)
            }

            sessionId = packageInstaller.createSession(params)
            if (workDir != null) {
                sessionTempDirs[sessionId] = workDir
            }

            packageInstaller.openSession(sessionId).use { session ->
                val buffer = ByteArray(STREAM_BUFFER_BYTES)
                apkFiles.forEachIndexed { idx, apk ->
                    val splitName = resolveSessionWriteName(apk.name, idx)
                    val len = apk.length().coerceAtLeast(0L)
                    session.openWrite(splitName, 0L, len).use { out ->
                        FileInputStream(apk).use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                out.write(buffer, 0, read)
                            }
                        }
                        session.fsync(out)
                    }
                }

                val callbackIntent = Intent(appContext, SplitApkInstallReceiver::class.java).apply {
                    action = SplitApkInstallReceiver.ACTION_INSTALL_COMMIT
                    putExtra(PackageInstaller.EXTRA_SESSION_ID, sessionId)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pendingIntent = PendingIntent.getBroadcast(
                    appContext,
                    sessionId,
                    callbackIntent,
                    flags,
                )

                _state.value = SplitInstallState.PendingUserAction(file.name)
                session.commit(pendingIntent.intentSender)
                committed = true
            }

            InstallLaunchResult.SessionCommitted(sessionId = sessionId, apkCount = apkFiles.size)
        } catch (t: Throwable) {
            if (!committed && sessionId > 0) {
                runCatching { packageInstaller.abandonSession(sessionId) }
                sessionTempDirs.remove(sessionId)
            }
            if (workDir != null && !committed) {
                runCatching { workDir.deleteRecursively() }
            }
            val msg = t.message?.takeIf { it.isNotBlank() } ?: "Failed to prepare package installation"
            LilyDiagnostics.log("SplitInstall", "Session error for ${file.name}: $msg")
            _state.value = SplitInstallState.Failed(msg)
            throw t
        }
    }

    /**
     * Copies a `content://` or `file://` URI into app cache and delegates to [install].
     * Must be called off the main thread.
     */
    fun installFromUri(context: Context, uri: Uri): Result<InstallLaunchResult> = runCatching {
        val appContext = context.applicationContext
        if (uri.scheme.equals("file", ignoreCase = true)) {
            val direct = uri.path?.let { File(it) }
            if (direct != null && direct.isFile) {
                return@runCatching install(appContext, direct).getOrThrow()
            }
        }

        val displayName = resolveUriDisplayName(appContext, uri)
            ?: "bundle_${uri.hashCode()}.apks"
        val tmpRoot = File(appContext.cacheDir, TMP_ROOT_DIR).apply { mkdirs() }
        val stagedFile = File(tmpRoot, "uri_${System.currentTimeMillis()}_${sanitizeFileName(displayName)}")
        try {
            val resolver = appContext.contentResolver
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(stagedFile).use { output ->
                    input.copyTo(output, STREAM_BUFFER_BYTES)
                }
            } ?: throw IllegalStateException("Cannot open URI: $uri")
            install(appContext, stagedFile).getOrThrow()
        } finally {
            runCatching { stagedFile.delete() }
        }
    }

    internal fun onSessionFinished(sessionId: Int, state: SplitInstallState) {
        if (sessionId > 0) {
            sessionTempDirs.remove(sessionId)?.let { dir ->
                runCatching { dir.deleteRecursively() }
            }
        }
        _state.value = state
    }

    /**
     * Unpacks a `.apks` / `.apk+` / `.xapk` / `.apkm` archive into [extractDir] with Zip-Slip protection
     * and returns the ordered list of `.apk` files ready for [PackageInstaller.Session].
     */
    fun extractApksFromBundle(bundleFile: File, extractDir: File): ExtractedApkBundle {
        require(bundleFile.isFile) { "Bundle file not found: ${bundleFile.absolutePath}" }
        if (extractDir.exists()) extractDir.deleteRecursively()
        extractDir.mkdirs()

        val buffer = ByteArray(STREAM_BUFFER_BYTES)
        var metadata: BundleMetadata? = null
        var iconBytes: ByteArray? = null

        ZipFile.builder().setFile(bundleFile).get().use { zip ->
            val entries = zip.entries
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                val rawPath = entry.name.replace('\\', '/')
                if (rawPath.startsWith("__MACOSX/") || rawPath.contains('\u0000')) continue

                val dest = resolveSafeDestFile(extractDir, rawPath, entry.isDirectory)
                if (entry.isDirectory) {
                    dest.mkdirs()
                    continue
                }
                dest.parentFile?.mkdirs()

                zip.getInputStream(entry).use { input ->
                    when (rawPath.lowercase(Locale.ROOT)) {
                        "meta.sai_v2.json", "meta.sai_v1.json", "apk+.json", "info.json", "manifest.json" -> {
                            val bytes = input.readBytes()
                            val parsed = parseBundleMetadataJson(String(bytes, StandardCharsets.UTF_8))
                            if (parsed != null) {
                                metadata = mergeBundleMetadata(metadata, parsed)
                            }
                        }
                        "icon.png" -> {
                            iconBytes = input.readBytes()
                        }
                        else -> {
                            if (rawPath.endsWith(".apk", ignoreCase = true) ||
                                rawPath.startsWith("Android/obb/", ignoreCase = true)
                            ) {
                                copyStreamToFile(input, dest, buffer)
                            }
                        }
                    }
                }
            }
        }

        // Handle XAPK Android/obb payload best-effort (non-fatal if restricted by OS)
        val obbDir = File(extractDir, "Android/obb")
        var obbCopied = 0
        if (obbDir.isDirectory) {
            runCatching {
                val targetObbRoot = File(Environment.getExternalStorageDirectory(), "Android/obb")
                obbCopied = copyObbTreeBestEffort(obbDir, targetObbRoot)
            }
        }

        val apkRoot = resolveApkScanRoot(extractDir)
        val rawApks = collectApkFiles(apkRoot)
        if (rawApks.isEmpty()) {
            throw IllegalArgumentException("No .apk files found inside ${bundleFile.name}")
        }

        return ExtractedApkBundle(
            apkFiles = sortApkFilesForInstall(rawApks),
            metadata = metadata,
            iconBytes = iconBytes,
            obbFilesCopied = obbCopied,
        )
    }

    /**
     * Inspects metadata, icon, and APK count of a `.apks`/`.apk+`/`.xapk`/`.apkm` bundle.
     * Falls back to inspecting the base APK entry with [PackageManager] when JSON metadata is absent.
     */
    fun inspectBundle(context: Context, bundleFile: File): BundleInspectionResult? {
        if (!bundleFile.isFile) return null
        var metadata: BundleMetadata? = null
        var iconBytes: ByteArray? = null
        var apkCount = 0
        var baseEntryName: String? = null

        ZipFile.builder().setFile(bundleFile).get().use { zip ->
            val entries = zip.entries
            while (entries.hasMoreElements()) {
                val entry = entries.nextElement()
                if (entry.isDirectory) continue
                val name = entry.name.replace('\\', '/')
                if (name.startsWith("__MACOSX/")) continue

                val lower = name.lowercase(Locale.ROOT)
                when {
                    lower in setOf("meta.sai_v2.json", "meta.sai_v1.json", "apk+.json", "info.json", "manifest.json") -> {
                        val text = zip.getInputStream(entry).use { String(it.readBytes(), StandardCharsets.UTF_8) }
                        parseBundleMetadataJson(text)?.let { metadata = mergeBundleMetadata(metadata, it) }
                    }
                    lower == "icon.png" -> {
                        iconBytes = zip.getInputStream(entry).use { it.readBytes() }
                    }
                    lower.endsWith(".apk") -> {
                        apkCount++
                        val fileName = name.substringAfterLast('/')
                        if (baseEntryName == null ||
                            fileName.equals("base.apk", ignoreCase = true) ||
                            fileName.equals("base-master.apk", ignoreCase = true) ||
                            (apkPriority(fileName) < apkPriority(baseEntryName!!.substringAfterLast('/')))
                        ) {
                            baseEntryName = name
                        }
                    }
                }
            }

            if (apkCount == 0) return null

            val curMeta = metadata
            if (curMeta != null && !curMeta.packageName.isNullOrBlank() && iconBytes != null) {
                return BundleInspectionResult(
                    appName = curMeta.appName?.takeIf { it.isNotBlank() } ?: curMeta.packageName,
                    packageName = curMeta.packageName,
                    versionName = curMeta.versionName?.takeIf { it.isNotBlank() } ?: "1.0",
                    versionCode = curMeta.versionCode ?: 1L,
                    minSdk = curMeta.minSdk ?: 0,
                    targetSdk = curMeta.targetSdk ?: 0,
                    apkCount = apkCount,
                    iconBytes = iconBytes,
                )
            }

            // Fallback: extract only the base APK entry into a temp file to inspect via PackageManager
            val targetEntry = baseEntryName?.let { zip.getEntry(it) }
            if (targetEntry != null) {
                val tmpDir = File(context.applicationContext.cacheDir, TMP_ROOT_DIR).apply { mkdirs() }
                val tmpApk = File(tmpDir, "inspect_${bundleFile.name.hashCode()}_${System.currentTimeMillis()}.apk")
                try {
                    zip.getInputStream(targetEntry).use { input ->
                        copyStreamToFile(input, tmpApk, ByteArray(STREAM_BUFFER_BYTES))
                    }
                    val pm = context.applicationContext.packageManager
                    @Suppress("DEPRECATION")
                    val pkgInfo = pm.getPackageArchiveInfo(tmpApk.absolutePath, PackageManager.GET_ACTIVITIES)
                    val appInfo = pkgInfo?.applicationInfo
                    if (pkgInfo != null && appInfo != null) {
                        appInfo.sourceDir = tmpApk.absolutePath
                        appInfo.publicSourceDir = tmpApk.absolutePath
                        val label = curMeta?.appName?.takeIf { it.isNotBlank() }
                            ?: runCatching { appInfo.loadLabel(pm).toString() }.getOrNull()
                                ?.takeIf { it.isNotBlank() }
                            ?: pkgInfo.packageName
                        return BundleInspectionResult(
                            appName = label,
                            packageName = curMeta?.packageName?.takeIf { it.isNotBlank() } ?: pkgInfo.packageName,
                            versionName = curMeta?.versionName?.takeIf { it.isNotBlank() }
                                ?: pkgInfo.versionName
                                ?: "1.0",
                            versionCode = curMeta?.versionCode ?: pkgInfo.longVersionCode,
                            minSdk = curMeta?.minSdk ?: appInfo.minSdkVersion,
                            targetSdk = curMeta?.targetSdk ?: appInfo.targetSdkVersion,
                            apkCount = apkCount,
                            iconBytes = iconBytes,
                        )
                    }
                } finally {
                    runCatching { tmpApk.delete() }
                }
            }
        }

        val fallbackMeta = metadata ?: return null
        val pkg = fallbackMeta.packageName ?: return null
        return BundleInspectionResult(
            appName = fallbackMeta.appName ?: pkg,
            packageName = pkg,
            versionName = fallbackMeta.versionName ?: "1.0",
            versionCode = fallbackMeta.versionCode ?: 1L,
            minSdk = fallbackMeta.minSdk ?: 0,
            targetSdk = fallbackMeta.targetSdk ?: 0,
            apkCount = apkCount,
            iconBytes = iconBytes,
        )
    }

    /**
     * Orders APK files so `base.apk` is written first and config/split APKs follow cleanly.
     */
    fun sortApkFilesForInstall(apkFiles: List<File>): List<File> =
        apkFiles.sortedWith(
            compareBy<File> { apkPriority(it.name) }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
        )

    internal fun apkPriority(fileName: String): Int {
        val lower = fileName.lowercase(Locale.ROOT)
        return when {
            lower == "base.apk" -> 0
            lower == "base-master.apk" -> 1
            lower.startsWith("base") && !lower.contains("split") && !lower.contains("config") -> 2
            !lower.contains("split") && !lower.contains("config") -> 3
            else -> 10
        }
    }

    internal fun parseBundleMetadataJson(json: String): BundleMetadata? {
        if (json.isBlank()) return null
        val appName = extractJsonString(json, "label")
            ?: extractJsonString(json, "app_name")
            ?: extractJsonString(json, "name")
        val packageName = extractJsonString(json, "package")
            ?: extractJsonString(json, "package_name")
        val versionName = extractJsonString(json, "version_name")
        val versionCode = extractJsonLong(json, "version_code")
        val minSdk = extractJsonInt(json, "min_sdk")
            ?: extractJsonInt(json, "min_sdk_version")
        val targetSdk = extractJsonInt(json, "target_sdk")
            ?: extractJsonInt(json, "target_sdk_version")

        if (appName == null && packageName == null && versionName == null && versionCode == null) {
            return null
        }
        return BundleMetadata(
            appName = appName,
            packageName = packageName,
            versionName = versionName,
            versionCode = versionCode,
            minSdk = minSdk,
            targetSdk = targetSdk,
        )
    }

    private fun mergeBundleMetadata(current: BundleMetadata?, next: BundleMetadata): BundleMetadata {
        if (current == null) return next
        return BundleMetadata(
            appName = current.appName ?: next.appName,
            packageName = current.packageName ?: next.packageName,
            versionName = current.versionName ?: next.versionName,
            versionCode = current.versionCode ?: next.versionCode,
            minSdk = current.minSdk ?: next.minSdk,
            targetSdk = current.targetSdk ?: next.targetSdk,
        )
    }

    private fun extractJsonString(json: String, key: String): String? {
        val regex = Regex("\"${Regex.escape(key)}\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
        val raw = regex.find(json)?.groupValues?.getOrNull(1) ?: return null
        return raw
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
            .replace("\\/", "/")
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
    }

    private fun extractJsonLong(json: String, key: String): Long? {
        val numRegex = Regex("\"${Regex.escape(key)}\"\\s*:\\s*\"?(\\d+)\"?")
        return numRegex.find(json)?.groupValues?.getOrNull(1)?.toLongOrNull()
    }

    private fun extractJsonInt(json: String, key: String): Int? =
        extractJsonLong(json, key)?.toInt()

    private fun resolveApkScanRoot(extractDir: File): File {
        val splitsDir = File(extractDir, "splits")
        if (splitsDir.isDirectory && collectApkFiles(splitsDir).isNotEmpty()) {
            return splitsDir
        }
        val children = extractDir.listFiles().orEmpty()
        if (children.size == 1 && children[0].isDirectory) {
            return children[0]
        }
        return extractDir
    }

    private fun collectApkFiles(root: File): List<File> {
        val direct = root.listFiles()
            ?.filter { it.isFile && it.extension.equals("apk", ignoreCase = true) }
            .orEmpty()
        if (direct.isNotEmpty()) return direct
        return root.walkTopDown()
            .maxDepth(3)
            .filter { it.isFile && it.extension.equals("apk", ignoreCase = true) }
            .toList()
    }

    private fun resolveSafeDestFile(destDir: File, entryName: String, isDirectory: Boolean): File {
        val normalized = entryName.replace('\\', '/')
        require(!normalized.startsWith("/")) { "Blocked absolute archive entry path: $entryName" }
        require(!(normalized.length >= 2 && normalized[1] == ':')) {
            "Blocked drive-prefixed archive entry path: $entryName"
        }
        val trimmed = normalized.trimEnd('/')
        if (trimmed.isEmpty() || trimmed == ".") {
            if (isDirectory) return destDir.canonicalFile
            throw SecurityException("Blocked empty archive entry: $entryName")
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

    private fun resolveSessionWriteName(rawName: String, index: Int): String {
        val clean = rawName.replace(Regex("[^A-Za-z0-9._-]+"), "_").trim('_')
        return clean.ifEmpty { "split_$index.apk" }
    }

    private fun sanitizeFileName(rawName: String): String =
        rawName.replace(Regex("[^A-Za-z0-9._+-]+"), "_").ifBlank { "package.apks" }

    private fun copyStreamToFile(input: InputStream, target: File, buffer: ByteArray) {
        BufferedOutputStream(FileOutputStream(target), STREAM_BUFFER_BYTES).use { out ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                out.write(buffer, 0, read)
            }
        }
    }

    private fun copyObbTreeBestEffort(srcDir: File, destDir: File): Int {
        var copied = 0
        srcDir.walkTopDown().forEach { child ->
            if (child.isFile) {
                val rel = child.relativeTo(srcDir).path
                val dest = File(destDir, rel)
                runCatching {
                    dest.parentFile?.mkdirs()
                    child.copyTo(dest, overwrite = true)
                    copied++
                }
            }
        }
        return copied
    }

    private fun resolveUriDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        } ?: uri.lastPathSegment?.substringAfterLast('/')
    }.getOrNull()

    private fun cleanupStaleTempDirs(context: Context) {
        val tmpRoot = File(context.cacheDir, TMP_ROOT_DIR)
        if (!tmpRoot.isDirectory) return
        val cutoff = System.currentTimeMillis() - 3_600_000L
        tmpRoot.listFiles()?.forEach { child ->
            if (child.lastModified() < cutoff) {
                runCatching { child.deleteRecursively() }
            }
        }
    }
}
