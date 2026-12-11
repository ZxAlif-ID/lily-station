package com.lilystation.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.lilystation.app.engine.FavoritesStore
import com.lilystation.app.engine.InstallLaunchResult
import com.lilystation.app.engine.SplitApkInstallerEngine
import com.lilystation.app.ui.LilyStationApp
import com.lilystation.app.util.LilyDiagnostics
import com.lilystation.core.designsystem.theme.LilyPersonalization
import com.lilystation.core.designsystem.theme.LilyPersonalizationStore
import com.lilystation.core.designsystem.theme.LilyStationTheme
import com.lilystation.core.designsystem.theme.isDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Hosts the Compose UI and manages persisted [LilyPersonalization] state cleanly.
 * Extends [FragmentActivity] because `androidx.biometric.BiometricPrompt` requires it.
 */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LilyDiagnostics.installCrashHandler(applicationContext)
        LilyDiagnostics.log("App", "MainActivity started")
        lifecycleScope.launch(Dispatchers.IO) {
            LilyDiagnostics.recoverCrossSessionCrashIfAny(applicationContext)
            FavoritesStore.init(applicationContext)
        }
        handleIncomingInstallerIntent(intent)
        enableEdgeToEdge()
        val initialPersonalization = LilyPersonalizationStore.load(this)
        setContent {
            var committedPersonalization by remember { mutableStateOf(initialPersonalization) }
            var previewPersonalization by remember { mutableStateOf<LilyPersonalization?>(null) }
            val activePersonalization = previewPersonalization ?: committedPersonalization
            val darkActive = activePersonalization.isDark(isSystemInDarkTheme())
            val view = LocalView.current

            SideEffect {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkActive
                controller.isAppearanceLightNavigationBars = !darkActive
            }

            LilyStationTheme(personalization = activePersonalization) {
                LilyStationApp(
                    personalization = activePersonalization,
                    committedPersonalization = committedPersonalization,
                    onPreviewPersonalization = { previewPersonalization = it },
                    onCommitPersonalization = { updated ->
                        committedPersonalization = updated
                        previewPersonalization = null
                        LilyPersonalizationStore.save(this@MainActivity, updated)
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingInstallerIntent(intent)
    }

    private fun handleIncomingInstallerIntent(incoming: Intent?) {
        if (incoming?.action != Intent.ACTION_VIEW) return
        val dataUri = incoming.data ?: return
        val mime = incoming.type
        val pathHint = dataUri.lastPathSegment ?: dataUri.toString()
        val isSplitMime = mime.equals("application/x-splitapk", ignoreCase = true)
        if (!isSplitMime && !SplitApkInstallerEngine.isSupportedInstallerName(pathHint)) {
            return
        }
        lifecycleScope.launch {
            Toast.makeText(this@MainActivity, "Preparing split APK installer...", Toast.LENGTH_SHORT).show()
            val result = withContext(Dispatchers.IO) {
                SplitApkInstallerEngine.installFromUri(this@MainActivity, dataUri)
            }
            result.onSuccess { launchResult ->
                if (launchResult is InstallLaunchResult.NeedsInstallPermission) {
                    Toast.makeText(
                        this@MainActivity,
                        "Allow installs from Lily Station, then open the package again",
                        Toast.LENGTH_LONG,
                    ).show()
                    runCatching {
                        startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:$packageName"),
                            ),
                        )
                    }
                }
            }.onFailure { err ->
                Toast.makeText(
                    this@MainActivity,
                    "Install failed: ${err.message ?: "invalid bundle"}",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }
}
