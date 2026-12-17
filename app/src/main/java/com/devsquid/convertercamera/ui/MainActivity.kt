package com.devsquid.convertercamera.ui

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.devsquid.convertercamera.ui.theme.ConverterCameraTheme

class MainActivity : ComponentActivity() {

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
            ConverterCameraTheme { AppNavHost() }
        }
    }

    companion object {
        const val TAG = "MainActivity"
    }
}
