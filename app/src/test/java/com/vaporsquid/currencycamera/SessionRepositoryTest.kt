package com.vaporsquid.currencycamera

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.vaporsquid.currencycamera.data.CurrencyRepository
import com.vaporsquid.currencycamera.data.prefs.SessionRepository
import com.vaporsquid.currencycamera.model.CurrencyRate
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.math.BigDecimal

class SessionRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val rates = listOf(
        CurrencyRate("USD", "US Dollar", "$", BigDecimal.ONE, 2),
        CurrencyRate("JPY", "Japanese Yen", "¥", BigDecimal("150"), 0),
        CurrencyRate("EUR", "Euro", "€", BigDecimal("0.9"), 2),
        CurrencyRate("GBP", "British Pound", "£", BigDecimal("0.8"), 2),
    ).associateBy { it.isoCode }

    private val currencyRepository = mockk<CurrencyRepository> {
        every { observeCurrencies() } returns flowOf(rates)
    }

    @After
    fun tearDown() = scope.cancel()

    private fun dataStore(): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "settings.preferences_pb") }

    private suspend fun DataStore<Preferences>.savePair(from: String, to: String) {
        edit {
            it[FROM_CURRENCY_ISO] = from
            it[TO_CURRENCY_ISO] = to
        }
    }

    @Test
    fun changeMadeBeforeTheSavedPairLoadsIsKept() = runBlocking {
        val dataStore = dataStore().apply { savePair("EUR", "GBP") }
        val repository = SessionRepository(currencyRepository, scope, dataStore)

        repository.setToCurrency("USD")

        // The defaults are JPY -> USD, so wait for the saved "from" currency too. Times out if the
        // load overwrote the change.
        withTimeout(5_000) {
            repository.sessionState.first { it.fromCurrencyISO == "EUR" && it.toCurrencyISO == "USD" }
        }
        assertEquals("USD", dataStore.data.first()[TO_CURRENCY_ISO])
    }

    @Test
    fun choosingTheOtherCurrencySwapsThePair() = runBlocking {
        val dataStore = dataStore().apply { savePair("JPY", "USD") }
        val repository = SessionRepository(currencyRepository, scope, dataStore)

        repository.setToCurrency("JPY")

        val state = withTimeout(5_000) { repository.sessionState.first { it.toCurrencyISO == "JPY" } }
        assertEquals("USD", state.fromCurrencyISO)
    }

    @Test
    fun ratesAreOnlyEverForTheSavedPair() = runBlocking {
        val dataStore = dataStore().apply { savePair("EUR", "GBP") }
        val repository = SessionRepository(currencyRepository, scope, dataStore)

        val first = withTimeout(5_000) { repository.currencyDataState.filterNotNull().first() }

        assertEquals("EUR", first.fromCurrencyData?.isoCode)
        assertEquals("GBP", first.toCurrencyData?.isoCode)
    }
}
