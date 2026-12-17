package com.devsquid.convertercamera.ui.theme

import androidx.compose.ui.graphics.Color

// No specific colors needed as we use standard Color.Black and Color.White
// but we can define them here if we want to use specific shades of gray.
val DarkGray = Color(0xFF333333)
val LightGray = Color(0xFFCCCCCC)

/** Outlines and separators: white at 30% opacity (dark theme). */
val OutlineLight = Color.White.copy(alpha = 0.3f)
/** Light-theme counterpart, so outlines stay visible on a white background. */
val OutlineDark = Color.Black.copy(alpha = 0.3f)
