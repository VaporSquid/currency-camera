package com.vaporsquid.currencycamera.model

import java.text.DecimalFormatSymbols
import java.util.Locale

/** How converted amounts are written: which characters separate decimals and thousands. */
enum class NumberStyle {
    /** The phone's language and region decide, e.g. "1,234.56" in the US, "1.234,56" in Germany. */
    SYSTEM,

    /** "1,234.56" */
    PERIOD_DECIMAL,

    /** "1.234,56" */
    COMMA_DECIMAL;

    /**
     * The number symbols for this style, taken whole from a locale that writes numbers this way
     * so the monetary separators match too.
     *
     * @param locale The phone's locale, used for [SYSTEM].
     */
    fun symbols(locale: Locale = Locale.getDefault()): DecimalFormatSymbols = when (this) {
        SYSTEM -> DecimalFormatSymbols.getInstance(locale)
        PERIOD_DECIMAL -> DecimalFormatSymbols.getInstance(Locale.US)
        COMMA_DECIMAL -> DecimalFormatSymbols.getInstance(Locale.GERMANY)
    }

    /** The character between whole units and the fraction in this style. */
    fun decimalSeparator(locale: Locale = Locale.getDefault()): Char = symbols(locale).decimalSeparator
}
