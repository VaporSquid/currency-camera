package com.vaporsquid.currencycamera

import android.util.Log
import com.vaporsquid.currencycamera.data.CurrencyRepository
import com.vaporsquid.currencycamera.data.remote.ApiInterface
import com.vaporsquid.currencycamera.data.remote.ApiInterface.RatesResponse
import com.vaporsquid.currencycamera.data.remote.FetchCurrencyDataTask
import com.vaporsquid.currencycamera.model.CurrencyRate
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.math.BigDecimal
import java.util.Date

class FetchCurrencyDataTaskTest {

    private val api = mockk<ApiInterface>()
    private val repository = mockk<CurrencyRepository>(relaxed = true)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val task = FetchCurrencyDataTask(repository, api, scope)

    @Before
    fun setUp() {
        mockkStatic(Log::class)
        every { Log.e(any(), any(), any()) } returns 0
    }

    @After
    fun tearDown() {
        scope.cancel()
        unmockkStatic(Log::class)
    }

    /** Starts a fetch and waits for it to finish. */
    private fun runAndAwait() = runBlocking {
        task.run()
        withTimeout(5_000) { task.isRefreshing.first { !it } }
    }

    private fun response(currencies: Map<String, String>, rates: Map<String, String>) =
        RatesResponse(currencies, rates.mapValues { BigDecimal(it.value) })

    @Test
    fun storesAllCurrenciesInOneUpsert() {
        coEvery { api.fetchRates() } returns response(
            currencies = mapOf("EUR" to "Euro", "JPY" to "Japanese Yen"),
            rates = mapOf("EUR" to "0.9", "JPY" to "150"),
        )
        val stored = slot<List<CurrencyRate>>()
        coEvery { repository.upsertCurrencyData(capture(stored), any()) } returns Unit

        runAndAwait()

        coVerify(exactly = 1) { repository.upsertCurrencyData(any(), any()) }
        assertEquals(listOf("EUR", "JPY"), stored.captured.map { it.isoCode }.sorted())
        assertEquals("Japanese Yen", stored.captured.single { it.isoCode == "JPY" }.name)
        assertFalse(task.lastFetchFailed.value)
    }

    @Test
    fun storesThePublishTimeAsTheTimestamp() {
        val publishedAt = Date(1_766_534_400_000L)
        coEvery { api.fetchRates() } returns
            RatesResponse(mapOf("EUR" to "Euro"), mapOf("EUR" to BigDecimal("0.9")), publishedAt)
        val timestamp = slot<Date>()
        coEvery { repository.upsertCurrencyData(any(), capture(timestamp)) } returns Unit

        runAndAwait()

        assertEquals(publishedAt, timestamp.captured)
    }

    @Test
    fun skipsRatesWithoutACurrencyName() {
        coEvery { api.fetchRates() } returns response(
            currencies = mapOf("EUR" to "Euro", "XXX" to ""),
            rates = mapOf("EUR" to "0.9", "XXX" to "1", "ZZZ" to "2"),
        )
        val stored = slot<List<CurrencyRate>>()
        coEvery { repository.upsertCurrencyData(capture(stored), any()) } returns Unit

        runAndAwait()

        assertEquals(listOf("EUR"), stored.captured.map { it.isoCode })
    }

    @Test
    fun missingResponseMarksTheFetchAsFailedAndStoresNothing() {
        coEvery { api.fetchRates() } returns null

        runAndAwait()

        assertTrue(task.lastFetchFailed.value)
        coVerify(exactly = 0) { repository.upsertCurrencyData(any(), any()) }
    }

    @Test
    fun refreshWaitsAndReportsWhetherTheFetchSucceeded() = runBlocking {
        coEvery { api.fetchRates() } returns null

        assertFalse(task.refresh())
        assertTrue(task.lastFetchFailed.value)

        coEvery { api.fetchRates() } returns response(mapOf("EUR" to "Euro"), mapOf("EUR" to "0.9"))

        assertTrue(task.refresh())
        assertFalse(task.isRefreshing.value)
        coVerify(exactly = 1) { repository.upsertCurrencyData(any(), any()) }
    }

    @Test
    fun networkErrorMarksTheFetchAsFailedAndAllowsARetry() {
        coEvery { api.fetchRates() } throws IOException("offline")

        runAndAwait()

        assertTrue(task.lastFetchFailed.value)
        assertFalse(task.isRefreshing.value)

        coEvery { api.fetchRates() } returns response(mapOf("EUR" to "Euro"), mapOf("EUR" to "0.9"))

        runAndAwait()

        assertFalse(task.lastFetchFailed.value)
    }
}
