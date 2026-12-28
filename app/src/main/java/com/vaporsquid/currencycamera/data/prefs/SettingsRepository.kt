package com.vaporsquid.currencycamera.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.vaporsquid.currencycamera.DARK_MODE
import com.vaporsquid.currencycamera.MAX_RECENT_CURRENCIES
import com.vaporsquid.currencycamera.NUMBER_STYLE
import com.vaporsquid.currencycamera.RECENT_CURRENCIES
import com.vaporsquid.currencycamera.STARTUP_SCREEN
import com.vaporsquid.currencycamera.model.ContentState
import com.vaporsquid.currencycamera.model.NumberStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The user's app preferences that aren't part of the conversion: the theme, the screen the app
 * opens on, how numbers are written and the recently selected currencies. The selected currency pair lives in [SessionRepository].
 *
 * @param appScope Scope the writes run in, so they finish even if the screen goes away.
 * @param dataStore The app's settings DataStore, shared with [SessionRepository].
 */
class SettingsRepository(
    private val appScope: CoroutineScope,
    private val dataStore: DataStore<Preferences>
) {
    /** The user's theme choice: true for dark, false for light, null to follow the system. */
    val darkModeFlow: Flow<Boolean?> = dataStore.data
        .map { it[DARK_MODE] }
        .distinctUntilChanged()

    /** Saves the user's theme choice (see [darkModeFlow]). */
    fun setDarkMode(dark: Boolean?) {
        appScope.launch {
            dataStore.edit {
                if (dark == null) it.remove(DARK_MODE) else it[DARK_MODE] = dark
            }
        }
    }

    /**
     * The screen the app opens on: [ContentState.CAMERA] or [ContentState.CALCULATOR]; the camera
     * unless the user chose otherwise.
     */
    val startupScreenFlow: Flow<ContentState> = dataStore.data
        .map { prefs ->
            STARTUP_SCREENS.firstOrNull { it.name == prefs[STARTUP_SCREEN] } ?: ContentState.CAMERA
        }
        .distinctUntilChanged()

    /** Saves the screen the app opens on (see [startupScreenFlow]). Ignores [ContentState.SETTINGS]. */
    fun setStartupScreen(screen: ContentState) {
        if (screen !in STARTUP_SCREENS) return
        appScope.launch {
            dataStore.edit { it[STARTUP_SCREEN] = screen.name }
        }
    }

    /** How amounts are written; [NumberStyle.SYSTEM] unless the user chose otherwise. */
    val numberStyleFlow: Flow<NumberStyle> = dataStore.data
        .map { prefs ->
            NumberStyle.entries.firstOrNull { it.name == prefs[NUMBER_STYLE] } ?: NumberStyle.SYSTEM
        }
        .distinctUntilChanged()

    /** Saves how amounts are written (see [numberStyleFlow]). */
    fun setNumberStyle(style: NumberStyle) {
        appScope.launch {
            dataStore.edit { it[NUMBER_STYLE] = style.name }
        }
    }

    /** ISO codes of the most recently selected currencies, most recent first. */
    val recentCurrencies: Flow<List<String>> = dataStore.data
        .map { it[RECENT_CURRENCIES].toIsoCodeList() }
        .distinctUntilChanged()

    /**
     * Records [isoCode] as the most recently selected currency, moving it to the front if it was
     * already in the list and dropping the oldest beyond [MAX_RECENT_CURRENCIES].
     */
    fun addRecentCurrency(isoCode: String) {
        if (isoCode.isBlank()) return
        appScope.launch {
            dataStore.edit { prefs ->
                val updated = (listOf(isoCode) + prefs[RECENT_CURRENCIES].toIsoCodeList())
                    .distinct()
                    .take(MAX_RECENT_CURRENCIES)
                prefs[RECENT_CURRENCIES] = updated.joinToString(",")
            }
        }
    }

    /** Splits the stored comma-separated ISO codes into a list; empty if nothing is stored. */
    private fun String?.toIsoCodeList(): List<String> =
        this?.split(",")?.filter { it.isNotBlank() } ?: emptyList()

    companion object {
        /** The screens the app can open on. */
        val STARTUP_SCREENS = listOf(ContentState.CAMERA, ContentState.CALCULATOR)
    }
}
