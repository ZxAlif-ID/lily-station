package com.lilystation.app.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.widget.Toast
import androidx.core.content.IntentCompat
import com.lilystation.app.util.LilyDiagnostics

/**
 * Receives commit callbacks from [PackageInstaller.Session.commit] for both split APK bundles
 * (`.apks`, `.apk+`, `.xapk`, `.apkm`) and standalone `.apk` installs.
 */
class SplitApkInstallReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, STATUS_UNKNOWN)
        if (status == STATUS_UNKNOWN) return

        val sessionId = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val packageName = intent.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME)
        val statusMessage = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)

        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmIntent = IntentCompat.getParcelableExtra(
                    intent,
                    Intent.EXTRA_INTENT,
                    Intent::class.java,
                )
                if (confirmIntent != null) {
                    confirmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching {
                        context.startActivity(confirmIntent)
                    }.onFailure { err ->
                        LilyDiagnostics.log("SplitInstall", "Failed to launch install prompt: ${err.message}")
                        SplitApkInstallerEngine.onSessionFinished(
                            sessionId = sessionId,
                            state = SplitInstallState.Failed(
                                err.message ?: "Unable to open system package installer",
                            ),
                        )
                        Toast.makeText(
                            context,
                            "Unable to open installer prompt: ${err.message ?: "error"}",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                } else {
                    SplitApkInstallerEngine.onSessionFinished(
                        sessionId = sessionId,
                        state = SplitInstallState.Failed("Missing confirmation intent from PackageInstaller"),
                    )
                }
            }

            PackageInstaller.STATUS_SUCCESS -> {
                val label = packageName?.let { resolveInstalledLabel(context, it) } ?: "App"
                LilyDiagnostics.log("SplitInstall", "Install succeeded: ${packageName ?: "unknown"}")
                SplitApkInstallerEngine.onSessionFinished(
                    sessionId = sessionId,
                    state = SplitInstallState.Success(packageName),
                )
                Toast.makeText(context, "$label installed", Toast.LENGTH_SHORT).show()
            }

            PackageInstaller.STATUS_FAILURE_ABORTED -> {
                LilyDiagnostics.log("SplitInstall", "Install aborted by user (session=$sessionId)")
                SplitApkInstallerEngine.onSessionFinished(
                    sessionId = sessionId,
                    state = SplitInstallState.Cancelled,
                )
            }

            else -> {
                val msg = formatFailureMessage(status, statusMessage)
                LilyDiagnostics.log("SplitInstall", "Install failed (status=$status): $msg")
                SplitApkInstallerEngine.onSessionFinished(
                    sessionId = sessionId,
                    state = SplitInstallState.Failed(msg),
                )
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun resolveInstalledLabel(context: Context, packageName: String): String =
        runCatching {
            val pm = context.packageManager
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString().takeIf { it.isNotBlank() } ?: packageName
        }.getOrDefault(packageName)

    companion object {
        const val ACTION_INSTALL_COMMIT = "com.lilystation.app.action.SPLIT_APK_INSTALL_COMMIT"
        private const val STATUS_UNKNOWN = -9999

        internal fun formatFailureMessage(status: Int, statusMessage: String?): String {
            val base = when (status) {
                PackageInstaller.STATUS_FAILURE_BLOCKED -> "Installation blocked by system"
                PackageInstaller.STATUS_FAILURE_CONFLICT -> "Conflicts with an existing app or signature"
                PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "Package incompatible with this device"
                PackageInstaller.STATUS_FAILURE_INVALID -> "Invalid or corrupted APK package"
                PackageInstaller.STATUS_FAILURE_STORAGE -> "Insufficient storage space"
                else -> "Installation failed"
            }
            val detail = statusMessage?.trim()?.takeIf { it.isNotEmpty() }
            return if (detail != null) "$base ($detail)" else base
        }
    }
}
