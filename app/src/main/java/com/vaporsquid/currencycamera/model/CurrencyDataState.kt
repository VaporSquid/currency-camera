package com.vaporsquid.currencycamera.model

import java.math.BigDecimal
import java.math.RoundingMode

/** The selected "from" and "to" currencies with their rates, and the conversion between them. */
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
