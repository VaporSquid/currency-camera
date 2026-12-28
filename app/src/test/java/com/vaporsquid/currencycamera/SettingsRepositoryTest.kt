package com.vaporsquid.currencycamera

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.vaporsquid.currencycamera.data.prefs.SettingsRepository
import com.vaporsquid.currencycamera.model.ContentState
import com.vaporsquid.currencycamera.model.NumberStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SettingsRepositoryTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val repository by lazy {
        SettingsRepository(
            scope,
            PreferenceDataStoreFactory.create(scope = scope) { File(tmp.root, "settings.preferences_pb") }
        )
    }

    @After
    fun tearDown() = scope.cancel()

    @Test
    fun recentCurrenciesAreMostRecentFirstWithoutDuplicates() = runBlocking {
        listOf("USD", "EUR", "JPY", "EUR").forEach {
            repository.addRecentCurrency(it)
            // Writes are launched; wait for each so the order is deterministic.
            withTimeout(5_000) { repository.recentCurrencies.first { list -> list.firstOrNull() == it } }
        }
        assertEquals(listOf("EUR", "JPY", "USD"), repository.recentCurrencies.first())
    }

    @Test
    fun recentCurrenciesAreCapped() = runBlocking {
        val codes = (0 until MAX_RECENT_CURRENCIES + 2).map { "C%02d".format(it) }
        codes.forEach {
            repository.addRecentCurrency(it)
            withTimeout(5_000) { repository.recentCurrencies.first { list -> list.firstOrNull() == it } }
        }
        assertEquals(codes.reversed().take(MAX_RECENT_CURRENCIES), repository.recentCurrencies.first())
    }

    @Test
    fun darkModeCanBeSetAndClearedBackToFollowingTheSystem() = runBlocking {
        repository.setDarkMode(true)
        withTimeout(5_000) { repository.darkModeFlow.first { it == true } }

        repository.setDarkMode(null)
        withTimeout(5_000) { repository.darkModeFlow.first { it == null } }
        Unit
    }

    @Test
    fun startupScreenDefaultsToCameraAndCanBeChanged() = runBlocking {
        assertEquals(ContentState.CAMERA, repository.startupScreenFlow.first())

        repository.setStartupScreen(ContentState.CALCULATOR)
        withTimeout(5_000) { repository.startupScreenFlow.first { it == ContentState.CALCULATOR } }
        Unit
    }

    @Test
    fun settingsCantBeTheStartupScreen() = runBlocking {
        repository.setStartupScreen(ContentState.SETTINGS)
        assertEquals(ContentState.CAMERA, repository.startupScreenFlow.first())
    }

    @Test
    fun numberStyleDefaultsToSystemAndCanBeChanged() = runBlocking {
        assertEquals(NumberStyle.SYSTEM, repository.numberStyleFlow.first())

        repository.setNumberStyle(NumberStyle.COMMA_DECIMAL)
        withTimeout(5_000) { repository.numberStyleFlow.first { it == NumberStyle.COMMA_DECIMAL } }
        Unit
    }
}
