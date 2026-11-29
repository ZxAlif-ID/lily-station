package com.lilystation.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.lilystation.app.ui.LilyStationApp
import com.lilystation.core.designsystem.theme.LilyStationTheme

class MainActivity : ComponentActivity() {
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
