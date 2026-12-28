package com.vaporsquid.currencycamera

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vaporsquid.currencycamera.data.CurrencyRepository
import com.vaporsquid.currencycamera.data.local.AppDatabase
import com.vaporsquid.currencycamera.data.local.CurrencyData
import com.vaporsquid.currencycamera.data.prefs.SessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.util.Date

/** Checks that saved data survives closing and reopening its file, as after the process is killed. */
@RunWith(AndroidJUnit4::class)
class DataPersistenceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    // Separate files so the tests don't touch the app's real database and settings.
    private val dataStoreFile = context.preferencesDataStoreFile("test_settings")
    private val scopes = mutableListOf<CoroutineScope>()

    @Before
    fun setUp() {
        context.deleteDatabase(TEST_DB)
        dataStoreFile.delete()
    }

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
        context.deleteDatabase(TEST_DB)
        dataStoreFile.delete()
    }

    private fun openDatabase() =
        Room.databaseBuilder(context, AppDatabase::class.java, TEST_DB).build()

    @Test
    fun roomDataSurvivesReopeningTheDatabase() = runBlocking {
        val db1 = openDatabase()
        db1.currencyDataDao().insertCurrency(
            CurrencyData("EUR", "Euro", "€", BigDecimal("0.85"), Date(), 2)
        )
        db1.close()

        val db2 = openDatabase()
        try {
            val retrieved = db2.currencyDataDao().getCurrency("EUR")
            assertEquals("Euro", retrieved.name)
            assertEquals(0, BigDecimal("0.85").compareTo(retrieved.rate))
        } finally {
            db2.close()
        }
    }

    @Test
    fun selectedCurrencyPairSurvivesRecreatingTheDataStore() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val currencyRepository = CurrencyRepository(db.currencyDataDao())

            // First launch: pick a pair that differs from the defaults (JPY -> USD).
            val scope1 = newScope()
            val dataStore1 = PreferenceDataStoreFactory.create(scope = scope1) { dataStoreFile }
            val sessionRepo1 = SessionRepository(currencyRepository, scope1, dataStore1)
            sessionRepo1.setFromCurrency("EUR")
            sessionRepo1.setToCurrency("GBP")
            withTimeout(TIMEOUT_MS) {
                sessionRepo1.sessionState.first { it.fromCurrencyISO == "EUR" && it.toCurrencyISO == "GBP" }
            }

            // "Process death": shut the DataStore down; only one may be active per file.
            scope1.coroutineContext.job.cancelAndJoin()

            // Relaunch: a new DataStore reads the pair back from the file.
            val scope2 = newScope()
            val dataStore2 = PreferenceDataStoreFactory.create(scope = scope2) { dataStoreFile }
            val sessionRepo2 = SessionRepository(currencyRepository, scope2, dataStore2)
            val restored = withTimeout(TIMEOUT_MS) {
                sessionRepo2.sessionState.first { it != SessionRepository.SessionState() }
            }
            assertEquals("EUR", restored.fromCurrencyISO)
            assertEquals("GBP", restored.toCurrencyISO)
        } finally {
            db.close()
        }
    }

    private fun newScope() = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scopes += it }

    private companion object {
        const val TEST_DB = "test_persistence.db"
        const val TIMEOUT_MS = 5_000L
    }
}
