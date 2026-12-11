package com.lilystation.app.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.lilystation.app.engine.InstallLaunchResult
import com.lilystation.app.engine.SplitApkInstallerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

object AndroidFileIntents {
    private const val APK_MIME = "application/vnd.android.package-archive"
    private const val SPLIT_APK_MIME = "application/x-splitapk"
    private val installerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val explicitMimeTypes: Map<String, String> = mapOf(
        "md" to "text/markdown",
        "json" to "application/json",
        "log" to "text/plain",
        "kt" to "text/x-kotlin",
        "py" to "text/x-python",
        "zst" to "application/zstd",
        "7z" to "application/x-7z-compressed",
        "rar" to "application/vnd.rar",
        "apk" to APK_MIME,
        "apks" to SPLIT_APK_MIME,
        "apk+" to SPLIT_APK_MIME,
        "xapk" to SPLIT_APK_MIME,
        "apkm" to SPLIT_APK_MIME,
        "mkv" to "video/x-matroska",
        "webp" to "image/webp",
    )

    fun getUriForFile(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    fun getMimeType(file: File): String {
        val ext = file.extension.lowercase(Locale.ROOT)
        if (ext.isEmpty()) return "*/*"
        explicitMimeTypes[ext]?.let { return it }
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    }

    fun openFile(context: Context, file: File) {
        if (!file.exists()) {
            toast(context, "File not found")
            return
        }
        if (SplitApkInstallerEngine.isSupportedInstallerFile(file)) {
            installApk(context, file)
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(getUriForFile(context, file), getMimeType(file))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            launch(context, Intent.createChooser(intent, file.name).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        }.onFailure { handleFailure(context, it, "No app can open this file") }
    }

    fun shareFiles(context: Context, files: List<File>) {
        val existing = files.filter { it.isFile }
        if (existing.isEmpty()) {
            toast(context, "Nothing to share")
            return
        }
        runCatching {
            val uris = existing.map { getUriForFile(context, it) }
            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = getMimeType(existing.first())
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                }
            } else {
                val mimes = existing.map { getMimeType(it) }.distinct()
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = if (mimes.size == 1) mimes.first() else "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                }
            }
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            launch(context, Intent.createChooser(intent, "Share").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            })
        }.onFailure { handleFailure(context, it, "Unable to share") }
    }

    fun installApk(context: Context, apkFile: File) {
        if (!apkFile.exists()) {
            toast(context, "Package not found")
            return
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            openInstallPermissionSettings(context)
            return
        }
        if (SplitApkInstallerEngine.isSplitBundleFile(apkFile)) {
            toast(context, "Preparing split APK installer...")
        }
        val appContext = context.applicationContext
        installerScope.launch {
            val res = SplitApkInstallerEngine.install(appContext, apkFile)
            res.onFailure { err ->
                mainHandler.post {
                    if (apkFile.extension.equals("apk", ignoreCase = true)) {
                        // Fallback to system ACTION_VIEW for standalone .apk if session creation failed
                        launchStandaloneApkActionView(context, apkFile)
                    } else {
                        handleFailure(appContext, err, "Unable to install split APK bundle")
                    }
                }
            }
        }
    }

    suspend fun installPackage(context: Context, packageFile: File): Result<InstallLaunchResult> {
        if (!packageFile.exists()) {
            return Result.failure(IllegalStateException("Package file not found"))
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            withContext(Dispatchers.Main) {
                openInstallPermissionSettings(context)
            }
            return Result.success(InstallLaunchResult.NeedsInstallPermission)
        }
        val appContext = context.applicationContext
        val result = withContext(Dispatchers.IO) {
            SplitApkInstallerEngine.install(appContext, packageFile)
        }
        if (result.isFailure && packageFile.extension.equals("apk", ignoreCase = true)) {
            val fallback = withContext(Dispatchers.Main) {
                runCatching {
                    launchStandaloneApkActionView(context, packageFile)
                    InstallLaunchResult.SessionCommitted(sessionId = -1, apkCount = 1)
                }
            }
            if (fallback.isSuccess) return fallback
        }
        return result
    }

    private fun openInstallPermissionSettings(context: Context) {
        toast(context, "Allow installs from this app, then tap Install again")
        val settings = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        )
        launch(context, settings)
    }

    private fun launchStandaloneApkActionView(context: Context, apkFile: File) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(getUriForFile(context, apkFile), APK_MIME)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            launch(context, intent)
        }.onFailure { handleFailure(context, it, "Unable to install APK") }
    }

    private fun launch(context: Context, intent: Intent) {
        if (context !is android.app.Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun handleFailure(context: Context, error: Throwable, fallback: String) {
        val message = when (error) {
            is ActivityNotFoundException -> fallback
            is IllegalArgumentException -> "File is outside shareable storage"
            else -> error.message?.takeIf { it.isNotBlank() } ?: fallback
        }
        toast(context, message)
    }

    private fun toast(context: Context, message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}
