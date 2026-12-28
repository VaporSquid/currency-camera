package com.vaporsquid.currencycamera.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.vaporsquid.currencycamera.R

/**
 * Lato, bundled in res/font (SIL Open Font License 1.1). Lato has no Medium or SemiBold, so
 * those weights fall back to the nearest bundled one.
 */
val Lato = FontFamily(
    Font(R.font.lato_light, FontWeight.Light),
    Font(R.font.lato_regular, FontWeight.Normal),
    Font(R.font.lato_bold, FontWeight.Bold),
    Font(R.font.lato_black, FontWeight.Black),
)

private val DefaultTypography = Typography()

/** Material 3 defaults with every text style switched to [Lato]. */
val Typography = Typography(
    displayLarge = DefaultTypography.displayLarge.copy(fontFamily = Lato),
    displayMedium = DefaultTypography.displayMedium.copy(fontFamily = Lato),
    displaySmall = DefaultTypography.displaySmall.copy(fontFamily = Lato),
    headlineLarge = DefaultTypography.headlineLarge.copy(fontFamily = Lato),
    headlineMedium = DefaultTypography.headlineMedium.copy(fontFamily = Lato),
    headlineSmall = DefaultTypography.headlineSmall.copy(fontFamily = Lato),
    titleLarge = DefaultTypography.titleLarge.copy(fontFamily = Lato),
    titleMedium = DefaultTypography.titleMedium.copy(fontFamily = Lato),
    titleSmall = DefaultTypography.titleSmall.copy(fontFamily = Lato),
    bodyLarge = TextStyle(
        fontFamily = Lato,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = DefaultTypography.bodyMedium.copy(fontFamily = Lato),
    bodySmall = DefaultTypography.bodySmall.copy(fontFamily = Lato),
    labelLarge = DefaultTypography.labelLarge.copy(fontFamily = Lato),
    labelMedium = DefaultTypography.labelMedium.copy(fontFamily = Lato),
    labelSmall = DefaultTypography.labelSmall.copy(fontFamily = Lato),
)
