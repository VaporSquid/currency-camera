package com.vaporsquid.currencycamera.ui

internal const val CAMERA_CONTROLS_BACKGROUND_ALPHA = 0.8f

/**
 * Display data for one currency.
 *
 * @property isoCode ISO 4217 currency code, e.g. "JPY".
 * @property name The currency's display name.
 * @property currencySymbol The currency's symbol, e.g. "¥"; may be empty.
 */
data class CurrencyListItemData(
    val isoCode: String = "",
    val name: String = "",
    val currencySymbol: String = ""
)

/** Which currency of the pair the currency selector sets. */
enum class SelectorMode {
    /** The currency prices are read in (convert from). */
    FROM,

    /** The currency prices are converted into (convert to). */
    TO,
}