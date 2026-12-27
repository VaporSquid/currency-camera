package com.devsquid.convertercamera.ui.appframe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.devsquid.convertercamera.data.CurrencyRepository
import com.devsquid.convertercamera.data.prefs.SessionRepository
import com.devsquid.convertercamera.data.prefs.SettingsRepository
import com.devsquid.convertercamera.data.remote.FetchCurrencyDataTask
import com.devsquid.convertercamera.model.ContentState
import com.devsquid.convertercamera.ui.CurrencyListItemData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date

/**
 * ViewModel for the app frame that hosts the camera and calculator content. Owns the selected
 * currency pair and which content is shown.
 *
 * @param sessionRepository Source of the selected currencies; also used to swap them.
 * @param settingsRepository Stores the user's theme choice and the screen the app opens on.
 * @param fetchCurrencyDataTask Refreshes currency data from the remote API.
 * @param currencyRepository Source of the stored currencies and their last refresh time.
 */
class AppFrameViewModel (
    private val sessionRepository: SessionRepository,
    private val settingsRepository: SettingsRepository,
    private val fetchCurrencyDataTask: FetchCurrencyDataTask,
    currencyRepository: CurrencyRepository,
): ViewModel() {

    /** When the currency data was last refreshed, or null if none has been stored yet. */
    val lastUpdated: StateFlow<Date?> = currencyRepository.observeLastUpdated()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val isRefreshing: StateFlow<Boolean> = fetchCurrencyDataTask.isRefreshing

    /** Fetches the latest rates from the remote API. */
    fun refreshCurrencyData() = fetchCurrencyDataTask.run()

    private val noCurrencyData = currencyRepository.observeCurrencies().map { it.isEmpty() }

    /**
     * True when there's no currency data stored and the last attempt to fetch it failed, so the
     * app can't convert anything until a fetch succeeds.
     */
    val currencyDataUnavailable: StateFlow<Boolean> = combine(
        noCurrencyData,
        fetchCurrencyDataTask.lastFetchFailed
    ) { empty, failed -> empty && failed }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** True while the first currency data is being downloaded, i.e. nothing is stored yet. */
    val downloadingInitialData: StateFlow<Boolean> = combine(
        noCurrencyData,
        fetchCurrencyDataTask.isRefreshing
    ) { empty, refreshing -> empty && refreshing }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _currencyConverterState = MutableStateFlow(CurrencyConverterState())

    val currencyConverterState = _currencyConverterState.asStateFlow()

    private val _contentState = MutableStateFlow<ContentState?>(null)

    /** The content shown; null until the user's startup screen has been read. */
    val contentState: StateFlow<ContentState?> = _contentState.asStateFlow()

    /** The screen the app opens on. */
    val startupScreen: StateFlow<ContentState> = settingsRepository.startupScreenFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ContentState.CAMERA)

    /** Saves the screen the app opens on. Doesn't change what's shown now. */
    fun setStartupScreen(screen: ContentState) = settingsRepository.setStartupScreen(screen)

    /** The user's theme choice: true for dark, false for light, null to follow the system. */
    val darkMode: StateFlow<Boolean?> = settingsRepository.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Switches the app to dark mode ([dark] true), light mode (false) or the system theme (null),
     * and remembers the choice.
     */
    fun setDarkMode(dark: Boolean?) = settingsRepository.setDarkMode(dark)

    init {
        // Open on the user's chosen screen. Only the first value matters: changing the setting
        // later doesn't switch the screen that's showing.
        viewModelScope.launch {
            val startup = settingsRepository.startupScreenFlow.first()
            _contentState.compareAndSet(null, startup)
        }
        // The periodic refresh only runs with a connection, so fetch now if there's no data yet;
        // a failure here is what shows the error dialog.
        viewModelScope.launch {
            if (currencyRepository.observeCurrencies().first().isEmpty()) refreshCurrencyData()
        }
        viewModelScope.launch {
            sessionRepository.currencyDataState.collect { state ->
                if (state?.fromCurrencyData != null && state.toCurrencyData != null) {
                    _currencyConverterState.update {
                        CurrencyConverterState(
                            fromCurrency = CurrencyListItemData(
                                isoCode = state.fromCurrencyData.isoCode,
                                name = state.fromCurrencyData.name,
                                currencySymbol = state.fromCurrencyData.symbol,
                            ),
                            toCurrencyData = CurrencyListItemData(
                                isoCode = state.toCurrencyData.isoCode,
                                name = state.toCurrencyData.name,
                                currencySymbol = state.toCurrencyData.symbol
                            )
                        )
                    }
                }
            }
        }
    }

    /**
     * Sets the current state of the App Frame content
     *
     * @param contentState  the content to display, Calculator or Camera
     */
    fun setContentState(contentState: ContentState) {
        _contentState.value = contentState
    }

    /**
     * Swaps the active convert from and convert to currencies
     */
    fun swapCurrencies() {
        sessionRepository.swapCurrency()
    }
}

/**
 * The currency pair currently selected for conversion.
 *
 * @property fromCurrency The currency prices are read in (the source currency).
 * @property toCurrencyData The currency prices are converted into (the target currency).
 */
data class CurrencyConverterState(
    val fromCurrency: CurrencyListItemData = CurrencyListItemData(),
    val toCurrencyData: CurrencyListItemData = CurrencyListItemData()
)
