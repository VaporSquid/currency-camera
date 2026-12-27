package com.devsquid.convertercamera.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = OffBlack,
    primaryContainer = DarkGray,
    onPrimaryContainer = Color.White,
    secondary = LightGray,
    onSecondary = OffBlack,
    secondaryContainer = DarkGray,
    onSecondaryContainer = Color.White,
    tertiary = Color.White,
    onTertiary = OffBlack,
    background = OffBlack,
    onBackground = Color.White,
    surface = OffBlack,
    onSurface = Color.White,
    surfaceVariant = DarkGray,
    onSurfaceVariant = Color.White,
    outline = OutlineLight,
)

private val LightColorScheme = lightColorScheme(
    primary = OffBlack,
    onPrimary = Color.White,
    primaryContainer = LightGray,
    onPrimaryContainer = OffBlack,
    secondary = DarkGray,
    onSecondary = Color.White,
    secondaryContainer = LightGray,
    onSecondaryContainer = OffBlack,
    tertiary = OffBlack,
    onTertiary = Color.White,
    background = Color.White,
    onBackground = OffBlack,
    surface = Color.White,
    onSurface = OffBlack,
    surfaceVariant = LightGray,
    onSurfaceVariant = OffBlack,
    outline = OutlineDark,
)

@Composable
fun ConverterCameraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}