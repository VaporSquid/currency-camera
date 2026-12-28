package com.vaporsquid.currencycamera.ui.settings

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.pm.PackageInfoCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaporsquid.currencycamera.data.CurrencyRepository
import com.vaporsquid.currencycamera.data.prefs.SettingsRepository
import com.vaporsquid.currencycamera.data.remote.FetchCurrencyDataTask
import com.vaporsquid.currencycamera.model.ContentState
import com.vaporsquid.currencycamera.model.NumberStyle
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.util.Date

/**
 * ViewModel for the settings screen.
 *
 * @param settingsRepository Stores the user's choices.
 * @param fetchCurrencyDataTask Refreshes the currency data on request.
 * @param currencyRepository Source of the last refresh time.
 * @param application For reading the app version.
 */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val fetchCurrencyDataTask: FetchCurrencyDataTask,
    currencyRepository: CurrencyRepository,
    application: Application,
) : ViewModel() {

    /** The theme choice: true for dark, false for light, null to follow the system. */
    val darkMode: StateFlow<Boolean?> = settingsRepository.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** The screen the app opens on. */
    val startupScreen: StateFlow<ContentState> = settingsRepository.startupScreenFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContentState.CAMERA)

    /** How amounts are written. */
    val numberStyle: StateFlow<NumberStyle> = settingsRepository.numberStyleFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NumberStyle.SYSTEM)

    /** When the currency data was last refreshed, or null if none has been stored yet. */
    val lastUpdated: StateFlow<Date?> = currencyRepository.observeLastUpdated()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** True while the currency data is being refreshed. */
    val isRefreshing: StateFlow<Boolean> = fetchCurrencyDataTask.isRefreshing

    /** The app's version name and code, e.g. "1.0 (1)"; empty if it can't be read. */
    val appVersion: String = readAppVersion(application)

    /** Switches to dark mode ([dark] true), light mode (false) or the system theme (null). */
    fun setDarkMode(dark: Boolean?) = settingsRepository.setDarkMode(dark)

    /** Saves the screen the app opens on. Doesn't change what's shown now. */
    fun setStartupScreen(screen: ContentState) = settingsRepository.setStartupScreen(screen)

    /** Saves how amounts are written; prices and the calculator update straight away. */
    fun setNumberStyle(style: NumberStyle) = settingsRepository.setNumberStyle(style)

    /** Fetches the latest rates from the server. */
    fun refreshCurrencyData() = fetchCurrencyDataTask.run()

    private companion object {
        fun readAppVersion(context: Context): String = runCatching {
            val packageManager = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(context.packageName, 0)
            }
            "${info.versionName} (${PackageInfoCompat.getLongVersionCode(info)})"
        }.getOrDefault("")
    }
}
