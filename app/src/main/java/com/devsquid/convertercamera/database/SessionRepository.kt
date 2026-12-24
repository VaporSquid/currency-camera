package com.devsquid.convertercamera.database

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.devsquid.convertercamera.FROM_CURRENCY_ISO
import com.devsquid.convertercamera.TO_CURRENCY_ISO
import com.devsquid.convertercamera.domain.CurrencyRate
import com.devsquid.convertercamera.domain.CurrencyRepository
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
import java.math.RoundingMode

/**
 * The selected currency pair and its rates.
 * [SettingsRepository].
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

    fun swapCurrency() = updateSession { it.swapped() }

    /** Converts [amount] into the target currency, or returns null if no rate is available. */
    fun convertCurrency(amount: BigDecimal): BigDecimal? =
        currencyDataState.value?.convertPrice(amount)

    /** Converts an amount in the "to" currency back into the "from" currency, or null if no rate is available. */
    fun reverseConvertCurrency(amount: BigDecimal): BigDecimal? =
        currencyDataState.value?.reverseConvertPrice(amount)

    data class SessionState(
        val fromCurrencyISO: String = "JPY",
        val toCurrencyISO: String = "USD",
        val decimalDelimiter: Char = '.'
    ) {
        fun swapped() = copy(fromCurrencyISO = toCurrencyISO, toCurrencyISO = fromCurrencyISO)
    }

    // This is the volatile and just saved in memory
    data class CurrencyDataState(
        val fromCurrencyData: CurrencyRate? = null,
        val toCurrencyData: CurrencyRate? = null,
    ) {
        /**
         * Units of the "to" currency per unit of the "from" currency, or null if either currency
         * is missing or the "from" rate isn't positive.
         */
        val conversionRate: BigDecimal? =
            if (toCurrencyData != null && fromCurrencyData != null && fromCurrencyData.rateAgainstUsd > BigDecimal.ZERO)
                toCurrencyData.rateAgainstUsd.divide(fromCurrencyData.rateAgainstUsd, 10, RoundingMode.HALF_UP)
            else null

        /** Converts [amount] into the "to" currency, or returns null if there is no rate. */
        fun convertPrice(amount: BigDecimal): BigDecimal? = conversionRate?.let { amount.multiply(it) }

        /** Converts [amount] back into the "from" currency, or returns null if there is no positive rate. */
        fun reverseConvertPrice(amount: BigDecimal): BigDecimal? =
            conversionRate?.takeIf { it > BigDecimal.ZERO }?.let { amount.divide(it, 10, RoundingMode.HALF_UP) }
    }
}
