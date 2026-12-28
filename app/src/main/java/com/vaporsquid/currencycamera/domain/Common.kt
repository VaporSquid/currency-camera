package com.vaporsquid.currencycamera.domain

import com.vaporsquid.currencycamera.model.NumberStyle
import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Key for a cached currency formatter. */
private data class FormatKey(val locale: Locale, val currencyCode: String, val style: NumberStyle)

/**
 * Currency formatters, reused per locale, currency and style since every overlay label is
 * formatted. Per thread because [NumberFormat] isn't thread-safe and scanners format off the
 * main thread.
 */
private val currencyFormats = ThreadLocal.withInitial { HashMap<FormatKey, NumberFormat>() }

/**
 * Formats this amount as a price in [currencyCode], or returns null if it isn't positive.
 *
 * @param locale Decides where the currency symbol goes, and the separators for [NumberStyle.SYSTEM].
 * @param style Which characters separate decimals and thousands.
 */
fun BigDecimal.format(
    currencyCode: String,
    locale: Locale = Locale.getDefault(),
    style: NumberStyle = NumberStyle.SYSTEM,
): String? {
    if (this <= BigDecimal.ZERO) return null
    val format = currencyFormats.get()!!.getOrPut(FormatKey(locale, currencyCode, style)) {
        val currency = Currency.getInstance(currencyCode)
        NumberFormat.getCurrencyInstance(locale).apply {
            // Separators first: setting the currency afterwards updates the symbols' currency sign.
            if (style != NumberStyle.SYSTEM) (this as? DecimalFormat)?.decimalFormatSymbols = style.symbols(locale)
            this.currency = currency
            minimumFractionDigits = currency.defaultFractionDigits
            maximumFractionDigits = currency.defaultFractionDigits
        }
    }
    return format.format(this)
}

/** Currencies whose prices are written with ¥/￥. */
private val YEN_SIGN_CURRENCIES = setOf("JPY", "CNY")

/**
 * True if [value] may include a misread yen sign: OCR sometimes reads ¥/￥ as "4" ("￥74" ->
 * "474"), so for JPY and CNY any value starting with 4 is flagged for the user to check.
 */
fun isPossibleYenSignMisread(value: BigDecimal, fromIsoCode: String): Boolean =
    fromIsoCode.uppercase() in YEN_SIGN_CURRENCIES && value.abs().toPlainString().startsWith('4')
