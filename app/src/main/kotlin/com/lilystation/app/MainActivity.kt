package com.lilystation.app

import android.os.Bundle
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
import com.lilystation.app.ui.LilyStationApp
import com.lilystation.app.util.LilyDiagnostics
import com.lilystation.core.designsystem.theme.LilyPersonalization
import com.lilystation.core.designsystem.theme.LilyPersonalizationStore
import com.lilystation.core.designsystem.theme.LilyStationTheme
import com.lilystation.core.designsystem.theme.isDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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
}
