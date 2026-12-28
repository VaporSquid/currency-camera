package com.vaporsquid.currencycamera

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.vaporsquid.currencycamera.data.local.AppDatabase
import com.vaporsquid.currencycamera.data.local.CurrencyData
import com.vaporsquid.currencycamera.data.local.CurrencyDataDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal
import java.util.Date

@RunWith(AndroidJUnit4::class)
class CurrencyDataDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: CurrencyDataDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AppDatabase::class.java
        ).build()
        dao = db.currencyDataDao()
    }

    @After
    fun tearDown() = db.close()

    private fun currency(
        isoCode: String,
        rate: String,
        time: Long = 1_000L,
        name: String = "$isoCode name"
    ) = CurrencyData(isoCode, name, "", BigDecimal(rate), Date(time), 2)

    @Test
    fun upsertAddsNewCurrenciesAndUpdatesExistingOnes() = runBlocking {
        dao.upsertCurrencies(listOf(currency("EUR", "0.85"), currency("GBP", "0.75")))
        dao.upsertCurrencies(listOf(currency("EUR", "0.90"), currency("JPY", "150")))

        val all = dao.currencyFlow().first()
        assertEquals(listOf("EUR", "GBP", "JPY"), all.map { it.isoCode })
        assertEquals(0, BigDecimal("0.90").compareTo(dao.getCurrency("EUR").rate))
        assertEquals(0, BigDecimal("0.75").compareTo(dao.getCurrency("GBP").rate))
    }

    @Test
    fun currencyFlowSkipsUnusableRowsAndIsSortedByIsoCode() = runBlocking {
        dao.upsertCurrencies(
            listOf(
                currency("USD", "1"),
                currency("AUD", "1.5"),
                currency("XXX", "2", name = ""),
                currency("ZZZ", "0"),
            )
        )

        assertEquals(listOf("AUD", "USD"), dao.currencyFlow().first().map { it.isoCode })
    }

    @Test
    fun currencyFlowEmitsAgainAfterAnUpsert() = runBlocking {
        dao.upsertCurrencies(listOf(currency("EUR", "0.85")))
        dao.currencyFlow().first { it.isNotEmpty() }

        dao.upsertCurrencies(listOf(currency("EUR", "0.95")))

        val updated = withTimeout(5_000) {
            dao.currencyFlow().first { list -> list.single().rate.compareTo(BigDecimal("0.95")) == 0 }
        }
        assertEquals("EUR", updated.single().isoCode)
    }

    @Test
    fun lastUpdatedIsNullWhenEmptyThenTheNewestTimestamp() = runBlocking {
        assertNull(dao.lastUpdatedFlow().first())

        dao.upsertCurrencies(listOf(currency("EUR", "0.85", time = 1_000L), currency("GBP", "0.75", time = 3_000L)))
        assertEquals(Date(3_000L), dao.lastUpdatedFlow().first())

        dao.upsertCurrencies(listOf(currency("EUR", "0.90", time = 5_000L)))
        assertEquals(Date(5_000L), dao.lastUpdatedFlow().first())
    }
}
