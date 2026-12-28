package com.vaporsquid.currencycamera.domain

import com.vaporsquid.currencycamera.data.prefs.SettingsRepository
import com.vaporsquid.currencycamera.model.NumberStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Writes amounts in the user's chosen [NumberStyle].
 *
 * @param settingsRepository Source of the chosen style.
 * @param scope Keeps the style up to date; the app-wide scope in the app.
 */
class AmountFormatter(
    settingsRepository: SettingsRepository,
    scope: CoroutineScope,
) {
    /** The chosen style; [NumberStyle.SYSTEM] until the saved choice has been read. */
    val numberStyle: StateFlow<NumberStyle> = settingsRepository.numberStyleFlow
        .stateIn(scope, SharingStarted.Eagerly, NumberStyle.SYSTEM)

    /** The character between whole units and the fraction in the chosen style. */
    val decimalSeparator: Char get() = numberStyle.value.decimalSeparator()

    /**
     * Formats [amount] as a price in [currencyCode], with its currency sign and thousands
     * separators, or returns null if it isn't positive.
     */
    fun formatPrice(amount: BigDecimal, currencyCode: String): String? =
        amount.format(currencyCode, style = numberStyle.value)

    /**
     * Writes [amount] rounded to [decimalPlaces], with the chosen decimal separator and no
     * thousands separators, so it can be edited, e.g. "1234,50".
     */
    fun formatEditable(amount: BigDecimal, decimalPlaces: Int): String =
        amount.setScale(decimalPlaces, RoundingMode.HALF_UP)
            .toPlainString()
            .replace('.', decimalSeparator)
}
