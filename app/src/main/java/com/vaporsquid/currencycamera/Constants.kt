package com.vaporsquid.currencycamera

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

/** True for dark mode, false for light; unset to follow the system theme. */
val DARK_MODE = booleanPreferencesKey("dark_mode")

/** The screen the app opens on: a [com.vaporsquid.currencycamera.model.ContentState] name. */
val STARTUP_SCREEN = stringPreferencesKey("startup_screen")

/** How amounts are written: a [com.vaporsquid.currencycamera.model.NumberStyle] name. */
val NUMBER_STYLE = stringPreferencesKey("number_style")


val FROM_CURRENCY_ISO = stringPreferencesKey("from_currency_iso")
val TO_CURRENCY_ISO = stringPreferencesKey("to_currency_iso")

/** Recently selected currencies as comma-separated ISO codes, most recent first. */
val RECENT_CURRENCIES = stringPreferencesKey("recent_currencies")
const val MAX_RECENT_CURRENCIES = 10

/** URLS */
const val RATES_URL = "https://currency-camera-backend.web.app/v1/rates"
const val PRIVACY_POLICY_URL = "https://currency-camera-backend.web.app/privacy"
const val EXCHANGE_RATES_SOURCE_URL = "https://openexchangerates.org"
