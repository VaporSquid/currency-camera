package com.devsquid.convertercamera.ui.camera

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
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.devsquid.convertercamera.R
import com.devsquid.convertercamera.ui.dialog.PermissionRequestDialog
import com.devsquid.convertercamera.ui.dialog.SettingsDialog
import com.devsquid.convertercamera.ui.theme.Dimens

private val CONTROL_BUTTON_SIZE = 48.dp
private const val CONTROLS_FADE_OUT_MILLIS = 150
private const val CONTROLS_FADE_IN_MILLIS = 220

/**
 * Fade used when a pull gesture hides UI: out quickly (eased to speed up) so it clears the
 * gesture, back in a little slower (eased to settle). Shared by the camera controls and the
 * calculator content.
 *
 * @param visible The target state: true when fading in, false when fading out.
 */
internal fun gestureFadeSpec(visible: Boolean): AnimationSpec<Float> =
    if (visible) tween(CONTROLS_FADE_IN_MILLIS, easing = LinearOutSlowInEasing)
    else tween(CONTROLS_FADE_OUT_MILLIS, easing = FastOutLinearInEasing)
/** Scale of the camera controls when fully faded out. */
private const val CONTROLS_HIDDEN_SCALE = 0.9f
private val CONTROL_BUTTON_BORDER_WIDTH = 2.dp

/**
 * The shutter button. Always white with a black icon, whatever the app theme, since it sits on the
 * camera preview rather than the app's background.
 */
@Composable
fun CaptureButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .height(Dimens.iconButtonSize)
            .width(Dimens.iconButtonSize)

    ) {
        Box(
            Modifier
                .fillMaxSize()
                .alpha(0.5f)
                .background(
                    color = Color.White,
                    shape = CircleShape
                )
        )
        Box(
            Modifier
                .height(Dimens.innerFabSize)
                .width(Dimens.innerFabSize)
                .background(
                    color = Color.White,
                    shape = CircleShape
                )
        )
        Icon(
            imageVector = Icons.Default.CurrencyExchange,
            contentDescription = "Capture",
            tint = Color.Black
        )
    }
}

@Composable
fun CameraControlButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    /** Inverts the colors (white with a black icon) to show the control is on. */
    active: Boolean = false,
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(CONTROL_BUTTON_SIZE)
            .border(CONTROL_BUTTON_BORDER_WIDTH, Color.White, CircleShape)
            .alpha(if (active) 1.0f else 0.7f),
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = if (active) Color.White else Color.Black,
            contentColor = if (active) Color.Black else Color.White
        )
    ) {
        Icon(imageVector = icon, contentDescription = contentDescription)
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
fun CameraViewer(
    bindCamera: suspend (
        context: Context,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView
    ) -> Unit,
    onZoom: (Float) -> Unit,
    onCapture: () -> Unit,
    frozen: Boolean = false,
    /** False fades out the capture, add-photo and flash buttons. */
    controlsVisible: Boolean = true,
    /** Called by the add-photo button to the left of the capture button. */
    onAddPhoto: () -> Unit = {},
    /** Show the flash toggle to the right of the capture button (the camera has a flash). */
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
    // Eased fade: out quickly so the controls clear the gesture, in a little slower and settling.
    val controlsAlpha by animateFloatAsState(
        targetValue = if (controlsVisible) 1f else 0f,
        animationSpec = gestureFadeSpec(controlsVisible),
        label = "cameraControlsAlpha"
    )
    // A slight scale with the fade, so the controls ease in and out rather than just blink.
    val controlsScale = CONTROLS_HIDDEN_SCALE + (1f - CONTROLS_HIDDEN_SCALE) * controlsAlpha
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    // Snapshot of the preview shown on top of the live feed while frozen.
    var frozenFrame by remember { mutableStateOf<Bitmap?>(null) }


    LaunchedEffect(Unit) {
        bindCamera(context, lifecycleOwner, previewView)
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
            // Equal-weight side slots keep the capture button centered.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Dimens.paddingHuge)
                    .align(Alignment.BottomCenter)
                    .graphicsLayer {
                        alpha = controlsAlpha
                        scaleX = controlsScale
                        scaleY = controlsScale
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    AddPhotoButton(onClick = onAddPhoto)
                }
                CaptureButton(onClick = onCapture)
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (flashAvailable) FlashButton(flashOn = flashOn, onClick = onToggleFlash)
                }
            }
        }
    }
}

@Composable
fun ScannerToggleSwitch(
    isAiEnabled: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    LabeledToggleSwitch(
        leftLabel = "ML Kit",
        rightLabel = "AI Enhanced",
        checked = isAiEnabled,
        enabled = enabled,
        onToggle = onToggle,
        modifier = modifier
    )
}

@Composable
fun OverlayToggleSwitch(
    showConverted: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    LabeledToggleSwitch(
        leftLabel = stringResource(R.string.label_original),
        rightLabel = stringResource(R.string.label_converted),
        checked = showConverted,
        enabled = enabled,
        onToggle = onToggle,
        modifier = modifier
    )
}

@Composable
fun LabeledToggleSwitch(
    leftLabel: String,
    rightLabel: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    ViewerPill(modifier = modifier) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = leftLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (!checked) FontWeight.Bold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface
            )
            Switch(
                checked = checked,
                onCheckedChange = onToggle,
                enabled = enabled,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            Text(
                text = rightLabel,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (checked) FontWeight.Bold else FontWeight.Normal,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * A short message shown over the image viewer in the toggle's place, in the same pill, e.g. when
 * no price tags were detected.
 */
@Composable
fun ViewerMessage(text: String, modifier: Modifier = Modifier) {
    ViewerPill(modifier = modifier) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            // Same height as the toggle's switch row, so swapping one for the other doesn't jump.
            modifier = Modifier
                .height(VIEWER_PILL_CONTENT_HEIGHT)
                .wrapContentHeight(Alignment.CenterVertically)
                .padding(horizontal = 16.dp)
        )
    }
}

/** Height of the [Switch] inside [LabeledToggleSwitch], plus its row's vertical padding. */
private val VIEWER_PILL_CONTENT_HEIGHT = 32.dp + 12.dp

/** Translucent rounded surface the viewer's toggle and messages sit on. */
@Composable
private fun ViewerPill(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        tonalElevation = 4.dp,
        content = content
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
        text = stringResource(R.string.enable_camera_dialog_message)
    )
}