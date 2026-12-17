package com.devsquid.convertercamera.business

import com.devsquid.convertercamera.database.SessionRepository
import java.math.BigDecimal

class PriceConverter(val sessionRepository: SessionRepository) {

    fun toIsoCode() = sessionRepository.currencyDataState.value?.toCurrencyData?.isoCode ?: ""
    fun fromIsoCode() = sessionRepository.currencyDataState.value?.fromCurrencyData?.isoCode ?: ""

    /** Converts [amount] from the "from" currency to the "to" currency. Returns -1 if no rate is available. */
    fun convertPrice(amount: BigDecimal): BigDecimal {
        return sessionRepository.convertCurrency(amount)
    }

    /** Converts [amount] from the "to" currency back to the "from" currency. Returns -1 if no rate is available. */
    fun reverseConvertPrice(amount: BigDecimal): BigDecimal {
        return sessionRepository.reverseConvertCurrency(amount)
    }

    fun swapCurrencies() {
        sessionRepository.swapCurrency()
    }
}
