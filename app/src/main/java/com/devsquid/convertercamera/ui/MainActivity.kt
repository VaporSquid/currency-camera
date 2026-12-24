package com.devsquid.convertercamera.ui

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsquid.convertercamera.data.prefs.SettingsRepository
import com.devsquid.convertercamera.ui.theme.ConverterCameraTheme
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {

    private val settingsRepository: SettingsRepository by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Fully transparent navigation bar. The default style adds a translucent scrim behind
        // 3-button navigation; auto() still picks light/dark button icons from the system theme.
        enableEdgeToEdge(
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            // Stop the system adding its own contrast scrim on top.
            window.isNavigationBarContrastEnforced = false
        }
        setContent {
            val darkModeChoice by settingsRepository.darkModeFlow.collectAsStateWithLifecycle(null)
            val darkTheme = darkModeChoice ?: isSystemInDarkTheme()

            // Match the system bar icons to the app's theme rather than the system's, since the
            // user can override it.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme }
                )
                onDispose {}
            }

            ConverterCameraTheme(darkTheme = darkTheme) { AppNavHost() }
        }
    }

    companion object {
        const val TAG = "MainActivity"
    }
}
