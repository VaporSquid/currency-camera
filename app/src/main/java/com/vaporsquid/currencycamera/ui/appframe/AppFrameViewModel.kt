package com.vaporsquid.currencycamera.ui.appframe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaporsquid.currencycamera.data.CurrencyRepository
import com.vaporsquid.currencycamera.data.prefs.SessionRepository
import com.vaporsquid.currencycamera.data.prefs.SettingsRepository
import com.vaporsquid.currencycamera.data.remote.FetchCurrencyDataTask
import com.vaporsquid.currencycamera.model.ContentState
import com.vaporsquid.currencycamera.ui.CurrencyListItemData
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

/**
 * ViewModel for the app frame that hosts the camera, calculator and settings content. Owns the
 * selected currency pair and which content is shown. The settings themselves are edited through
 * [com.vaporsquid.currencycamera.ui.settings.SettingsViewModel].
 *
 * @param sessionRepository Source of the selected currencies; also used to swap them.
 * @param settingsRepository Source of the theme choice and the screen the app opens on.
 * @param fetchCurrencyDataTask Refreshes currency data from the remote API.
 * @param currencyRepository Source of the stored currencies.
 */
class AppFrameViewModel (
    private val sessionRepository: SessionRepository,
    private val settingsRepository: SettingsRepository,
    private val fetchCurrencyDataTask: FetchCurrencyDataTask,
    currencyRepository: CurrencyRepository,
): ViewModel() {

    /** True while the currency data is being refreshed. */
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

    /** The user's theme choice: true for dark, false for light, null to follow the system. */
    val darkMode: StateFlow<Boolean?> = settingsRepository.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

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
