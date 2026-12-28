package com.vaporsquid.currencycamera.ui.camera

import android.graphics.Bitmap
import android.graphics.RectF
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import com.vaporsquid.currencycamera.R
import com.vaporsquid.currencycamera.scanner.api.LabelColors
import com.vaporsquid.currencycamera.ui.theme.Dimens
import com.vaporsquid.currencycamera.ui.theme.OffBlack
import com.vaporsquid.currencycamera.ui.theme.PreviewTheme
import com.vaporsquid.currencycamera.ui.theme.ScreenPreviews
import com.vaporsquid.currencycamera.ui.theme.ThemePreviews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.math.BigDecimal
import kotlin.math.roundToInt

/** Minimum zoom: the entire image fits inside the viewer. */
private const val MIN_SCALE_FIT = 1f

/** Smallest font size for price overlay text (before the viewer's zoom is applied). */
private val MIN_OVERLAY_FONT_SIZE = 4.sp

private const val HIDDEN_OVERLAY_ALPHA = 0.30f

/** Opacity of a label drawn in theme colors; labels in colors sampled from the photo are opaque. */
private const val THEMED_OVERLAY_ALPHA = 0.9f

/** Outline marking a possible ¥ misread on a label drawn in the photo's colors. */
private val MISREAD_OUTLINE_WIDTH = 2.dp

@Composable
fun DisplayImage(
    coroutineScope: CoroutineScope,
    capturedImage: Bitmap,
    overlays: List<OverlayText>,
    snackbarHostState: SnackbarHostState,
    setOverlayHidden: (String, Boolean) -> Unit,
    /** True while prices are still being recognized; [overlays] is empty until then. */
    processing: Boolean = false,
    topInset: Dp = 0.dp,
    onClose: () -> Unit = {},
) {
    var showOverlay by remember { mutableStateOf(true) }
    var bottomControlHeightPx by remember { mutableIntStateOf(0) }
    var topMessageHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val priceTagHiddenMessage = stringResource(R.string.price_tag_hidden)
    val undoLabel = stringResource(R.string.undo)

    val onPriceTagLongPressed: (OverlayText) -> Unit = { overlay ->
        // Replace any visible snackbar so Undo always targets the latest hidden tag.
        snackbarHostState.currentSnackbarData?.dismiss()
        if (overlay.hidden) {
            setOverlayHidden(overlay.id, false)
        } else {
            setOverlayHidden(overlay.id, true)
            coroutineScope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = priceTagHiddenMessage,
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    setOverlayHidden(overlay.id, false)
                }
            }
        }
    }

    LaunchedEffect(capturedImage) {
        // A pending undo refers to the previous image, so drop it. Other snackbars
        // (e.g. errors shown as the image is cleared) are left alone.
        snackbarHostState.currentSnackbarData
            ?.takeIf { it.visuals.message == priceTagHiddenMessage }
            ?.dismiss()
        showOverlay = true
    }

    val showToggle = !processing && overlays.isNotEmpty()
    val noPriceTags = !processing && overlays.isEmpty()
    val misreadShown = showToggle && showOverlay &&
        overlays.any { it.possibleMisread && !it.hidden }
    val message = when {
        noPriceTags -> stringResource(R.string.no_price_tags_detected)
        misreadShown -> stringResource(R.string.possible_misread_warning)
        else -> null
    }
    val showMessage = message != null
    Box(modifier = Modifier.fillMaxSize()) {
        ZoomableImageViewer(
            bitmap = capturedImage,
            overlays = overlays,
            showOverlay = showOverlay,
            modifier = Modifier.fillMaxSize().clip(viewfinderBorder),
            onPriceTapped = { },
            onPriceLongTapped = onPriceTagLongPressed,
            panMargins = PaddingValues(
                top = if (showMessage) {
                    topInset + with(density) { topMessageHeightPx.toDp() } +
                        Dimens.paddingLarge * 2
                } else {
                    topInset
                },
                bottom = with(density) { bottomControlHeightPx.toDp() } +
                    Dimens.paddingHuge + Dimens.paddingLarge
            ),
        )

        if (message != null) {
            ViewerMessage(
                text = message,
                icon = if (misreadShown) Icons.Outlined.WarningAmber else null,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(
                        top = topInset,
                        start = Dimens.paddingLarge,
                        end = Dimens.paddingLarge
                    )
                    .onSizeChanged { topMessageHeightPx = it.height }
            )
        }
        CameraControlsRow(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { bottomControlHeightPx = it.height },
            start = { if (!processing) CloseImageButton(onClick = onClose) }
        ) {
            if (showToggle) {
                OverlayToggleSwitch(
                    showConverted = showOverlay,
                    enabled = true,
                    onToggle = { showOverlay = it }
                )
            }
        }
    }
}

@Composable
fun ZoomableImageViewer(
    bitmap: Bitmap,
    modifier: Modifier = Modifier,
    showOverlay: Boolean = true,
    overlays: List<OverlayText> = emptyList(),
    maxScale: Float = 5f,
    onPriceTapped: (OverlayText) -> Unit = {},
    onPriceLongTapped: (OverlayText) -> Unit = {},
    /**
     * Extra room on each side the image's edge can be dragged past the viewer's edge, so it can
     * be moved out from under UI drawn over the viewer. Whatever the zoom, the image can also be
     * moved until its edge reaches the viewer's edge.
     */
    panMargins: PaddingValues = PaddingValues(0.dp),
) {
    // scale is relative to the fitted image: 1f = whole image visible (fit), cropScaleFactor =
    // image fills the container (crop). Defaults to fill; can be zoomed out down to fit.
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var initialScaleApplied by remember { mutableStateOf(false) }
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
    ) {
        val containerWidthPx = constraints.maxWidth.toFloat()
        val containerHeightPx = constraints.maxHeight.toFloat()
        val containerAspect = containerWidthPx / containerHeightPx
        val bitmapAspect = bitmap.width.toFloat() / bitmap.height.toFloat()

        val fitScale = if (bitmapAspect > containerAspect) {
            containerWidthPx / bitmap.width.toFloat()
        } else {
            containerHeightPx / bitmap.height.toFloat()
        }

        val cropScaleFactor = if (bitmapAspect > containerAspect) {
            containerHeightPx / (bitmap.height * fitScale)
        } else {
            containerWidthPx / (bitmap.width * fitScale)
        }

        val displayedWidth = bitmap.width * fitScale
        val displayedHeight = bitmap.height * fitScale
        val letterboxX = (containerWidthPx - displayedWidth) / 2f
        val letterboxY = (containerHeightPx - displayedHeight) / 2f

        val layoutDirection = LocalLayoutDirection.current
        val marginLeftPx = with(LocalDensity.current) {
            panMargins.calculateLeftPadding(layoutDirection).toPx()
        }
        val marginRightPx = with(LocalDensity.current) {
            panMargins.calculateRightPadding(layoutDirection).toPx()
        }
        val marginTopPx = with(LocalDensity.current) { panMargins.calculateTopPadding().toPx() }
        val marginBottomPx = with(LocalDensity.current) {
            panMargins.calculateBottomPadding().toPx()
        }

        LaunchedEffect(cropScaleFactor) {
            if (!initialScaleApplied) {
                scale = cropScaleFactor
                initialScaleApplied = true
            }
        }

        Box(modifier = Modifier.fillMaxSize().pointerInput(
            cropScaleFactor, maxScale, marginLeftPx, marginRightPx, marginTopPx, marginBottomPx
        ) {
            detectTransformGestures { centroid, pan, gestureZoom, _ ->
                val oldScale = scale
                val newScale =
                    (scale * gestureZoom).coerceIn(MIN_SCALE_FIT, maxScale * cropScaleFactor)

                if (newScale != oldScale) {
                    val zoomFactor = newScale / oldScale
                    offset = (offset + (centroid - Offset(
                        containerWidthPx / 2f,
                        containerHeightPx / 2f
                    )) / oldScale) * zoomFactor -
                            (centroid - Offset(
                                containerWidthPx / 2f,
                                containerHeightPx / 2f
                            )) / newScale
                }

                offset -= pan / newScale
                scale = newScale

                offset = Offset(
                    offset.x.coerceIn(
                        panRange(
                            displayedWidth * scale, containerWidthPx,
                            marginLeftPx, marginRightPx, scale
                        )
                    ),
                    offset.y.coerceIn(
                        panRange(
                            displayedHeight * scale, containerHeightPx,
                            marginTopPx, marginBottomPx, scale
                        )
                    )
                )
            }
        }.pointerInput(cropScaleFactor) {
            detectTapGestures(
                // Reset to the default fill-screen zoom.
                onDoubleTap = {
                    scale = cropScaleFactor
                    offset = Offset.Zero
                }
            )
        }) {

            Box(
                modifier = Modifier.fillMaxSize().graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = -offset.x * scale
                    translationY = -offset.y * scale
                    transformOrigin = TransformOrigin.Center
                }
            ) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
                if (showOverlay && overlays.isNotEmpty()) {
                    ConvertedPriceOverlay(
                        fitScale,
                        letterboxX,
                        letterboxY,
                        overlays,
                        onPriceTapped,
                        onPriceLongTapped
                    )
                }
            }
        }
    }
}

/**
 * The allowed [ZoomableImageViewer] offset on one axis. The image can be dragged until its
 * leading edge is [startMargin] inside the viewer's leading edge (and likewise for the trailing
 * edge), or, if the image is smaller than the viewer, until an edge reaches the viewer's edge.
 *
 * @param imageSize The image's on-screen size on this axis at the current zoom.
 * @param containerSize The viewer's size on this axis.
 * @param scale The current zoom; the offset is in unzoomed pixels.
 */
private fun panRange(
    imageSize: Float,
    containerSize: Float,
    startMargin: Float,
    endMargin: Float,
    scale: Float,
): ClosedFloatingPointRange<Float> {
    // How far the image sticks out past each side of the viewer; negative when it's smaller.
    val overflow = (imageSize - containerSize) / 2f
    val slack = -overflow
    // Largest on-screen shift toward the end (revealing the start edge), and toward the start.
    val towardEnd = maxOf(overflow + startMargin, slack, 0f)
    val towardStart = maxOf(overflow + endMargin, slack, 0f)
    // The image is drawn shifted by -offset * scale.
    return (-towardEnd / scale)..(towardStart / scale)
}

@Composable
fun ConvertedPriceOverlay(
    fitScale: Float,
    letterboxX: Float,
    letterboxY: Float,
    overlays: List<OverlayText>,
    onPriceTapped: (OverlayText) -> Unit,
    onPriceLongTapped: (OverlayText) -> Unit
) {
    // Hidden overlays stay in the layout (drawn invisible) so they can be long-pressed to show again.
    overlays.forEach { overlay ->
        val widthPx = overlay.rectInBitmapCoords.width() * fitScale
        val heightPx = overlay.rectInBitmapCoords.height() * fitScale

        if (widthPx > 0 && heightPx > 0) {
            // Keyed so hiding or changing one label doesn't recompose or re-measure the others.
            key(overlay.id) {
                OverlayTextBox(
                    data = overlay,
                    right = letterboxX + overlay.rectInBitmapCoords.right * fitScale,
                    top = letterboxY + overlay.rectInBitmapCoords.top * fitScale,
                    widthPx = widthPx,
                    heightPx = heightPx,
                    rotation = overlay.rotation,
                    onPriceTapped = onPriceTapped,
                    onPriceLongTapped = onPriceLongTapped
                )
            }
        }
    }
}

@Composable
fun OverlayTextBox(
    data: OverlayText,
    right: Float,
    top: Float,
    widthPx: Float,
    heightPx: Float,
    onPriceTapped: (OverlayText) -> Unit,
    onPriceLongTapped: (OverlayText) -> Unit,
    /** Clockwise rotation, in degrees, of the label around the recognized text rect's center. */
    rotation: Float = 0f,
) {
    // With colors sampled from the photo, the label is drawn in the tag's own background and ink
    // so it blends in, and a possible ¥ misread is marked with a red outline. Without them, it
    // falls back to theme colors, with misreads drawn in red.
    val sampled = data.colors
    val containerColor = when {
        sampled != null -> Color(sampled.background)
        data.possibleMisread -> MaterialTheme.colorScheme.onError
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = when {
        sampled != null -> Color(sampled.text)
        data.possibleMisread -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val containerAlpha = if (sampled != null) 1f else THEMED_OVERLAY_ALPHA
    val misreadOutline = MaterialTheme.colorScheme.error
    val baseStyle = MaterialTheme.typography.bodyLarge.copy(
        color = contentColor,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        lineHeight = TextUnit.Unspecified
    )
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val minFontPx = with(density) { MIN_OVERLAY_FONT_SIZE.toPx() }
    // Font size follows the recognized text height, but never below the minimum.
    val fontPx = maxOf(heightPx, minFontPx)
    val targetFontSize = with(density) { fontPx.toSp() }
    val textStyle = baseStyle.copy(fontSize = targetFontSize)
    val textLayoutResult = remember(data.replacementText, textStyle, textMeasurer) {
        textMeasurer.measure(text = data.replacementText, style = textStyle)
    }
    val fitWidthScale =
        if (textLayoutResult.size.width > 0)
            (widthPx / textLayoutResult.size.width).coerceAtMost(1f)
        else 1f
    // Shrink to fit the recognized width, but not so far that the text drops below the minimum.
    val scaleFactor = maxOf(fitWidthScale, minFontPx / fontPx)
    val boxHeightPx = maxOf(heightPx, minFontPx)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            // Anchor the label's right edge to the right edge of the recognized text rect.
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) {
                    placeable.place((right - placeable.width).roundToInt(), top.roundToInt())
                }
            }
            // Follow the text's angle. Pivot on the recognized rect's center, which sits at
            // (width - widthPx / 2, heightPx / 2) in the label, since the label is anchored to
            // the rect's top-right corner. Taps are rotated along with the label.
            .then(
                if (rotation != 0f) {
                    Modifier.graphicsLayer {
                        rotationZ = rotation
                        if (size.width > 0f && size.height > 0f) {
                            transformOrigin = TransformOrigin(
                                pivotFractionX = (size.width - widthPx / 2) / size.width,
                                pivotFractionY = (heightPx / 2) / size.height
                            )
                        }
                    }
                } else Modifier
            )
            .height(height = with(density) { boxHeightPx.toDp() + Dimens.spacingMedium })
            .combinedClickable(
                onClick = { onPriceTapped(data) },
                onLongClick = { onPriceLongTapped(data) }
            )
            .then(
                if (data.hidden) {
                    // Faint marker so a hidden label can be found and long-pressed to show again.
                    Modifier.background(
                        color = Color.White.copy(alpha = HIDDEN_OVERLAY_ALPHA),
                    )
                } else {
                    Modifier
                        .background(
                            color = containerColor.copy(alpha = containerAlpha),
                        )
                        .then(
                            if (sampled != null && data.possibleMisread)
                                Modifier.border(MISREAD_OUTLINE_WIDTH, misreadOutline)
                            else Modifier
                        )
                }
            ).graphicsLayer {
                scaleX = scaleFactor
                scaleY = scaleFactor
                transformOrigin = TransformOrigin.Center
            }
    ) {
        Text(
            text = data.replacementText,
            color = if (data.hidden) Color.Transparent else contentColor,
            style = textStyle,
            softWrap = false,
            modifier = Modifier.padding(horizontal = Dimens.spacingMedium, vertical = 0.dp)
        )
    }
}

private fun previewOverlay(
    id: String,
    replacementText: String,
    rect: RectF = RectF(0f, 0f, 100f, 50f),
    possibleMisread: Boolean = false,
    hidden: Boolean = false,
    rotation: Float = 0f,
    colors: LabelColors? = null,
) = OverlayText(
    id = id,
    rectInBitmapCoords = rect,
    originalValue = BigDecimal(474),
    originalText = "474",
    replacementText = replacementText,
    converted = true,
    hidden = hidden,
    possibleMisread = possibleMisread,
    rotation = rotation,
    colors = colors,
)

private val PreviewTagColors = LabelColors(
    background = 0xFFFFE14D.toInt(),
    text = 0xFF1A1A1A.toInt()
)

private class OverlayTextStates : PreviewParameterProvider<OverlayText> {
    override val values = sequenceOf(
        previewOverlay("themed", "$3.10"),
        previewOverlay("misread", "$3.10", possibleMisread = true),
        previewOverlay("sampled", "$3.10", colors = PreviewTagColors),
        previewOverlay("sampledMisread", "$3.10", possibleMisread = true, colors = PreviewTagColors),
        previewOverlay("rotated", "$3.10", rotation = -12f),
        previewOverlay("hidden", "$3.10", hidden = true),
    )
}

@ThemePreviews
@Composable
private fun OverlayTextBoxPreview(@PreviewParameter(OverlayTextStates::class) overlay: OverlayText) {
    PreviewTheme {
        Box(Modifier.size(Dimens.previewSize).background(Color.DarkGray)) {
            OverlayTextBox(
                data = overlay,
                right = 400f,
                top = 200f,
                widthPx = 300f,
                heightPx = 100f,
                rotation = overlay.rotation,
                onPriceTapped = {},
                onPriceLongTapped = {}
            )
        }
    }
}

private val PILLBOX_PADDING = PaddingValues(horizontal = Dimens.paddingExtraLarge, Dimens.paddingMedium)
private val VIEWER_PILL_CONTENT_HEIGHT = 44.dp
private const val TOGGLE_SLIDE_MILLIS = 300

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

/**
 * Two-option segmented toggle on a pill: the selected option sits on a white pill with black
 * text. [checked] false selects [leftLabel], true selects [rightLabel]. The white pill slides
 * between the options, stretching to fit each label's width.
 */
@Composable
fun LabeledToggleSwitch(
    leftLabel: String,
    rightLabel: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    // 0 = indicator on the left option, 1 = on the right. Starts at its target, so the first
    // frame shows the indicator in place rather than sliding in.
    val selection by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(TOGGLE_SLIDE_MILLIS, easing = FastOutSlowInEasing),
        label = "toggleSelection"
    )
    // Each option's bounds in the row; measured during placement, so they're ready before the
    // first draw.
    var leftBounds by remember { mutableStateOf(Rect.Zero) }
    var rightBounds by remember { mutableStateOf(Rect.Zero) }
    ViewerPill(modifier = modifier, shape = CircleShape) {
        Row(
            modifier = Modifier
                .padding(Dimens.paddingMedium)
                // Read only while drawing, so the slide redraws without recomposing.
                .drawBehind {
                    if (leftBounds.isEmpty || rightBounds.isEmpty) return@drawBehind
                    val left = lerp(leftBounds.left, rightBounds.left, selection)
                    val top = lerp(leftBounds.top, rightBounds.top, selection)
                    val width = lerp(leftBounds.width, rightBounds.width, selection)
                    val height = lerp(leftBounds.height, rightBounds.height, selection)
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        cornerRadius = CornerRadius(height / 2)
                    )
                }
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToggleSegment(
                label = leftLabel,
                selected = !checked,
                enabled = enabled,
                onClick = { onToggle(false) },
                modifier = Modifier.onPlaced { leftBounds = it.boundsInParent() }
            )
            ToggleSegment(
                label = rightLabel,
                selected = checked,
                enabled = enabled,
                onClick = { onToggle(true) },
                modifier = Modifier.onPlaced { rightBounds = it.boundsInParent() }
            )
        }
    }
}

/** Linear interpolation from [start] to [stop] by [fraction]. */
private fun lerp(start: Float, stop: Float, fraction: Float): Float = start + (stop - start) * fraction

/**
 * One option of [LabeledToggleSwitch]; black text when selected. The white pill behind it is
 * drawn by [LabeledToggleSwitch], so it can slide between options.
 */
@Composable
private fun ToggleSegment(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Same timing as the sliding pill, so the text turns dark as the pill arrives.
    val textColor by animateColorAsState(
        targetValue = if (selected) OffBlack else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(TOGGLE_SLIDE_MILLIS, easing = FastOutSlowInEasing),
        label = "toggleSegmentText"
    )
    Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        color = textColor,
        modifier = modifier
            .clip(CircleShape)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(PILLBOX_PADDING)
    )
}

@ThemePreviews
@Composable
private fun OverlayToggleSwitchStatesPreview() {
    PreviewTheme {
        Column(
            modifier = Modifier
                .background(Color.DarkGray)
                .padding(Dimens.paddingExtraLarge),
            verticalArrangement = Arrangement.spacedBy(Dimens.paddingMedium)
        ) {
            OverlayToggleSwitch(showConverted = true, enabled = true, onToggle = {})
            OverlayToggleSwitch(showConverted = false, enabled = true, onToggle = {})
            OverlayToggleSwitch(showConverted = true, enabled = false, onToggle = {})
        }
    }
}

/**
 * A short message shown over the image viewer in the toggle's style of pill, e.g. when no price
 * tags were detected.
 *
 * @param icon Optional decorative icon on the left; [iconTint] colors it.
 */
@Composable
fun ViewerMessage(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    iconTint: Color = MaterialTheme.colorScheme.error,
) {
    ViewerPill(modifier = modifier) {
        // At least the toggle's height; longer messages wrap and grow the pill.
        Row(
            modifier = Modifier
                .heightIn(min = VIEWER_PILL_CONTENT_HEIGHT)
                .padding(PILLBOX_PADDING),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** Translucent rounded surface the viewer's toggle and messages sit on. */
@Composable
private fun ViewerPill(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        tonalElevation = 4.dp,
        content = content
    )
}

@ThemePreviews
@Composable
private fun ViewerMessageStatesPreview() {
    PreviewTheme {
        Column(
            modifier = Modifier
                .background(Color.DarkGray)
                .padding(Dimens.paddingExtraLarge),
            verticalArrangement = Arrangement.spacedBy(Dimens.paddingMedium)
        ) {
            ViewerMessage(text = stringResource(R.string.no_price_tags_detected))
            ViewerMessage(
                text = stringResource(R.string.possible_misread_warning),
                icon = Icons.Outlined.WarningAmber
            )
        }
    }
}

@Composable
private fun PreviewDisplayImage(overlays: List<OverlayText>) {
    val bitmap = remember {
        createBitmap(400, 300).apply {
            eraseColor(0xFF8A8F98.toInt())
        }
    }
    PreviewTheme {
        DisplayImage(
            coroutineScope = rememberCoroutineScope(),
            capturedImage = bitmap,
            overlays = overlays,
            snackbarHostState = remember { SnackbarHostState() },
            setOverlayHidden = { _, _ -> },
        )
    }
}

@ScreenPreviews
@Composable
private fun DisplayImagePreview() {
    PreviewDisplayImage(
        overlays = listOf(
            previewOverlay("1", "$3.10", rect = RectF(40f, 60f, 160f, 100f), colors = PreviewTagColors),
            previewOverlay("2", "$12.40", rect = RectF(220f, 150f, 360f, 190f)),
        )
    )
}

@ScreenPreviews
@Composable
private fun DisplayImageMisreadPreview() {
    PreviewDisplayImage(
        overlays = listOf(
            previewOverlay("1", "$3.10", rect = RectF(40f, 60f, 160f, 100f), possibleMisread = true),
            previewOverlay("2", "$12.40", rect = RectF(220f, 150f, 360f, 190f)),
        )
    )
}

@ScreenPreviews
@Composable
private fun DisplayImageNoPriceTagsPreview() {
    PreviewDisplayImage(overlays = emptyList())
}
