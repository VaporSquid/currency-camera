package com.devsquid.convertercamera.ui.appframe

import android.Manifest
import android.content.Context
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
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
private const val NAV_SELECTED_ALPHA = 0.16f
private const val NAV_UNSELECTED_ALPHA = 0.6f
private const val CAMERA_CONTROLS_BACKGROUND_ALPHA = 0.8f
/** Width of a Material icon button; the top bar reserves this much on each side. */
private val ICON_SLOT_WIDTH = 48.dp

@Composable
fun AppFrame(
    appFrameViewModel: AppFrameViewModel = koinViewModel(),
    onNavigateToSelectorRoute: (Int) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit) {

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    // True while the camera shows a captured or picked image rather than the live viewfinder.
    var viewingImage by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    with(appFrameViewModel) {
        val currencyConverterState by currencyConverterState.collectAsStateWithLifecycle()
        val contentState by contentState.collectAsStateWithLifecycle()
        val lastUpdated by lastUpdated.collectAsStateWithLifecycle()
        val isRefreshing by isRefreshing.collectAsStateWithLifecycle()
        val darkModeChoice by darkMode.collectAsStateWithLifecycle()
        val isDarkTheme = darkModeChoice ?: isSystemInDarkTheme()
        val isCalculator = contentState == ContentState.CALCULATOR

        val activity = LocalActivity.current
        DisposableEffect(isCalculator, isDarkTheme, activity) {
            val window = activity?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
            if (!isCalculator) controller?.isAppearanceLightStatusBars = false
            onDispose {
                controller?.isAppearanceLightStatusBars = !isDarkTheme
            }
        }
        val navigateTo: (ContentState) -> Unit = { destination ->
            if (destination != contentState) {
                keyboard?.hide()
                setContentState(destination)
            }
        }
        val navigationBar: @Composable () -> Unit = {
            AppNavigationBar(selected = contentState, onSelect = navigateTo)
        }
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
                AppBar(
                    title = { conversionBar() },
                    textColor =
                        if (contentState == ContentState.CAMERA) Color.White
                        else MaterialTheme.colorScheme.onBackground,
                    navigationIcon = {
                        if (!isCalculator && viewingImage) {
                            IconButton(onClick = { backDispatcher?.onBackPressed() }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.back)
                                )
                            }
                        }
                    },
                ) {
                    SettingsButton(onClick = { showSettings = true })
                }
            },
            bottomBar = {
                navigationBar()
            }
        ) { contentPadding ->
            when (contentState) {
                ContentState.CALCULATOR -> {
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
                ContentState.CAMERA -> {
                    val returnToCalculator = { setContentState(ContentState.CALCULATOR) }
                    CaptureRoute(
                        topBarHeight = contentPadding.calculateTopPadding(),
                        modifier = Modifier.fillMaxSize(),
                        snackbarHostState = snackbarHostState,
                        coroutineScope = scope,
                        onBack = returnToCalculator,
                        onClose = returnToCalculator,
                        onViewingImageChange = { viewingImage = it }
                    )
                }
            }
        }
        if (showSettings) {
            SettingsSheet(
                dark = isDarkTheme,
                onDarkChange = ::setDarkMode,
                lastUpdated = lastUpdated,
                isRefreshing = isRefreshing,
                onRefresh = ::refreshCurrencyData,
                onDismiss = { showSettings = false }
            )
        }
    }
}

/** Top bar button (Tune icon) that opens the [SettingsSheet]. */
@Composable
fun SettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = Icons.Filled.Tune,
            contentDescription = stringResource(R.string.settings)
        )
    }
}

/**
 * Modal bottom sheet with the dark mode switch and the currency data refresh.
 *
 * @param dark Whether dark mode is currently shown.
 * @param onDarkChange Called with true to switch to dark mode, false for light mode.
 * @param onDismiss Called when the sheet is swiped away or the scrim is tapped.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    dark: Boolean,
    onDarkChange: (Boolean) -> Unit,
    lastUpdated: Date?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        SettingsContent(
            dark = dark,
            onDarkChange = onDarkChange,
            lastUpdated = lastUpdated,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh
        )
    }
}

@Composable
private fun SettingsContent(
    dark: Boolean,
    onDarkChange: (Boolean) -> Unit,
    lastUpdated: Date?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(bottom = Dimens.paddingLarge)
    ) {
        ListItem(
            headlineContent = { Text(stringResource(R.string.dark_mode)) },
            leadingContent = {
                Icon(
                    imageVector = if (dark) Icons.Filled.DarkMode else Icons.Filled.LightMode,
                    contentDescription = null
                )
            },
            trailingContent = { Switch(checked = dark, onCheckedChange = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            modifier = Modifier.toggleable(
                value = dark,
                role = Role.Switch,
                onValueChange = onDarkChange
            )
        )
        RefreshRow(lastUpdated = lastUpdated, isRefreshing = isRefreshing, onRefresh = onRefresh)
    }
}

/**
 * Top bar below the status bar: an optional [navigationIcon] on the left, [title] filling the
 * middle (the conversion bar in the app) and [actions] on the right. The icons use [textColor]
 * as their content color. Both sides reserve at least one icon button's width, so the title
 * stays centered when there's no navigation icon.
 */
@Composable
fun AppBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onBackground,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = Dimens.paddingMedium, vertical = Dimens.paddingLarge),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CompositionLocalProvider(LocalContentColor provides textColor) {
            Box(Modifier.widthIn(min = ICON_SLOT_WIDTH), contentAlignment = Alignment.Center) {
                navigationIcon()
            }
        }
        // Outside the provider: the title draws its own background, so keeps its own colors.
        Box(Modifier.weight(1f)) { title() }
        CompositionLocalProvider(LocalContentColor provides textColor) {
            Row(
                modifier = Modifier.widthIn(min = ICON_SLOT_WIDTH),
                horizontalArrangement = Arrangement.Center,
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
    onClose: () -> Unit,
    /** Called with true while an image is shown instead of the viewfinder, false otherwise. */
    onViewingImageChange: (Boolean) -> Unit = {},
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
                val viewingImage = state is CaptureUiState.Viewer
                LaunchedEffect(viewingImage) { onViewingImageChange(viewingImage) }
                DisposableEffect(Unit) { onDispose { onViewingImageChange(false) } }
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
                            setOverlayHidden = ::setOverlayHidden,
                            processing = viewerState.processing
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
                            if (errorMsg.isNotEmpty()) {
                                // The snackbar is shown in the app frame's scope, so it carries
                                // on regardless; clear the error now so returning to the camera
                                // later doesn't show it again.
                                val message = errorMsg
                                errorShown(message)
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
    bottomBar: @Composable ColumnScope.() -> Unit = {},
    bottomBarAboveKeyboard: Boolean = false,
    actionButton: @Composable () -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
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
            Column(modifier = Modifier.fillMaxWidth()) {
                bottomBar()
            }
        },
    )
}

/**
 * Bottom navigation between the calculator and the camera, drawn straight on the screen's
 * background. The selected destination sits in a pill-shaped highlight. Pads itself above the
 * system navigation bar.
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
            .padding(horizontal = Dimens.paddingLarge, vertical = Dimens.paddingMedium),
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
    }
}

/**
 * One [AppNavigationBar] destination: icon above a small label. When selected, the icon sits in
 * a pill highlight. The whole item is tappable; the press ripple shows on the icon's pill.
 */
@Composable
private fun NavigationPill(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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
        modifier = modifier.selectable(
            selected = selected,
            interactionSource = interactionSource,
            indication = null,
            role = Role.Tab,
            onClick = onClick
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
 * Settings row that refreshes the currency data, with the last-refresh time below. The icon
 * spins while refreshing.
 */
@Composable
private fun RefreshRow(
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

    ListItem(
        headlineContent = { Text(stringResource(R.string.refresh_currency_data)) },
        supportingContent = { Text(label) },
        leadingContent = {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.graphicsLayer { rotationZ = rotation.value }
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(
            enabled = !isRefreshing,
            role = Role.Button,
            onClick = onRefresh
        )
    )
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

/**
 * The from/to currency buttons with a swap button between them, on a translucent pill so it
 * stays readable over the camera feed.
 */
@Composable
fun ConversionBar(
    modifier: Modifier = Modifier,
    fromCurrencyData: CurrencyListItemData,
    toCurrencyData: CurrencyListItemData,
    onSwapCurrencies: () -> Unit,
    onNavigateToSelectorRoute: (Int) -> Unit
) {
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


@Preview
@Composable
fun Preview() {
    AppFrame(
        topBar = {
            AppBar(
                title = {
                    ConversionBar(
                        fromCurrencyData = CurrencyListItemData("YEN", "Japanese Yen"),
                        toCurrencyData = CurrencyListItemData("USD", "United States Dollar"),
                        onSwapCurrencies = {},
                        onNavigateToSelectorRoute = {}
                    )
                },
                textColor = Color.White,
            ) {
                SettingsButton(onClick = {})
            }
        },
        content = {
            Box(Modifier.background(Color.Gray).fillMaxSize())
        },
        bottomBar = {
            AppNavigationBar(selected = ContentState.CAMERA, onSelect = {})
        }
    )
}

@Preview
@Composable
fun PreviewSettings() {
    SettingsContent(
        dark = false,
        onDarkChange = {},
        lastUpdated = Date(),
        isRefreshing = false,
        onRefresh = {}
    )
}

@Preview
@Composable
fun PreviewDisplayImage() {
    AppFrame(
        topBar = {
            AppBar(
                title = {
                    ConversionBar(
                        fromCurrencyData = CurrencyListItemData("YEN", "Japanese Yen"),
                        toCurrencyData = CurrencyListItemData("USD", "United States Dollar"),
                        onSwapCurrencies = {},
                        onNavigateToSelectorRoute = {}
                    )
                }
            )
        },
        content = {},
        bottomBar = {
            AppNavigationBar(selected = ContentState.CALCULATOR, onSelect = {})
        }
    )
}