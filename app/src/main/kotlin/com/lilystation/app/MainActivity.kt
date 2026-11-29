package com.lilystation.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import com.lilystation.app.ui.LilyStationApp
import com.lilystation.core.designsystem.theme.LilyStationTheme

/**
 * Hosts the Compose UI. Extends [FragmentActivity] (itself a `ComponentActivity`) because
 * `androidx.biometric.BiometricPrompt` requires a FragmentActivity host for the Vault lock.
 */
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LilyStationTheme {
                LilyStationApp()
            }
        }
    }
}
