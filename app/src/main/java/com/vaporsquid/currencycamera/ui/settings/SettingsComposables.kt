package com.vaporsquid.currencycamera.ui.settings

import android.content.Context
import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaporsquid.currencycamera.EXCHANGE_RATES_SOURCE_URL
import com.vaporsquid.currencycamera.PRIVACY_POLICY_URL
import com.vaporsquid.currencycamera.R
import com.vaporsquid.currencycamera.data.prefs.SettingsRepository
import com.vaporsquid.currencycamera.model.ContentState
import com.vaporsquid.currencycamera.model.NumberStyle
import com.vaporsquid.currencycamera.ui.theme.Dimens
import com.vaporsquid.currencycamera.ui.theme.PreviewTheme
import com.vaporsquid.currencycamera.ui.theme.ThemePreviews
import org.koin.androidx.compose.koinViewModel
import java.util.Date

private const val FULL_TURN = 360f
private const val REFRESH_SPIN_MILLIS = 800

/**
 * The settings screen, shown as the app frame's Settings tab. Connects [SettingsViewModel] to
 * [SettingsContent].
 *
 * @param contentPadding Space to leave for the app frame's top bar.
 * @param onOpenLicenses Opens the open-source licenses screen.
 */
@Composable
fun SettingsRoute(
    contentPadding: PaddingValues,
    onOpenLicenses: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    with(viewModel) {
        val darkMode by darkMode.collectAsStateWithLifecycle()
        val startupScreen by startupScreen.collectAsStateWithLifecycle()
        val numberStyle by numberStyle.collectAsStateWithLifecycle()
        val lastUpdated by lastUpdated.collectAsStateWithLifecycle()
        val isRefreshing by isRefreshing.collectAsStateWithLifecycle()
        SettingsContent(
            darkMode = darkMode,
            onDarkModeChange = ::setDarkMode,
            startupScreen = startupScreen,
            onStartupScreenChange = ::setStartupScreen,
            numberStyle = numberStyle,
            onNumberStyleChange = ::setNumberStyle,
            lastUpdated = lastUpdated,
            isRefreshing = isRefreshing,
            onRefresh = ::refreshCurrencyData,
            onOpenLicenses = onOpenLicenses,
            version = appVersion,
            contentPadding = contentPadding,
            modifier = modifier,
        )
    }
}

/**
 * The settings list, without any state of its own.
 *
 * @param version The app version shown at the bottom, e.g. "1.0 (1)".
 */
@Composable
fun SettingsContent(
    darkMode: Boolean?,
    onDarkModeChange: (Boolean?) -> Unit,
    startupScreen: ContentState,
    onStartupScreenChange: (ContentState) -> Unit,
    numberStyle: NumberStyle,
    onNumberStyleChange: (NumberStyle) -> Unit,
    lastUpdated: Date?,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onOpenLicenses: () -> Unit,
    version: String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val uriHandler = LocalUriHandler.current
    Column(
        modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(bottom = Dimens.paddingLarge)
    ) {
        SectionHeader(R.string.settings_section_general)
        ChoiceRow(
            title = R.string.dark_mode,
            icon = when (darkMode) {
                null -> Icons.Filled.BrightnessAuto
                true -> Icons.Filled.DarkMode
                false -> Icons.Filled.LightMode
            },
            options = ThemeOptions,
            selected = darkMode,
            onSelect = onDarkModeChange,
        )
        ChoiceRow(
            title = R.string.startup_screen,
            icon = when (startupScreen) {
                ContentState.CALCULATOR -> Icons.Outlined.Dialpad
                else -> Icons.Outlined.PhotoCamera
            },
            options = StartupScreenOptions,
            selected = startupScreen,
            onSelect = onStartupScreenChange,
        )
        ChoiceRow(
            title = R.string.number_format,
            icon = Icons.Outlined.Numbers,
            options = NumberStyleOptions,
            selected = numberStyle,
            onSelect = onNumberStyleChange,
        )

        SectionHeader(R.string.settings_section_currency_data)
        RefreshRow(lastUpdated = lastUpdated, isRefreshing = isRefreshing, onRefresh = onRefresh)

        SectionHeader(R.string.settings_section_about)
        LinkRow(
            title = R.string.exchange_rates_source,
            supporting = stringResource(R.string.exchange_rates_source_detail),
            icon = Icons.Outlined.CurrencyExchange,
            onClick = { uriHandler.openUri(EXCHANGE_RATES_SOURCE_URL) },
        )
        LinkRow(
            title = R.string.privacy_policy,
            icon = Icons.Outlined.PrivacyTip,
            onClick = { uriHandler.openUri(PRIVACY_POLICY_URL) },
        )
        LinkRow(
            title = R.string.open_source_licenses,
            icon = Icons.Outlined.Description,
            onClick = onOpenLicenses,
            external = false,
        )
        ListItem(
            supportingContent = { Text(version) },
            leadingContent = { Icon(Icons.Outlined.Info, contentDescription = null) },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        ) {
            Text(stringResource(R.string.version))
        }
    }
}

/** A small heading above a group of settings. */
@Composable
private fun SectionHeader(@StringRes title: Int) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = Dimens.paddingExtraLarge,
                end = Dimens.paddingExtraLarge,
                top = Dimens.paddingHuge,
                bottom = Dimens.paddingSmall
            )
            .semantics { heading() }
    )
}

private val ThemeOptions = listOf(
    null to R.string.theme_auto,
    true to R.string.theme_dark,
    false to R.string.theme_light,
)

private val StartupScreenOptions = SettingsRepository.STARTUP_SCREENS.map {
    it to if (it == ContentState.CALCULATOR) R.string.nav_calculator else R.string.nav_camera
}

private val NumberStyleOptions = listOf(
    NumberStyle.SYSTEM to R.string.theme_auto,
    NumberStyle.PERIOD_DECIMAL to R.string.number_format_period,
    NumberStyle.COMMA_DECIMAL to R.string.number_format_comma,
)

/**
 * A setting with a few options, shown as a segmented button row under its title.
 *
 * @param options Each option's value and label.
 */
@Composable
private fun <T> ChoiceRow(
    @StringRes title: Int,
    icon: ImageVector,
    options: List<Pair<T, Int>>,
    selected: T,
    onSelect: (T) -> Unit,
) {
    ListItem(
        leadingContent = { Icon(icon, contentDescription = null) },
        supportingContent = {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Dimens.paddingMedium)
            ) {
                options.forEachIndexed { index, [option, label] ->
                    SegmentedButton(
                        selected = selected == option,
                        onClick = { onSelect(option) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        label = { Text(stringResource(label)) }
                    )
                }
            }
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) {
        Text(stringResource(title))
    }
}

/**
 * A tappable settings row.
 *
 * @param external True if it opens a web page, shown with an "opens elsewhere" icon; false for a
 *   screen or action inside the app, shown with an arrow.
 */
@Composable
private fun LinkRow(
    @StringRes title: Int,
    icon: ImageVector,
    onClick: () -> Unit,
    supporting: String? = null,
    external: Boolean = true,
) {
    ListItem(
        onClick = onClick,
        supportingContent = supporting?.let { { Text(it) } },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = {
            Icon(
                imageVector = if (external) Icons.AutoMirrored.Outlined.OpenInNew
                else Icons.AutoMirrored.Outlined.ArrowForward,
                contentDescription = null
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) {
        Text(stringResource(title))
    }
}

/**
 * Settings row that refreshes the currency data, with the last-refresh time below. The icon
 * spins while refreshing.
 */
@Composable
internal fun RefreshRow(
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
        onClick = onRefresh,
        enabled = !isRefreshing,
        supportingContent = { Text(label) },
        leadingContent = {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.graphicsLayer { rotationZ = rotation.value }
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    ) {
        Text(stringResource(R.string.refresh_currency_data))
    }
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

@ThemePreviews
@Composable
private fun SettingsContentPreview() {
    PreviewTheme {
        SettingsContent(
            darkMode = null,
            onDarkModeChange = {},
            startupScreen = ContentState.CAMERA,
            onStartupScreenChange = {},
            numberStyle = NumberStyle.SYSTEM,
            onNumberStyleChange = {},
            lastUpdated = Date(),
            isRefreshing = false,
            onRefresh = {},
            onOpenLicenses = {},
            version = "1.0 (1)",
        )
    }
}

@ThemePreviews
@Composable
private fun RefreshRowStatesPreview() {
    PreviewTheme {
        Column {
            RefreshRow(lastUpdated = Date(), isRefreshing = false, onRefresh = {})
            RefreshRow(
                lastUpdated = Date(System.currentTimeMillis() - 3 * DateUtils.DAY_IN_MILLIS),
                isRefreshing = false,
                onRefresh = {}
            )
            RefreshRow(lastUpdated = null, isRefreshing = false, onRefresh = {})
            RefreshRow(lastUpdated = Date(), isRefreshing = true, onRefresh = {})
        }
    }
}
