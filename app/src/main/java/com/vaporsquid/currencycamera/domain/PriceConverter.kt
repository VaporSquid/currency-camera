package com.vaporsquid.currencycamera.domain

import com.vaporsquid.currencycamera.data.prefs.SessionRepository
import java.math.BigDecimal

/** Converts amounts between the selected currencies at the current rate. */
class PriceConverter(private val sessionRepository: SessionRepository) {

    fun toIsoCode() = sessionRepository.currencyDataState.value?.toCurrencyData?.isoCode ?: ""
    fun fromIsoCode() = sessionRepository.currencyDataState.value?.fromCurrencyData?.isoCode ?: ""

    /** The selected currencies and their rates; collect it to re-convert when they change. */
    val currencyDataState = sessionRepository.currencyDataState

    /** Converts [amount] from the "from" currency to the "to" currency, or returns null if no rate is available. */
    fun convertPrice(amount: BigDecimal): BigDecimal? {
        return sessionRepository.convertCurrency(amount)
    }

    /** Converts [amount] from the "to" currency back to the "from" currency, or returns null if no rate is available. */
    fun reverseConvertPrice(amount: BigDecimal): BigDecimal? {
        return sessionRepository.reverseConvertCurrency(amount)
    }
}
