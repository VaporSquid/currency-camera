package com.vaporsquid.currencycamera.ui.camera

import android.content.Context
import android.graphics.Bitmap
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vaporsquid.currencycamera.R
import com.vaporsquid.currencycamera.ui.CAMERA_CONTROLS_BACKGROUND_ALPHA
import com.vaporsquid.currencycamera.ui.appframe.ConversionBar
import com.vaporsquid.currencycamera.ui.dialog.PermissionRequestDialog
import com.vaporsquid.currencycamera.ui.dialog.SettingsDialog
import com.vaporsquid.currencycamera.ui.theme.Dimens
import com.vaporsquid.currencycamera.ui.theme.PreviewTheme
import com.vaporsquid.currencycamera.ui.theme.ScreenPreviews
import com.vaporsquid.currencycamera.ui.theme.ThemePreviews

private const val CONTROLS_HIDDEN_SCALE = 0.9f
private const val CONTROLS_FADE_OUT_MILLIS = 150
private const val CONTROLS_FADE_IN_MILLIS = 220
private const val CAPTURE_PILL_HALO_ALPHA = 0.5f

private val CaptureButtonHorizontalPadding = 28.dp
private val CaptureButtonLetterSpacing = 1.sp
private val CameraControlButtonSize = 56.dp
private val CaptureButtonSize = 72.dp
private val CaptureButtonInnerSize = 56.dp

/**
 * Fade used when a pull gesture hides UI: out quickly (eased to speed up) so it clears the
 * gesture, back in a little slower (eased to settle). Shared by the camera controls and the
 * calculator content.
 *
 * @param visible The target state: true when fading in, false when fading out.
 */
private fun gestureFadeSpec(visible: Boolean): AnimationSpec<Float> =
    if (visible) tween(CONTROLS_FADE_IN_MILLIS, easing = LinearOutSlowInEasing)
    else tween(CONTROLS_FADE_OUT_MILLIS, easing = FastOutLinearInEasing)

/**
 * The live camera preview with the capture controls.
 *
 * @param onPreviewReady Called once the preview is showing camera frames.
 */
@Composable
fun CameraViewer(
    bindCamera: suspend (
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView
    ) -> Unit,
    onZoom: (Float) -> Unit,
    onCapture: () -> Unit,
    frozen: Boolean = false,
    onPreviewReady: () -> Unit = {},
    controlsVisible: Boolean = true,
    onAddPhoto: () -> Unit = {},
    flashAvailable: Boolean = false,
    flashOn: Boolean = false,
    onToggleFlash: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    // COMPATIBLE (TextureView) so the preview respects Compose clipping, e.g. the rounded
    // corners and the shrink when the conversion bar is pulled up; a SurfaceView ignores both.
    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val controlsAlpha by animateFloatAsState(
        targetValue = if (controlsVisible) 1f else 0f,
        animationSpec = gestureFadeSpec(controlsVisible),
        label = "cameraControlsAlpha"
    )
    val controlsScale = CONTROLS_HIDDEN_SCALE + (1f - CONTROLS_HIDDEN_SCALE) * controlsAlpha
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    // Snapshot of the preview shown on top of the live feed while frozen.
    var frozenFrame by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(Unit) {
        bindCamera(context, lifecycleOwner, previewView)
    }
    val currentOnPreviewReady by rememberUpdatedState(onPreviewReady)
    DisposableEffect(previewView, lifecycleOwner) {
        val observer = Observer<PreviewView.StreamState> { streamState ->
            if (streamState == PreviewView.StreamState.STREAMING) currentOnPreviewReady()
        }
        previewView.previewStreamState.observe(lifecycleOwner, observer)
        onDispose { previewView.previewStreamState.removeObserver(observer) }
    }
    LaunchedEffect(frozen) {
        frozenFrame = if (frozen) previewView.bitmap else null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, _, zoom, _ ->
                    zoomRatio = (zoomRatio * zoom).coerceIn(1f, 10f)
                    onZoom(zoomRatio)
                }
            }
    ) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
        frozenFrame?.let {
            // The snapshot is already view-sized, so draw it 1:1 over the preview.
            Image(
                bitmap = it.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        }
        if (!frozen) {
            CameraControlsRow(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .graphicsLayer {
                        alpha = controlsAlpha
                        scaleX = controlsScale
                        scaleY = controlsScale
                    },
                start = { AddPhotoButton(onClick = onAddPhoto) },
                end = {
                    if (flashAvailable) FlashButton(flashOn = flashOn, onClick = onToggleFlash)
                }
            ) {
                CaptureButton(onClick = onCapture)
            }
        }
    }
}

/**
 * The bottom row of camera controls, shared by the viewfinder and the image viewer so their
 * buttons line up. Equal-weight side slots hold [start] and [end] and keep [center] centered.
 */
@Composable
fun CameraControlsRow(
    modifier: Modifier = Modifier,
    start: @Composable () -> Unit = {},
    end: @Composable () -> Unit = {},
    center: @Composable () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = Dimens.paddingHuge)
            .then(modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { start() }
        center()
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { end() }
    }
}

/**
 * The shutter button: a white pill reading "CONVERT" inside a translucent white halo. Always white
 * with black text, whatever the app theme, since it sits on the camera preview rather than the
 * app's background.
 */
@Composable
fun CaptureButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val haloWidth = (CaptureButtonSize - CaptureButtonInnerSize) / 2
    Box(
        modifier = modifier
            .background(
                Color.White.copy(alpha = CAPTURE_PILL_HALO_ALPHA),
                CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(haloWidth),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .height(CaptureButtonInnerSize)
                .background(Color.White, CircleShape)
                .padding(horizontal = CaptureButtonHorizontalPadding),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.convert),
                color = Color.DarkGray,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
                letterSpacing = CaptureButtonLetterSpacing,
                maxLines = 1
            )
        }
    }
}

/**
 * A round camera control styled like the [ConversionBar]: a translucent surface disc with a thin
 * outline ring inset inside it, and the icon inside the ring. The whole 48dp disc is the touch
 * target.
 *
 * @param active Fills only the area inside the ring with the content color (and inverts the icon)
 * to show the control is on.
 */
@Composable
fun CameraControlButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(CameraControlButtonSize)
            .clip(CircleShape)
            .background(colors.surface.copy(alpha = CAMERA_CONTROLS_BACKGROUND_ALPHA))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(Dimens.paddingMedium),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .border(DividerDefaults.Thickness,
                    if (active) Color.Transparent else colors.outline, CircleShape
                )
                .padding(DividerDefaults.Thickness)
                .background(if (active) colors.onSurface else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (active) colors.surface else colors.onSurface
            )
        }
    }
}

@Composable
fun AddPhotoButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    CameraControlButton(
        onClick = onClick,
        icon = Icons.Outlined.AddPhotoAlternate,
        contentDescription = stringResource(R.string.add_photo),
        modifier = modifier
    )
}

@Composable
fun CloseImageButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    CameraControlButton(
        onClick = onClick,
        icon = Icons.Outlined.Close,
        contentDescription = stringResource(R.string.close_image),
        modifier = modifier
    )
}

@Composable
fun FlashButton(flashOn: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    CameraControlButton(
        onClick = onClick,
        icon = if (flashOn) Icons.Outlined.FlashOn else Icons.Outlined.FlashOff,
        contentDescription = stringResource(
            if (flashOn) R.string.turn_flash_off else R.string.turn_flash_on
        ),
        modifier = modifier,
        active = flashOn
    )
}

@Composable
fun RationaleDialog(onConfirm: () -> Unit, onCancel: () -> Unit) {
    PermissionRequestDialog(
        onConfirm = onConfirm,
        onCancel = onCancel,
        title = stringResource(R.string.dialog_camera_access_required_title),
        text = stringResource(R.string.dialog_camera_access_required_message)
    )
}

@Composable
fun SettingsDialog(onCancel: () -> Unit, onDismiss: () -> Unit) {
    SettingsDialog(
        onCancel = onCancel,
        onDismiss = onDismiss,
        text = stringResource(R.string.enable_camera_dialog_message)
    )
}

@ScreenPreviews
@Composable
private fun CameraViewerPreview() {
    PreviewTheme {
        CameraViewer(
            bindCamera = { _, _, _ -> },
            onZoom = {},
            onCapture = {},
            controlsVisible = true,
            flashAvailable = true,
            flashOn = false,
        )
    }
}

@ThemePreviews
@Composable
private fun CaptureButtonPreview() {
    PreviewTheme {
        Box(Modifier.background(Color.DarkGray).padding(Dimens.paddingExtraLarge)) {
            CaptureButton(onClick = {})
        }
    }
}

@ThemePreviews
@Composable
private fun CameraControlButtonStatesPreview() {
    PreviewTheme {
        Row(
            modifier = Modifier
                .background(Color.DarkGray)
                .padding(Dimens.paddingExtraLarge),
            horizontalArrangement = Arrangement.spacedBy(Dimens.paddingExtraLarge)
        ) {
            AddPhotoButton(onClick = {})
            CloseImageButton(onClick = {})
            FlashButton(flashOn = false, onClick = {})
            FlashButton(flashOn = true, onClick = {})
        }
    }
}