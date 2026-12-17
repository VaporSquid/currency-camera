package com.devsquid.convertercamera.ui.appframe

import android.Manifest
import android.content.Context
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsquid.convertercamera.R
import com.devsquid.convertercamera.ui.CurrencyListItemData
import com.devsquid.convertercamera.ui.MODE_SET_CONVERT_CURRENCY
import com.devsquid.convertercamera.ui.MODE_SET_ORIGINAL_CURRENCY
import com.devsquid.convertercamera.ui.calculator.CalculatorRoute
import com.devsquid.convertercamera.ui.camera.CameraViewModel
import com.devsquid.convertercamera.ui.camera.CameraViewer
import com.devsquid.convertercamera.ui.camera.CaptureUiState
import com.devsquid.convertercamera.ui.camera.DisplayImage
import com.devsquid.convertercamera.ui.camera.LoadingOverlay
import com.devsquid.convertercamera.ui.camera.gestureFadeSpec
import com.devsquid.convertercamera.ui.camera.RationaleDialog
import com.devsquid.convertercamera.ui.camera.SettingsDialog
import com.devsquid.convertercamera.ui.dialog.PermissionStatus
import com.devsquid.convertercamera.ui.dialog.rememberPermissionState
import com.devsquid.convertercamera.ui.theme.DarkGray
import com.devsquid.convertercamera.ui.theme.Dimens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import java.util.Date

private const val FULL_TURN = 360f
private const val REFRESH_SPIN_MILLIS = 800
private const val TOP_SCRIM_ALPHA = 0.5f
/** The vignette is this many times taller than the top bar. */
private const val TOP_SCRIM_HEIGHT_FACTOR = 2
/** Releasing the pulled conversion bar past this fraction of the way up opens the calculator. */
private const val PULL_COMPLETE_FRACTION = 0.3f
/** An upward fling faster than this (px/s) opens the calculator regardless of distance. */
private const val PULL_FLING_VELOCITY = 1000f
private const val PULL_SETTLE_MILLIS = 200
private const val CALCULATOR_FADE_IN_MILLIS = 250
private const val CAMERA_REVEAL_MILLIS = 300

@Composable
fun AppFrame(
    appFrameViewModel: AppFrameViewModel = koinViewModel(),
    onNavigateToSelectorRoute: (Int) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit) {

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    // Bumped by the toolbar's keyboard button; the calculator refocuses its last field.
    var showKeyboardRequest by remember { mutableIntStateOf(0) }
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    // Pull-up gesture on the camera's conversion bar that switches to the calculator.
    // pullOffset: how far the bar has been dragged up (px), 0..pullDistance, where pullDistance
    // is from its resting place above the camera to its place under the app bar.
    var pullOffset by remember { mutableFloatStateOf(0f) }
    var barRestTop by remember { mutableFloatStateOf(0f) }
    var appBarBottom by remember { mutableFloatStateOf(0f) }
    val pullDistance = (barRestTop - appBarBottom).coerceAtLeast(0f)
    var pulling by remember { mutableStateOf(false) }
    // Set when the pull completes so the calculator fades in.
    var fadeInCalculator by remember { mutableStateOf(false) }

    // Pull-down gesture on the calculator's conversion bar that switches to the camera.
    // pushOffset: how far the bar has been dragged down (px), 0..pushDistance, where pushDistance
    // is from its place under the app bar to where it rests above the camera (bottom of the
    // screen, above the navigation bar).
    var pushOffset by remember { mutableFloatStateOf(0f) }
    var calculatorBarTop by remember { mutableFloatStateOf(0f) }
    var calculatorBarHeight by remember { mutableFloatStateOf(0f) }
    var rootHeight by remember { mutableFloatStateOf(0f) }
    val navigationBarBottom = WindowInsets.navigationBars.getBottom(LocalDensity.current)
    val pushDistance =
        (rootHeight - navigationBarBottom - calculatorBarHeight - calculatorBarTop).coerceAtLeast(0f)
    var pushing by remember { mutableStateOf(false) }
    // The calculator content and toolbar fade out as soon as the pull-down starts, like the
    // camera controls do for the pull-up, and back in if it's cancelled.
    val calculatorContentVisible = !pushing && pushOffset == 0f
    val calculatorContentAlpha by animateFloatAsState(
        targetValue = if (calculatorContentVisible) 1f else 0f,
        animationSpec = gestureFadeSpec(calculatorContentVisible),
        label = "calculatorContentAlpha"
    )
    // Set when the pull-down completes so the viewfinder grows in from the top.
    var revealCamera by remember { mutableStateOf(false) }

    with(appFrameViewModel) {
        val currencyConverterState by currencyConverterState.collectAsStateWithLifecycle()
        val contentState by contentState.collectAsStateWithLifecycle()
        val lastUpdated by lastUpdated.collectAsStateWithLifecycle()
        val isRefreshing by isRefreshing.collectAsStateWithLifecycle()
        val isCalculator = contentState == ContentState.CALCULATOR

        // A completed pull keeps the bar at the top until the calculator is showing, so it
        // doesn't flash back to the bottom for a frame.
        LaunchedEffect(contentState) {
            if (isCalculator) {
                pullOffset = 0f
                pulling = false
            } else {
                pushOffset = 0f
                pushing = false
            }
        }

        // Shared by both layouts: above the calculator, below the camera.
        val conversionBar: @Composable () -> Unit = {
            ConversionBar(
                onNavigateToSelectorRoute = onNavigateToSelectorRoute,
                fromCurrencyData = currencyConverterState.fromCurrency,
                toCurrencyData = currencyConverterState.toCurrencyData,
                onSwapCurrencies = ::swapCurrencies
            )
        }

        AppFrame(
            snackbarHostState = snackbarHostState,
            topBar = {
                Column {
                    AppBar (
                        title = stringResource(R.string.app_name),
                        // Where the pulled-up conversion bar stops (see pullDistance).
                        modifier = Modifier.onGloballyPositioned {
                            appBarBottom = it.boundsInRoot().bottom
                        },
                        textColor =
                            if (contentState == ContentState.CAMERA) Color.White
                            else MaterialTheme.colorScheme.onBackground,
                        navigationIcon = {
                            if (contentState == ContentState.CAMERA) {
                                // Same as system back: dismisses a captured image first,
                                // then returns to the calculator (see CaptureRoute).
                                IconButton(onClick = { backDispatcher?.onBackPressed() }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(R.string.back)
                                    )
                                }
                            }
                        },
                    ) {
                        RefreshButton(
                            lastUpdated = lastUpdated,
                            isRefreshing = isRefreshing,
                            onRefresh = ::refreshCurrencyData
                        )
                    }
                    if (contentState == ContentState.CALCULATOR) {
                        Box(
                            Modifier
                                .onGloballyPositioned {
                                    if (pushOffset == 0f) {
                                        calculatorBarTop = it.positionInRoot().y
                                        calculatorBarHeight = it.size.height.toFloat()
                                        rootHeight =
                                            it.findRootCoordinates().size.height.toFloat()
                                    }
                                }
                                .offset { IntOffset(0, pushOffset.roundToInt()) }
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    state = rememberDraggableState { delta ->
                                        pushOffset = (pushOffset + delta).coerceIn(0f, pushDistance)
                                    },
                                    onDragStarted = {
                                        pushing = true
                                        keyboard?.hide()
                                    },
                                    onDragStopped = { velocity ->
                                        // Downward velocity is positive.
                                        val complete = pushDistance > 0f && (
                                            pushOffset > pushDistance * PULL_COMPLETE_FRACTION ||
                                                velocity > PULL_FLING_VELOCITY)
                                        animate(
                                            initialValue = pushOffset,
                                            targetValue = if (complete) pushDistance else 0f,
                                            initialVelocity = velocity,
                                            animationSpec = tween(PULL_SETTLE_MILLIS)
                                        ) { value, _ -> pushOffset = value }
                                        if (complete) {
                                            revealCamera = true
                                            setContentState(ContentState.CAMERA)
                                        } else {
                                            pushing = false
                                        }
                                    }
                                )
                        ) {
                            conversionBar()
                        }
                    }
                }


            },
            bottomBarAboveKeyboard = isCalculator,
            bottomBar = {
                if (contentState == ContentState.CAMERA) {
                    Box(
                        Modifier
                            .onGloballyPositioned {
                                if (pullOffset == 0f) barRestTop = it.positionInRoot().y
                            }
                            .offset { IntOffset(0, -pullOffset.roundToInt()) }
                            .draggable(
                                orientation = Orientation.Vertical,
                                state = rememberDraggableState { delta ->
                                    pullOffset = (pullOffset - delta).coerceIn(0f, pullDistance)
                                },
                                onDragStarted = { pulling = true },
                                onDragStopped = { velocity ->
                                    // Upward velocity is negative.
                                    val complete = pullDistance > 0f && (
                                        pullOffset > pullDistance * PULL_COMPLETE_FRACTION ||
                                            velocity < -PULL_FLING_VELOCITY)
                                    animate(
                                        initialValue = pullOffset,
                                        targetValue = if (complete) pullDistance else 0f,
                                        initialVelocity = -velocity,
                                        animationSpec = tween(PULL_SETTLE_MILLIS)
                                    ) { value, _ -> pullOffset = value }
                                    if (complete) {
                                        fadeInCalculator = true
                                        setContentState(ContentState.CALCULATOR)
                                    } else {
                                        pulling = false
                                    }
                                }
                            )
                    ) {
                        conversionBar()
                    }
                } else {
                    BottomToolbar(
                        contentState,
                        // Fades out when the conversion bar is pulled down.
                        modifier = Modifier.graphicsLayer { alpha = calculatorContentAlpha },
                        keyboardVisible = keyboardVisible,
                        onToggleKeyboard = {
                            if (keyboardVisible) keyboard?.hide() else showKeyboardRequest++
                        },
                        onOpenCamera = {
                            keyboard?.hide()
                            setContentState(ContentState.CAMERA)
                        }
                    )
                }
            }
        ) { contentPadding ->
            // Content Area
            when (contentState) {
                ContentState.CALCULATOR -> {
                    // Fades in after the pull-up gesture; otherwise shown immediately.
                    val calculatorAlpha = remember { Animatable(if (fadeInCalculator) 0f else 1f) }
                    LaunchedEffect(Unit) {
                        if (fadeInCalculator) {
                            calculatorAlpha.animateTo(1f, tween(CALCULATOR_FADE_IN_MILLIS))
                            fadeInCalculator = false
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            // Also fades out when the conversion bar is pulled down.
                            .graphicsLayer {
                                alpha = calculatorAlpha.value * calculatorContentAlpha
                            }
                            .background(Color(0x000000))
                            .padding(top = contentPadding.calculateTopPadding())
                    ) {
                        CalculatorRoute(
                            fromSymbol = currencyConverterState.fromCurrency.currencySymbol,
                            toSymbol = currencyConverterState.toCurrencyData.currencySymbol,
                            // Includes the bottom bar, which already sits above the keyboard.
                            contentPadding = PaddingValues(
                                bottom = contentPadding.calculateBottomPadding()
                            ),
                            showKeyboardRequest = showKeyboardRequest,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                ContentState.CAMERA -> {
                    val returnToCalculator = { setContentState(ContentState.CALCULATOR) }
                    // After the pull-down, the viewfinder grows from the top down to the bar
                    // (the reverse of the pull-up shrink); otherwise it's shown immediately.
                    val cameraHidden = remember { Animatable(if (revealCamera) 1f else 0f) }
                    LaunchedEffect(Unit) {
                        if (revealCamera) {
                            cameraHidden.animateTo(
                                0f,
                                tween(CAMERA_REVEAL_MILLIS, easing = FastOutSlowInEasing)
                            )
                            revealCamera = false
                        }
                    }
                    CaptureRoute(
                        topBarHeight = contentPadding.calculateTopPadding(),
                        // Shrinks the viewfinder from the bottom as the bar is pulled up,
                        // until it's gone when the bar reaches the top.
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val pullProgress =
                                    if (pullDistance > 0f) (pullOffset / pullDistance).coerceIn(0f, 1f)
                                    else 0f
                                val progress = maxOf(pullProgress, cameraHidden.value)
                                if (progress > 0f) {
                                    val radius = CornerRadius(Dimens.cornerRadiusLarge.toPx())
                                    clip = true
                                    shape = GenericShape { size, _ ->
                                        addRoundRect(
                                            RoundRect(
                                                left = 0f,
                                                top = 0f,
                                                right = size.width,
                                                bottom = size.height * (1f - progress),
                                                bottomLeftCornerRadius = radius,
                                                bottomRightCornerRadius = radius
                                            )
                                        )
                                    }
                                }
                            },
                        // Hidden while pulling, and until the reveal after a pull-down ends.
                        controlsVisible = !pulling && pullOffset == 0f && !revealCamera,
                        snackbarHostState = snackbarHostState,
                        coroutineScope = scope,
                        onBack = returnToCalculator,
                        onClose = returnToCalculator
                    )
                }
            }
            // End Content Area
        }
    }
}

/**
 * App title centered at the top, below the status bar, with an optional [navigationIcon] on the
 * left and [actions] on the right. Both use [textColor] as their content color.
 */
@Composable
fun AppBar(
    title: String,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onBackground,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = textColor,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .padding(Dimens.paddingLarge)
                .fillMaxWidth()
                .align(Alignment.Center)
        )
        CompositionLocalProvider(LocalContentColor provides textColor) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = Dimens.paddingMedium)
            ) {
                navigationIcon()
            }
            Row(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = Dimens.paddingMedium),
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
    }
}

@Composable
fun CaptureRoute(
    topBarHeight: Dp,
    modifier: Modifier = Modifier,
    /** False hides (fades out) the camera buttons, e.g. while the conversion bar is pulled. */
    controlsVisible: Boolean = true,
    viewModel: CameraViewModel = koinViewModel(),
    snackbarHostState: SnackbarHostState,
    coroutineScope: CoroutineScope,
    onBack: () -> Unit,
    onClose: () -> Unit
) {
    val [status, requestPermission] = rememberPermissionState(Manifest.permission.CAMERA)
    when (status) {
        PermissionStatus.Granted -> {
            // Don't leave the flash lit behind the calculator.
            DisposableEffect(viewModel) {
                onDispose { viewModel.setTorchEnabled(false) }
            }
            with(viewModel) {
                val state by captureUiState.collectAsStateWithLifecycle()
                val hasFlashUnit by hasFlashUnit.collectAsStateWithLifecycle()
                val torchEnabled by torchEnabled.collectAsStateWithLifecycle()
                val contentResolver = LocalContext.current.contentResolver
                // System photo picker: no storage permission needed; returns null if cancelled.
                val pickPhoto = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) scanGalleryImage(uri, contentResolver)
                }

                Box(modifier) {
                    if (state is CaptureUiState.Camera) {
                        val cameraState = state as CaptureUiState.Camera
                        CameraViewer(
                            bindCamera = ::bindCamera,
                            onZoom = ::setZoom,
                            onCapture = ::captureImage,
                            onAddPhoto = {
                                pickPhoto.launch(
                                    PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            frozen = cameraState.processing,
                            controlsVisible = controlsVisible,
                            flashAvailable = hasFlashUnit,
                            flashOn = torchEnabled,
                            onToggleFlash = ::toggleTorch,
                        )
                    } else if (state is CaptureUiState.Viewer) {
                        val viewerState = state as CaptureUiState.Viewer
                        DisplayImage(
                            coroutineScope = coroutineScope,
                            capturedImage = viewerState.image,
                            overlays = viewerState.overlays,
                            snackbarHostState = snackbarHostState,
                            topBarHeight = topBarHeight,
                            setOverlayHidden = ::setOverlayHidden
                        )
                    }
                    // Vignette behind the top bar so its title and buttons stay readable over the feed.
                    // It runs past the bar and fades out, so there's no hard edge.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(topBarHeight * TOP_SCRIM_HEIGHT_FACTOR)
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = TOP_SCRIM_ALPHA),
                                    0.5f to Color.Black.copy(alpha = TOP_SCRIM_ALPHA / 2),
                                    1f to Color.Transparent
                                )
                            )
                    )
                    with(state) {
                        if (processing) {
                            LoadingOverlay()
                        }
                        LaunchedEffect(errorMsg) {
                            if (errorMsg.isNotEmpty())
                                coroutineScope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        message = errorMsg,
                                        duration = SnackbarDuration.Short
                                    )
                                }
                        }
                    }
                    // Back first undoes the current capture (cancels processing, or dismisses
                    // the captured image); on the live viewfinder it returns to the calculator.
                    BackHandler {
                        when {
                            state.processing -> {
                                cancelProcessing()
                                clearCapturedImage()
                            }
                            state is CaptureUiState.Viewer -> clearCapturedImage()
                            else -> onBack()
                        }
                    }
                }
            }
        }

        PermissionStatus.Unknown -> LaunchedEffect(Unit) { requestPermission() }
        PermissionStatus.Denied -> RationaleDialog(
            onConfirm = requestPermission,
            onCancel = onClose
        )
        PermissionStatus.PermanentlyDenied -> SettingsDialog(onClose, onBack)
    }
}


@Composable
fun AppFrame(
    topBar: @Composable () -> Unit = {},
    /** Content of the bottom bar, stacked vertically on a surface. */
    bottomBar: @Composable ColumnScope.() -> Unit = {},
    /** Lift the bottom bar above the on-screen keyboard. */
    bottomBarAboveKeyboard: Boolean = false,
    actionButton: @Composable () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    /**
     * Drawn behind the top bar and above the bottom bar, with rounded bottom corners. Receives
     * the top bar's height as top padding so it can inset its own UI; bottom padding is 0.
     */
    content: @Composable BoxScope.(contentPadding: PaddingValues) -> Unit
) {
    val layoutDirection = LocalLayoutDirection.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                // Always dark, regardless of the system light/dark theme.
                Snackbar(
                    snackbarData = data,
                    containerColor = DarkGray,
                    contentColor = Color.White,
                    actionColor = Color.White
                )
            }
        },
        floatingActionButtonPosition = FabPosition.Center,
        topBar = { topBar() },
        floatingActionButton = { actionButton() },
        content = { contentPadding ->
            Box(modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = contentPadding.calculateStartPadding(layoutDirection),
                    end = contentPadding.calculateEndPadding(layoutDirection),
                    // Stop at the bottom bar so the rounded corners below are visible.
                    bottom = contentPadding.calculateBottomPadding(),
                )
                .clip(
                    RoundedCornerShape(
                        bottomStart = Dimens.cornerRadiusLarge,
                        bottomEnd = Dimens.cornerRadiusLarge
                    )
                )) {
                content(PaddingValues(top = contentPadding.calculateTopPadding()))
            }
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // IME insets include the navigation bar, so after imePadding the
                    // navigation bar padding below resolves to zero (no double counting).
                    .then(if (bottomBarAboveKeyboard) Modifier.imePadding() else Modifier)
                    .windowInsetsPadding(WindowInsets.navigationBars),
                content = bottomBar
            )
        },
    )
}

/**
 * Bottom toolbar shown on every screen. On the calculator, a keyboard toggle on the left and
 * camera on the right; empty on the camera (back returns to the calculator).
 */
@Composable
fun BottomToolbar(
    contentState: ContentState,
    keyboardVisible: Boolean,
    onToggleKeyboard: () -> Unit,
    onOpenCamera: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(Dimens.toolbarHeight)
            .padding(bottom = Dimens.paddingLarge),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (contentState) {
            ContentState.CALCULATOR -> {
                IconButton(onClick = onToggleKeyboard) {
                    Icon(
                        imageVector = if (keyboardVisible) Icons.Outlined.KeyboardHide
                        else Icons.Outlined.Keyboard,
                        contentDescription = stringResource(
                            if (keyboardVisible) R.string.hide_keyboard else R.string.show_keyboard
                        )
                    )
                }
            }

            ContentState.CAMERA -> Unit // Flash toggle lives beside the capture button.
        }
        Spacer(Modifier.weight(1f))
        when (contentState) {
            ContentState.CALCULATOR ->
                IconButton(onClick = onOpenCamera) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = stringResource(R.string.open_camera)
                    )
                }

            ContentState.CAMERA -> Unit
        }
    }
}

/**
 * Refresh icon button for the currency data; spins while refreshing. The last-refresh time is
 * read out by screen readers as part of its description.
 */
@Composable
private fun RefreshButton(
    lastUpdated: Date?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
) {
    val context = LocalContext.current
    val label = when {
        isRefreshing -> stringResource(R.string.refreshing)
        lastUpdated == null -> stringResource(R.string.never_updated)
        else -> stringResource(
            R.string.last_updated,
            remember(lastUpdated) { formatLastUpdated(context, lastUpdated.time) }
        )
    }
    val description = "${stringResource(R.string.refresh_currency_data)}, $label"

    // Spin while refreshing; when done, finish the current turn instead of snapping back.
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            while (true) {
                rotation.snapTo(rotation.value % FULL_TURN)
                rotation.animateTo(
                    targetValue = rotation.value + FULL_TURN,
                    animationSpec = tween(REFRESH_SPIN_MILLIS, easing = LinearEasing)
                )
            }
        } else if ((rotation.value % FULL_TURN) != 0f) {
            val remaining = FULL_TURN - rotation.value % FULL_TURN
            rotation.animateTo(
                targetValue = rotation.value + remaining,
                animationSpec = tween((REFRESH_SPIN_MILLIS * remaining / FULL_TURN).toInt())
            )
            rotation.snapTo(0f)
        }
    }

    IconButton(
        onClick = onRefresh,
        enabled = !isRefreshing,
        colors = IconButtonDefaults.iconButtonColors(
            // Stay fully visible while spinning instead of dimming.
            disabledContentColor = LocalContentColor.current
        ),
        modifier = Modifier.semantics { contentDescription = description }
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = null,
            modifier = Modifier.graphicsLayer { rotationZ = rotation.value }
        )
    }
}

/**
 * Transparent button with fully rounded (pill) ends and a thin border in the theme's outline
 * color. Used by the currency buttons.
 */
@Composable
fun OutlinedPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = CircleShape,
        border = BorderStroke(DividerDefaults.Thickness, MaterialTheme.colorScheme.outline),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.Transparent),
        contentPadding = contentPadding,
        content = content
    )
}

/** Time only if [millis] is today, otherwise a short date and time. */
private fun formatLastUpdated(context: Context, millis: Long): String {
    val flags = if (DateUtils.isToday(millis)) {
        DateUtils.FORMAT_SHOW_TIME
    } else {
        DateUtils.FORMAT_SHOW_DATE or DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_ABBREV_MONTH
    }
    return DateUtils.formatDateTime(context, millis, flags)
}

@Composable
fun ConversionBar(
    modifier: Modifier = Modifier,
    fromCurrencyData: CurrencyListItemData,
    toCurrencyData: CurrencyListItemData,
    onSwapCurrencies: () -> Unit,
    onNavigateToSelectorRoute: (Int) -> Unit
) {
    Row(modifier = modifier
        .fillMaxWidth()
        .padding(Dimens.paddingHuge)) {
        CurrencyButton(
            modifier = Modifier.weight(1f),
            onClick = { onNavigateToSelectorRoute(MODE_SET_CONVERT_CURRENCY) },
            isoCode = fromCurrencyData.isoCode,
            symbol = fromCurrencyData.currencySymbol
        )
        IconButton(onClick = { onSwapCurrencies() }) {
            Icon(
                imageVector = Icons.Default.SwapHoriz,
                stringResource(R.string.tooltip_swap_currencies_icon)
            )
        }
        CurrencyButton(
            modifier = Modifier.weight(1f),
            onClick = { onNavigateToSelectorRoute(MODE_SET_ORIGINAL_CURRENCY) },
            isoCode = toCurrencyData.isoCode,
            symbol = toCurrencyData.currencySymbol
        )
    }
}

@Composable
fun CurrencyButton(modifier: Modifier, onClick: () -> Unit, isoCode: String, symbol: String) {
    OutlinedPillButton(
        modifier = modifier,
        onClick = onClick,
    ) {
        Text(
            color = MaterialTheme.colorScheme.primary,
            text = "$isoCode ($symbol)",
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(Dimens.paddingMedium)
        )
    }
}


@Preview
@Composable
fun Preview() {
    AppFrame(
        topBar = {
            AppBar(title = "Camverter", textColor = Color.White) {
                RefreshButton(lastUpdated = Date(), isRefreshing = false, onRefresh = {})
            }
        },
        content = {
            Box(Modifier
                .background(Color.Gray)
                .fillMaxSize())
        },
        bottomBar = {
            Column {
                ConversionBar(
                    fromCurrencyData = CurrencyListItemData("YEN", "Japanese Yen"),
                    toCurrencyData = CurrencyListItemData("USD", "United States Dollar"),
                    onSwapCurrencies = {},
                    onNavigateToSelectorRoute = {}
                )
                BottomToolbar(
                    contentState = ContentState.CAMERA,
                    keyboardVisible = false,
                    onToggleKeyboard = {},
                    onOpenCamera = {}
                )
            }

        }
    )
}

@Preview
@Composable
fun PreviewDisplayImage() {
    AppFrame(
        topBar = {
            Column {
                AppBar(title = "Camverter")
                ConversionBar(
                    fromCurrencyData = CurrencyListItemData("YEN", "Japanese Yen"),
                    toCurrencyData = CurrencyListItemData("USD", "United States Dollar"),
                    onSwapCurrencies = {},
                    onNavigateToSelectorRoute = {}
                )
            }
        },
        content = {},
        bottomBar = {
            BottomToolbar(
                contentState = ContentState.CALCULATOR,
                keyboardVisible = false,
                onToggleKeyboard = {},
                onOpenCamera = {}
            )
        }
    )
}