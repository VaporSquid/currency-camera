package com.devsquid.convertercamera.ui.appframe

import androidx.lifecycle.ViewModel
import com.devsquid.convertercamera.business.PriceConverter
import com.devsquid.convertercamera.domain.CurrencyRepository
import com.devsquid.convertercamera.remote.FetchCurrencyDataTask
import com.devsquid.convertercamera.ui.CurrencyListItemData
import com.devsquid.convertercamera.ui.camera.CameraViewModel.CurrencyConverterState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Date

/**
 * ViewModel for the app frame that hosts the camera and calculator content. Owns the selected
 * currency pair and which content is shown.
 *
 * @param sessionRepository Source of the selected currencies; also used to swap them.
 * @param viewModelScope Scope the currency observation runs in.
 * @param fetchCurrencyDataTask Refreshes currency data from the remote API.
 * @param currencyRepository Source of the last refresh time.
 */
class AppFrameViewModel (
    viewModelScope: CoroutineScope,
    private val priceConverter: PriceConverter,
    private val fetchCurrencyDataTask: FetchCurrencyDataTask,
    currencyRepository: CurrencyRepository,
): ViewModel() {

    /** When the currency data was last refreshed, or null if none has been stored yet. */
    val lastUpdated: StateFlow<Date?> = currencyRepository.observeLastUpdated()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** True while a refresh from the remote API is running. */
    val isRefreshing: StateFlow<Boolean> = fetchCurrencyDataTask.isRefreshing

    /** Fetches the latest rates from the remote API. */
    fun refreshCurrencyData() = fetchCurrencyDataTask.run()

    private val _currencyConverterState = MutableStateFlow(CurrencyConverterState())

    /** The selected source and target currencies; updated whenever the session changes. */
    val currencyConverterState = _currencyConverterState.asStateFlow()

    private val _contentState = MutableStateFlow(ContentState.CAMERA)

    /** The content currently shown in the frame. Starts as [ContentState.CAMERA]. */
    val contentState = _contentState.asStateFlow()

    /** The user's theme choice: true for dark, false for light, null to follow the system. */
    val darkMode: StateFlow<Boolean?> = priceConverter.sessionRepository.darkMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Switches the app to dark mode ([dark] true) or light mode, and remembers the choice. */
    fun setDarkMode(dark: Boolean) = priceConverter.sessionRepository.setDarkMode(dark)

    /**
     *
     */
    init {
        viewModelScope.launch {
            priceConverter.sessionRepository.currencyDataState.collect { state ->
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
        priceConverter.swapCurrencies()
    }
}

/** The content the app frame can show. */
enum class ContentState {
    CALCULATOR, CAMERA
}