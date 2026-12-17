package com.devsquid.convertercamera.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.devsquid.convertercamera.R

/** Quicksand weight 300–700, from one variable font bundled in res/font (SIL Open Font License 1.1). */
private fun quicksand(weight: FontWeight) = Font(
    resId = R.font.quicksand,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

val Quicksand = FontFamily(
    quicksand(FontWeight.Light),
    quicksand(FontWeight.Normal),
    quicksand(FontWeight.Medium),
    quicksand(FontWeight.SemiBold),
    quicksand(FontWeight.Bold),
)

private val DefaultTypography = Typography()

/** Material 3 defaults with every text style switched to [Quicksand]. */
val Typography = Typography(
    displayLarge = DefaultTypography.displayLarge.copy(fontFamily = Quicksand),
    displayMedium = DefaultTypography.displayMedium.copy(fontFamily = Quicksand),
    displaySmall = DefaultTypography.displaySmall.copy(fontFamily = Quicksand),
    headlineLarge = DefaultTypography.headlineLarge.copy(fontFamily = Quicksand),
    headlineMedium = DefaultTypography.headlineMedium.copy(fontFamily = Quicksand),
    headlineSmall = DefaultTypography.headlineSmall.copy(fontFamily = Quicksand),
    titleLarge = DefaultTypography.titleLarge.copy(fontFamily = Quicksand),
    titleMedium = DefaultTypography.titleMedium.copy(fontFamily = Quicksand),
    titleSmall = DefaultTypography.titleSmall.copy(fontFamily = Quicksand),
    bodyLarge = TextStyle(
        fontFamily = Quicksand,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    ),
    bodyMedium = DefaultTypography.bodyMedium.copy(fontFamily = Quicksand),
    bodySmall = DefaultTypography.bodySmall.copy(fontFamily = Quicksand),
    labelLarge = DefaultTypography.labelLarge.copy(fontFamily = Quicksand),
    labelMedium = DefaultTypography.labelMedium.copy(fontFamily = Quicksand),
    labelSmall = DefaultTypography.labelSmall.copy(fontFamily = Quicksand),
)
