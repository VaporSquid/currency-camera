package com.vaporsquid.currencycamera.ui.appframe

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaporsquid.currencycamera.R
import com.vaporsquid.currencycamera.model.ContentState
import com.vaporsquid.currencycamera.ui.CAMERA_CONTROLS_BACKGROUND_ALPHA
import com.vaporsquid.currencycamera.ui.CurrencyListItemData
import com.vaporsquid.currencycamera.ui.SelectorMode
import com.vaporsquid.currencycamera.ui.settings.SettingsRoute
import com.vaporsquid.currencycamera.ui.calculator.CalculatorRoute
import com.vaporsquid.currencycamera.ui.camera.CameraViewModel
import com.vaporsquid.currencycamera.ui.camera.CameraViewer
import com.vaporsquid.currencycamera.ui.camera.CaptureUiState
import com.vaporsquid.currencycamera.ui.camera.DisplayImage
import com.vaporsquid.currencycamera.ui.camera.LoadingOverlay
import com.vaporsquid.currencycamera.ui.camera.RationaleDialog
import com.vaporsquid.currencycamera.ui.camera.SettingsDialog
import com.vaporsquid.currencycamera.ui.dialog.PermissionStatus
import com.vaporsquid.currencycamera.ui.dialog.rememberPermissionState
import com.vaporsquid.currencycamera.ui.theme.DarkGray
import com.vaporsquid.currencycamera.ui.theme.Dimens
import com.vaporsquid.currencycamera.ui.theme.PreviewTheme
import com.vaporsquid.currencycamera.ui.theme.ScreenPreviews
import com.vaporsquid.currencycamera.ui.theme.ThemePreviews
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import kotlin.math.PI
import kotlin.math.sin
import kotlin.time.Duration.Companion.seconds

private const val SWAP_ANIMATION_MILLIS = 350
private const val CONTENT_FADE_MILLIS = 250
private const val SWAP_MID_SCALE = 0.85f
private const val TOP_SCRIM_ALPHA = 0.5f
private const val TOP_SCRIM_HEIGHT_FACTOR = 2
private const val NAV_SELECTED_ALPHA = 0.16f
private const val NAV_UNSELECTED_ALPHA = 0.6f
private val CAMERA_READY_TIMEOUT = 2.seconds

/**
 * Height of the top bar below the status bar, the same on every tab so the content doesn't jump
 * when switching. Fits the conversion bar (a 56dp pill) with 12dp above and below.
 */
private val APP_BAR_HEIGHT = 80.dp

@Composable
fun AppFrame(
    appFrameViewModel: AppFrameViewModel = koinViewModel(),
    onNavigateToSelectorRoute: (SelectorMode) -> Unit,
    onNavigateToLicenses: () -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit) {

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    // Assume a permission prompt until the camera reports otherwise, so nothing shows over it.
    var cameraPermissionPrompt by remember { mutableStateOf(true) }
    // After switching to the camera, the screen switched from stays up until the camera is ready.
    var heldContent by remember { mutableStateOf<ContentState?>(null) }
    LaunchedEffect(heldContent) {
        if (heldContent != null) {
            delay(CAMERA_READY_TIMEOUT)
            heldContent = null
        }
    }
    // True from leaving the camera until the screen fading in over it covers it completely.
    var cameraLeaving by remember { mutableStateOf(false) }

    with(appFrameViewModel) {
        val currencyConverterState by currencyConverterState.collectAsStateWithLifecycle()
        val shownContent by contentState.collectAsStateWithLifecycle()
        val isRefreshing by isRefreshing.collectAsStateWithLifecycle()
        val darkModeChoice by darkMode.collectAsStateWithLifecycle()
        val currencyDataUnavailable by currencyDataUnavailable.collectAsStateWithLifecycle()
        val downloadingInitialData by downloadingInitialData.collectAsStateWithLifecycle()
        val isDarkTheme = darkModeChoice ?: isSystemInDarkTheme()
        // Show nothing until the startup screen is known, so the wrong one never flashes up.
        val contentState = shownContent ?: return@with
        // The camera is set up behind the previous screen, which stays up until the preview is
        // running, so switching never shows a blank viewfinder.
        val visibleContent = heldContent ?: contentState
        val cameraVisible = visibleContent == ContentState.CAMERA
        val activity = LocalActivity.current
        val switchTo: (ContentState) -> Unit = { destination ->
            if (destination != contentState) {
                keyboard?.hide()
                heldContent = if (destination == ContentState.CAMERA) contentState else null
                if (contentState == ContentState.CAMERA) cameraLeaving = true
                setContentState(destination)
            }
        }

        DisposableEffect(cameraVisible, isDarkTheme, activity) {
            val window = activity?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
            if (cameraVisible) controller?.isAppearanceLightStatusBars = false
            onDispose {
                controller?.isAppearanceLightStatusBars = !isDarkTheme
            }
        }
        AppFrame(
            snackbarHostState = snackbarHostState,
            topBar = {
                // Settings has nothing to convert, so it gets a plain titled toolbar instead of
                // the conversion bar. The two fade between each other along with the content.
                Crossfade(
                    targetState = visibleContent == ContentState.SETTINGS,
                    animationSpec = tween(CONTENT_FADE_MILLIS),
                    label = "topBar"
                ) { settingsShown ->
                    if (settingsShown) {
                        SettingsTopBar()
                    } else {
                        AppBar(
                            modifier = Modifier.padding(horizontal = Dimens.paddingExtraLarge),
                            title = {
                                ConversionBar(
                                    onNavigateToSelectorRoute = onNavigateToSelectorRoute,
                                    fromCurrencyData = currencyConverterState.fromCurrency,
                                    toCurrencyData = currencyConverterState.toCurrencyData,
                                    onSwapCurrencies = ::swapCurrencies
                                )
                            }
                        )
                    }
                }
            },
            bottomBar = {
                AppNavigationBar(selected = contentState, onSelect = switchTo)
            }
        ) { contentPadding ->
            // The calculator and settings fade in and out over the camera. The camera stays
            // composed while a screen fades in over it, so it doesn't vanish before it's covered.
            val calculatorVisibility = remember {
                MutableTransitionState(visibleContent == ContentState.CALCULATOR)
            }
            calculatorVisibility.targetState = visibleContent == ContentState.CALCULATOR
            val settingsVisibility = remember {
                MutableTransitionState(visibleContent == ContentState.SETTINGS)
            }
            settingsVisibility.targetState = visibleContent == ContentState.SETTINGS
            val transitionsDone = calculatorVisibility.isIdle && settingsVisibility.isIdle
            LaunchedEffect(transitionsDone) { if (transitionsDone) cameraLeaving = false }
            if (contentState == ContentState.CAMERA || cameraLeaving) {
                val returnToCalculator = { switchTo(ContentState.CALCULATOR) }
                CaptureRoute(
                    topBarHeight = contentPadding.calculateTopPadding(),
                    modifier = Modifier.fillMaxSize(),
                    snackbarHostState = snackbarHostState,
                    coroutineScope = scope,
                    onBack = returnToCalculator,
                    onClose = returnToCalculator,
                    onPermissionPromptChange = { cameraPermissionPrompt = it },
                    onReady = { heldContent = null }
                )
            }
            AnimatedVisibility(
                visibleState = calculatorVisibility,
                enter = fadeIn(tween(CONTENT_FADE_MILLIS)),
                exit = fadeOut(tween(CONTENT_FADE_MILLIS)),
                label = "calculatorVisibility"
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(top = contentPadding.calculateTopPadding())
                ) {
                    CalculatorRoute(
                        fromSymbol = currencyConverterState.fromCurrency.currencySymbol,
                        toSymbol = currencyConverterState.toCurrencyData.currencySymbol,
                        fromName = currencyConverterState.fromCurrency.name,
                        fromIsoCode = currencyConverterState.fromCurrency.isoCode,
                        toIsoCode = currencyConverterState.toCurrencyData.isoCode,
                        toName = currencyConverterState.toCurrencyData.name,
                        contentPadding = PaddingValues(
                            bottom = contentPadding.calculateBottomPadding()
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            AnimatedVisibility(
                visibleState = settingsVisibility,
                enter = fadeIn(tween(CONTENT_FADE_MILLIS)),
                exit = fadeOut(tween(CONTENT_FADE_MILLIS)),
                label = "settingsVisibility"
            ) {
                SettingsRoute(
                    contentPadding = PaddingValues(top = contentPadding.calculateTopPadding()),
                    onOpenLicenses = onNavigateToLicenses
                )
            }
        }
        // The currency data dialogs wait until any camera permission dialog is gone.
        val permissionPromptShown = contentState == ContentState.CAMERA && cameraPermissionPrompt
        if (!permissionPromptShown) {
            if (currencyDataUnavailable) {
                CurrencyDataErrorDialog(
                    retrying = isRefreshing,
                    onRetry = ::refreshCurrencyData,
                    onClose = onClose
                )
            } else if (downloadingInitialData) {
                DownloadingCurrencyDataDialog()
            }
        }
    }
}

/**
 * Shown while the first currency data is downloaded, since nothing can be converted until it
 * arrives. It can't be dismissed; it goes away when the download finishes, or is replaced by
 * [CurrencyDataErrorDialog] if it fails.
 */
@Composable
fun DownloadingCurrencyDataDialog() {
    BasicAlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            shape = AlertDialogDefaults.shape,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation
        ) {
            Row(
                modifier = Modifier.padding(Dimens.paddingHuge),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.paddingHuge)
            ) {
                CircularProgressIndicator()
                Text(
                    text = stringResource(R.string.downloading_currency_data),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}

/**
 * Shown when there's no currency data and it couldn't be downloaded. It can't be dismissed: the
 * only ways out are a successful [onRetry] (which removes the dialog) or [onClose].
 *
 * @param retrying True while a retry is running; the retry button is disabled meanwhile.
 */
@Composable
fun CurrencyDataErrorDialog(
    retrying: Boolean,
    onRetry: () -> Unit,
    onClose: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        icon = { Icon(Icons.Outlined.CloudOff, contentDescription = null) },
        title = { Text(stringResource(R.string.currency_data_error_title)) },
        text = { Text(stringResource(R.string.currency_data_error_message)) },
        confirmButton = {
            TextButton(onClick = onRetry, enabled = !retrying) {
                Text(stringResource(if (retrying) R.string.retrying else R.string.retry))
            }
        },
        dismissButton = {
            TextButton(onClick = onClose) { Text(stringResource(R.string.close_app)) }
        }
    )
}

/** The settings screen's toolbar: "Settings" centered, below the status bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsTopBar(modifier: Modifier = Modifier) {
    CenterAlignedTopAppBar(
        title = { Text(stringResource(R.string.settings)) },
        modifier = modifier,
        expandedHeight = APP_BAR_HEIGHT,
        colors = TopAppBarDefaults.topAppBarColors(),
    )
}

/** Top bar below the status bar, with [title] (the conversion bar in the app) filling its width. */
@Composable
fun AppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(APP_BAR_HEIGHT)
            .padding(horizontal = Dimens.paddingMedium),
        contentAlignment = Alignment.Center
    ) {
        title()
    }
}

@Composable
fun CaptureRoute(
    topBarHeight: Dp,
    modifier: Modifier = Modifier,
    controlsVisible: Boolean = true,
    viewModel: CameraViewModel = koinViewModel(),
    snackbarHostState: SnackbarHostState,
    coroutineScope: CoroutineScope,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onPermissionPromptChange: (shown: Boolean) -> Unit = {},
    onReady: () -> Unit = {},
) {
    val [status, requestPermission] = rememberPermissionState(Manifest.permission.CAMERA)
    val currentOnReady by rememberUpdatedState(onReady)
    // Without permission there's no preview to wait for; the permission dialogs show at once.
    LaunchedEffect(status) { if (status != PermissionStatus.Granted) currentOnReady() }
    // Reports whether a permission dialog (the system one, or the rationale / settings one) is up.
    val currentOnPermissionPromptChange by rememberUpdatedState(onPermissionPromptChange)
    LaunchedEffect(status) { currentOnPermissionPromptChange(status != PermissionStatus.Granted) }
    DisposableEffect(Unit) { onDispose { currentOnPermissionPromptChange(true) } }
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
                val resources = LocalResources.current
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
                            onPreviewReady = { currentOnReady() },
                            controlsVisible = controlsVisible,
                            flashAvailable = hasFlashUnit,
                            flashOn = torchEnabled,
                            onToggleFlash = ::toggleTorch,
                        )
                    } else if (state is CaptureUiState.Viewer) {
                        // A captured image is ready to show straight away.
                        LaunchedEffect(Unit) { currentOnReady() }
                        val viewerState = state as CaptureUiState.Viewer
                        DisplayImage(
                            coroutineScope = coroutineScope,
                            capturedImage = viewerState.image,
                            overlays = viewerState.overlays,
                            snackbarHostState = snackbarHostState,
                            setOverlayHidden = ::setOverlayHidden,
                            processing = viewerState.processing,
                            topInset = topBarHeight,
                            onClose = ::clearCapturedImage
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
                            val messageRes = errorMsg
                            if (messageRes != null) {
                                // The snackbar is shown in the app frame's scope, so it carries
                                // on regardless; clear the error now so returning to the camera
                                // later doesn't show it again.
                                val message = resources.getString(messageRes)
                                errorShown(messageRes)
                                coroutineScope.launch {
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    snackbarHostState.showSnackbar(
                                        message = message,
                                        duration = SnackbarDuration.Short
                                    )
                                }
                            }
                        }
                    }
                    // Back first undoes the current capture (cancels processing, or dismisses
                    // the captured image). On the live viewfinder, back is left to the system
                    // (leaves the app), the same as on the calculator.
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
    bottomBar: @Composable () -> Unit = {},
    actionButton: @Composable () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    content: @Composable BoxScope.(contentPadding: PaddingValues) -> Unit
) {
    val layoutDirection = LocalLayoutDirection.current
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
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
            bottomBar()
        },
    )
}

/**
 * Bottom navigation between the camera, the calculator and settings, drawn straight on the
 * screen's background. The selected destination sits in a pill-shaped highlight. Pads itself
 * above the system navigation bar.
 */
@Composable
fun AppNavigationBar(
    selected: ContentState,
    onSelect: (ContentState) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .selectableGroup()
            .padding(horizontal = Dimens.paddingLarge, vertical = Dimens.paddingLarge),
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavigationPill(
            icon = Icons.Outlined.PhotoCamera,
            label = stringResource(R.string.nav_camera),
            selected = selected == ContentState.CAMERA,
            onClick = { onSelect(ContentState.CAMERA) },
            modifier = Modifier.weight(1f)
        )
        NavigationPill(
            icon = Icons.Outlined.Dialpad,
            label = stringResource(R.string.nav_calculator),
            selected = selected == ContentState.CALCULATOR,
            onClick = { onSelect(ContentState.CALCULATOR) },
            modifier = Modifier.weight(1f)
        )
        NavigationPill(
            icon = Icons.Outlined.Settings,
            label = stringResource(R.string.settings),
            selected = selected == ContentState.SETTINGS,
            onClick = { onSelect(ContentState.SETTINGS) },
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * One [AppNavigationBar] item: icon above a small label. When selected, the icon sits in a pill
 * highlight. The whole item is tappable; the press ripple shows on the icon's pill. A [Role.Tab]
 * item is a selectable destination; any other role is a plain clickable action.
 */
@Composable
private fun NavigationPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    role: Role = Role.Tab,
) {
    val highlight by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onBackground.copy(alpha = NAV_SELECTED_ALPHA)
        else Color.Transparent,
        label = "navHighlight"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onBackground
        else MaterialTheme.colorScheme.onBackground.copy(alpha = NAV_UNSELECTED_ALPHA),
        label = "navContent"
    )
    val interactionSource = remember { MutableInteractionSource() }
    Column(
        modifier = modifier.then(
            if (role == Role.Tab) {
                Modifier.selectable(
                    selected = selected,
                    interactionSource = interactionSource,
                    indication = null,
                    role = role,
                    onClick = onClick
                )
            } else {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = role,
                    onClick = onClick
                )
            }
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Dimens.paddingSmall)
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(highlight)
                .indication(interactionSource, ripple())
                .padding(horizontal = Dimens.paddingExtraLarge, vertical = Dimens.paddingSmall),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = contentColor)
        }
        Text(
            text = label,
            color = contentColor,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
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
    contentPadding: PaddingValues = PaddingValues(horizontal = Dimens.paddingMedium),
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

/** The currency pair last shown by [ConversionBar], used to detect a swap. */
private class ShownPair(var from: String, var to: String)

/**
 * The from/to currency buttons with a swap button between them, on a translucent pill so it
 * stays readable over the camera feed.
 *
 * When the pair is swapped, the two buttons slide past each other into their new places and
 * the swap icon spins half a turn.
 */
@Composable
fun ConversionBar(
    modifier: Modifier = Modifier,
    fromCurrencyData: CurrencyListItemData,
    toCurrencyData: CurrencyListItemData,
    onSwapCurrencies: () -> Unit,
    onNavigateToSelectorRoute: (SelectorMode) -> Unit
) {
    val fromIso = fromCurrencyData.isoCode
    val toIso = toCurrencyData.isoCode
    val shown = remember { ShownPair(fromIso, toIso) }
    // 1 = each button still drawn at the other's slot, 0 = at rest. Created per pair so a swapped
    // pair starts at 1 on its very first frame, with no flash of the end state.
    val swapProgress = remember(fromIso, toIso) {
        val swapped = fromIso != toIso && fromIso == shown.to && toIso == shown.from
        Animatable(if (swapped) 1f else 0f)
    }
    SideEffect {
        shown.from = fromIso
        shown.to = toIso
    }
    LaunchedEffect(swapProgress) {
        swapProgress.animateTo(0f, tween(SWAP_ANIMATION_MILLIS, easing = FastOutSlowInEasing))
    }
    // Where each button sits in the row, so each can be drawn offset into the other's slot.
    var fromX by remember { mutableFloatStateOf(0f) }
    var toX by remember { mutableFloatStateOf(0f) }

    // Read only inside graphicsLayer, so the animation redraws without recomposing.
    fun Modifier.swapOffset(towardOtherSlot: () -> Float) = graphicsLayer {
        val p = swapProgress.value
        translationX = towardOtherSlot() * p
        // Shrink a little mid-swap, as the buttons cross.
        val scale = 1f - (1f - SWAP_MID_SCALE) * sin(PI * p).toFloat()
        scaleX = scale
        scaleY = scale
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = CAMERA_CONTROLS_BACKGROUND_ALPHA),
                CircleShape
            )
            .padding(horizontal = Dimens.paddingMedium, vertical = Dimens.paddingSmall),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CurrencyButton(
            modifier = Modifier
                .weight(1f)
                .onPlaced { fromX = it.positionInParent().x }
                .swapOffset { toX - fromX },
            onClick = { onNavigateToSelectorRoute(SelectorMode.FROM) },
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
            modifier = Modifier
                .weight(1f)
                .onPlaced { toX = it.positionInParent().x }
                .swapOffset { fromX - toX },
            onClick = { onNavigateToSelectorRoute(SelectorMode.TO) },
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val PreviewFromCurrency = CurrencyListItemData("JPY", "Japanese Yen", "¥")
private val PreviewToCurrency = CurrencyListItemData("USD", "US Dollar", "$")

@Composable
private fun PreviewAppFrame(contentState: ContentState) {
    val isCamera = contentState == ContentState.CAMERA
    PreviewTheme {
        AppFrame(
            topBar = {
                if (contentState == ContentState.SETTINGS) {
                    SettingsTopBar()
                } else {
                    AppBar(
                        title = {
                            ConversionBar(
                                fromCurrencyData = PreviewFromCurrency,
                                toCurrencyData = PreviewToCurrency,
                                onSwapCurrencies = {},
                                onNavigateToSelectorRoute = {}
                            )
                        }
                    )
                }
            },
            bottomBar = {
                AppNavigationBar(selected = contentState, onSelect = {})
            }
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(if (isCamera) Color.DarkGray else MaterialTheme.colorScheme.background)
            )
        }
    }
}

@ScreenPreviews
@Composable
private fun AppFrameCameraPreview() {
    PreviewAppFrame(contentState = ContentState.CAMERA)
}

@ScreenPreviews
@Composable
private fun AppFrameCalculatorPreview() {
    PreviewAppFrame(contentState = ContentState.CALCULATOR)
}

@ScreenPreviews
@Composable
private fun AppFrameSettingsPreview() {
    PreviewAppFrame(contentState = ContentState.SETTINGS)
}

@ThemePreviews
@Composable
private fun AppNavigationBarPreview() {
    PreviewTheme {
        Column {
            AppNavigationBar(selected = ContentState.CAMERA, onSelect = {})
            AppNavigationBar(selected = ContentState.CALCULATOR, onSelect = {})
            AppNavigationBar(selected = ContentState.SETTINGS, onSelect = {})
        }
    }
}

@ThemePreviews
@Composable
private fun ConversionBarPreview() {
    PreviewTheme {
        Column(
            modifier = Modifier.padding(Dimens.paddingMedium),
            verticalArrangement = Arrangement.spacedBy(Dimens.paddingMedium)
        ) {
            ConversionBar(
                fromCurrencyData = PreviewFromCurrency,
                toCurrencyData = PreviewToCurrency,
                onSwapCurrencies = {},
                onNavigateToSelectorRoute = {}
            )
            ConversionBar(
                fromCurrencyData = CurrencyListItemData("STD", "Sao Tome and Principe Dobra", "Db"),
                toCurrencyData = CurrencyListItemData("CHF", "Swiss Franc", "CHF"),
                onSwapCurrencies = {},
                onNavigateToSelectorRoute = {}
            )
        }
    }
}