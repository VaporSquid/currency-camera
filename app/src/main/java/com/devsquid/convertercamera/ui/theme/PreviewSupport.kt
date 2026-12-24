package com.devsquid.convertercamera.ui.theme

import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

@Preview(name = "Light")
@Preview(name = "Dark", uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL)
annotation class ThemePreviews

@Preview(name = "Light", widthDp = 360, heightDp = 720)
@Preview(
    name = "Dark",
    widthDp = 360,
    heightDp = 720,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL
)
annotation class ScreenPreviews

@Composable
fun PreviewTheme(content: @Composable () -> Unit) {
    ConverterCameraTheme {
        Surface(color = MaterialTheme.colorScheme.background, content = content)
    }
}
