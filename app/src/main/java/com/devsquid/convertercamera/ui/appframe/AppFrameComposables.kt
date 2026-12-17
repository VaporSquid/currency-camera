package com.devsquid.convertercamera.ui.appframe

import android.Manifest
import android.content.Context
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.KeyboardHide
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
    // Same instance CaptureRoute and CaptureButton use (same ViewModel store owner).
    val cameraViewModel: CameraViewModel = koinViewModel()
    val hasFlashUnit by cameraViewModel.hasFlashUnit.collectAsStateWithLifecycle()
    val torchEnabled by cameraViewModel.torchEnabled.collectAsStateWithLifecycle()

    with(appFrameViewModel) {
        val currencyConverterState by currencyConverterState.collectAsStateWithLifecycle()
        val contentState by contentState.collectAsStateWithLifecycle()
        val lastUpdated by lastUpdated.collectAsStateWithLifecycle()
        val isRefreshing by isRefreshing.collectAsStateWithLifecycle()
        val isCalculator = contentState == ContentState.CALCULATOR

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
                        textColor =
                            if (contentState == ContentState.CAMERA) Color.White
                            else MaterialTheme.colorScheme.onBackground,
                    )
                    if (contentState == ContentState.CALCULATOR) conversionBar()
                }


            },
            bottomBarAboveKeyboard = isCalculator,
            bottomBar = {
                if (contentState == ContentState.CAMERA) conversionBar()
                BottomToolbar(
                    contentState,
                    keyboardVisible = keyboardVisible,
                    onToggleKeyboard = {
                        if (keyboardVisible) keyboard?.hide() else showKeyboardRequest++
                    },
                    onOpenCamera = {
                        keyboard?.hide()
                        setContentState(ContentState.CAMERA)
                    },
                    onOpenCalculator = { setContentState(ContentState.CALCULATOR) },
                    lastUpdated = lastUpdated,
                    isRefreshing = isRefreshing,
                    onRefresh = ::refreshCurrencyData,
                    flashAvailable = hasFlashUnit,
                    flashOn = torchEnabled,
                    onToggleFlash = cameraViewModel::toggleTorch
                )
            }
        ) { contentPadding ->
            // Content Area
            when (contentState) {
                ContentState.CALCULATOR -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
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
                    CaptureRoute(
                        topBarHeight = contentPadding.calculateTopPadding(),
                        modifier = Modifier.fillMaxSize(),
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

@Composable
fun AppBar(
    title: String,
    textColor: Color = MaterialTheme.colorScheme.onBackground,
) {
    Box(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = textColor,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .statusBarsPadding()
                .padding(Dimens.paddingLarge)
                .fillMaxWidth()
        )
    }
}

@Composable
fun CaptureRoute(
    topBarHeight: Dp,
    modifier: Modifier = Modifier,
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
                val contentResolver = LocalContext.current.contentResolver
                // System photo picker: no storage permission needed; returns null if cancelled.
                val pickPhoto = rememberLauncherForActivityResult(
                    ActivityResultContracts.PickVisualMedia()
                ) { uri ->
                    if (uri != null) scanGalleryImage(uri, contentResolver)
                }

                Box(modifier) {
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
                    // Back undoes the current capture (cancels processing, or dismisses the
                    // captured image). On the live viewfinder it's not intercepted, so it goes
                    // to the system rather than back to the calculator.
                    BackHandler(enabled = state.processing || state is CaptureUiState.Viewer) {
                        if (state.processing) cancelProcessing()
                        clearCapturedImage()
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
 * Bottom toolbar shown on every screen: the last-refresh time with a refresh button in the
 * center. On the calculator, a keyboard toggle on the left and camera on the right; on the
 * camera, a calculator (dialpad) button on the right.
 */
@Composable
fun BottomToolbar(
    contentState: ContentState,
    keyboardVisible: Boolean,
    onToggleKeyboard: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenCalculator: () -> Unit,
    lastUpdated: Date?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    /** Camera only: show the flash toggle (the camera has a flash unit). */
    flashAvailable: Boolean = false,
    flashOn: Boolean = false,
    onToggleFlash: () -> Unit = {},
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

            ContentState.CAMERA -> {
                if (flashAvailable) {
                    IconButton(onClick = onToggleFlash) {
                        Icon(
                            imageVector = if (flashOn) Icons.Outlined.FlashOn
                            else Icons.Outlined.FlashOff,
                            contentDescription = stringResource(
                                if (flashOn) R.string.turn_flash_off else R.string.turn_flash_on
                            )
                        )
                    }
                } else {
                    // Same width as an icon button, balancing the right-hand button so the refresh
                    // button stays centered.
                    Spacer(Modifier.minimumInteractiveComponentSize())
                }
            }
        }
        Spacer(Modifier.weight(1f))
        RefreshButton(
            lastUpdated = lastUpdated,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh
        )
        Spacer(Modifier.weight(1f))
        when (contentState) {
            ContentState.CALCULATOR ->
                IconButton(onClick = onOpenCamera) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = stringResource(R.string.open_camera)
                    )
                }

            ContentState.CAMERA ->
                IconButton(onClick = onOpenCalculator) {
                    Icon(
                        imageVector = Icons.Outlined.Dialpad,
                        contentDescription = stringResource(R.string.open_calculator)
                    )
                }
        }
    }
}

/** Refresh icon paired with the time the currency data was last refreshed. */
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
    val description = stringResource(R.string.refresh_currency_data)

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

    OutlinedPillButton(
        onClick = onRefresh,
        enabled = !isRefreshing,
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        modifier = Modifier.semantics { contentDescription = description }
    ) {
        Icon(
            imageVector = Icons.Default.Refresh,
            contentDescription = null,
            modifier = Modifier
                .size(ButtonDefaults.IconSize)
                .graphicsLayer { rotationZ = rotation.value }
        )
        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
        Text(text = label, style = MaterialTheme.typography.labelLarge)
    }
}

/**
 * Transparent button with fully rounded (pill) ends and a thin border in the theme's outline
 * color. Shared by the currency buttons and the refresh button.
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
            AppBar(title = "Camverter", textColor = Color.White)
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
                    onOpenCamera = {},
                    onOpenCalculator = {},
                    lastUpdated = Date(),
                    isRefreshing = false,
                    flashAvailable = true,
                    flashOn = false,
                    onRefresh = {}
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
                onOpenCamera = {},
                onOpenCalculator = {},
                lastUpdated = Date(),
                isRefreshing = false,
                onRefresh = {}
            )
        }
    )
}