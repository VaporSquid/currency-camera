package com.vaporsquid.currencycamera.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.vaporsquid.currencycamera.FROM_CURRENCY_ISO
import com.vaporsquid.currencycamera.TO_CURRENCY_ISO
import com.vaporsquid.currencycamera.data.CurrencyRepository
import com.vaporsquid.currencycamera.model.CurrencyDataState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.math.BigDecimal

/**
 * The selected currency pair and its rates. App settings, such as the theme and recent
 * currencies, are in [SettingsRepository].
 */
class SessionRepository(
    currencyRepository: CurrencyRepository,
    private val appScope: CoroutineScope,
    private val dataStore: DataStore<Preferences>
) {
    /** The saved currency pair. DataStore is the only copy, so a change can't be lost to a stale read. */
    private val savedSession: Flow<SessionState> = dataStore.data
        .map { it.toSessionState() }
        .distinctUntilChanged()

    /** The selected currency pair; the defaults until the saved pair has been read. */
    val sessionState: StateFlow<SessionState> =
        savedSession.stateIn(appScope, SharingStarted.Eagerly, SessionState())

    /** The selected currencies and their rates, or null until both are known. */
    val currencyDataState: StateFlow<CurrencyDataState?> =
        // Built from the saved pair rather than [sessionState], so the default pair's rates are never shown.
        combine(currencyRepository.observeCurrencies(), savedSession) { rates, session ->
            val fromCurrency = rates[session.fromCurrencyISO]
            val toCurrency = rates[session.toCurrencyISO]
            if (fromCurrency != null && toCurrency != null) {
                CurrencyDataState(fromCurrencyData = fromCurrency, toCurrencyData = toCurrency)
            } else null
        }.stateIn(appScope, SharingStarted.Eagerly, null)

    /** Reads the saved currency pair, using the [SessionState] defaults for any code not saved yet. */
    private fun Preferences.toSessionState(): SessionState {
        val defaults = SessionState()
        return SessionState(
            fromCurrencyISO = this[FROM_CURRENCY_ISO] ?: defaults.fromCurrencyISO,
            toCurrencyISO = this[TO_CURRENCY_ISO] ?: defaults.toCurrencyISO,
        )
    }

    /**
     * Applies [block] to the saved pair inside a single DataStore transaction, so it always sees
     * the latest pair, even if the saved one hasn't been loaded into [sessionState] yet.
     */
    private fun updateSession(block: (SessionState) -> SessionState) {
        appScope.launch {
            dataStore.edit { prefs: MutablePreferences ->
                val updated = block(prefs.toSessionState())
                prefs[FROM_CURRENCY_ISO] = updated.fromCurrencyISO
                prefs[TO_CURRENCY_ISO] = updated.toCurrencyISO
            }
        }
    }

    /** Sets the target currency, swapping the pair if [isoCode] is the current source currency. */
    fun setToCurrency(isoCode: String) = updateSession {
        if (isoCode == it.fromCurrencyISO) it.swapped() else it.copy(toCurrencyISO = isoCode)
    }

    /** Sets the source currency, swapping the pair if [isoCode] is the current target currency. */
    fun setFromCurrency(isoCode: String) = updateSession {
        if (isoCode == it.toCurrencyISO) it.swapped() else it.copy(fromCurrencyISO = isoCode)
    }

    /** Swaps the source and target currencies. */
    fun swapCurrency() = updateSession { it.swapped() }

    /** Converts [amount] into the target currency, or returns null if no rate is available. */
    fun convertCurrency(amount: BigDecimal): BigDecimal? =
        currencyDataState.value?.convertPrice(amount)

    /** Converts an amount in the "to" currency back into the "from" currency, or null if no rate is available. */
    fun reverseConvertCurrency(amount: BigDecimal): BigDecimal? =
        currencyDataState.value?.reverseConvertPrice(amount)

    /**
     * A currency pair.
     *
     * @param fromCurrencyISO ISO code of the currency prices are converted from.
     * @param toCurrencyISO ISO code of the currency prices are converted to.
     * @param decimalDelimiter The character that separates whole units from the fraction.
     */
    data class SessionState(
        val fromCurrencyISO: String = "JPY",
        val toCurrencyISO: String = "USD",
        val decimalDelimiter: Char = '.'
    ) {
        /** Returns this pair with the source and target currencies exchanged. */
        fun swapped() = copy(fromCurrencyISO = toCurrencyISO, toCurrencyISO = fromCurrencyISO)
    }
}
