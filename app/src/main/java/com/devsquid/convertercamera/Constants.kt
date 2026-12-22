package com.devsquid.convertercamera

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey

/** True for dark mode, false for light; unset to follow the system theme. */
val DARK_MODE = booleanPreferencesKey("dark_mode")


val FROM_CURRENCY_ISO = stringPreferencesKey("from_currency_iso")
val TO_CURRENCY_ISO = stringPreferencesKey("to_currency_iso")

/** Recently selected currencies as comma-separated ISO codes, most recent first. */
val RECENT_CURRENCIES = stringPreferencesKey("recent_currencies")

/** How many recently selected currencies are remembered. */
const val MAX_RECENT_CURRENCIES = 10
