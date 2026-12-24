package com.devsquid.convertercamera

import android.util.Log
import com.devsquid.convertercamera.data.CurrencyRepository
import com.devsquid.convertercamera.data.remote.ApiInterface
import com.devsquid.convertercamera.data.remote.FetchCurrencyDataTask
import com.devsquid.convertercamera.model.CurrencyRate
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

    @Test
    fun storesAllCurrenciesInOneUpsert() {
        coEvery { api.makeGetCurrenciesRequest() } returns mapOf("EUR" to "Euro", "JPY" to "Japanese Yen")
        coEvery { api.makeGetRatesRequest() } returns
            mapOf("EUR" to BigDecimal("0.9"), "JPY" to BigDecimal("150"))
        val stored = slot<List<CurrencyRate>>()
        coEvery { repository.upsertCurrencyData(capture(stored), any()) } returns Unit

        runAndAwait()

        coVerify(exactly = 1) { repository.upsertCurrencyData(any(), any()) }
        assertEquals(listOf("EUR", "JPY"), stored.captured.map { it.isoCode }.sorted())
        assertEquals("Japanese Yen", stored.captured.single { it.isoCode == "JPY" }.name)
        assertFalse(task.lastFetchFailed.value)
    }

    @Test
    fun skipsRatesWithoutACurrencyName() {
        coEvery { api.makeGetCurrenciesRequest() } returns mapOf("EUR" to "Euro", "XXX" to "")
        coEvery { api.makeGetRatesRequest() } returns mapOf(
            "EUR" to BigDecimal("0.9"),
            "XXX" to BigDecimal("1"),
            "ZZZ" to BigDecimal("2"),
        )
        val stored = slot<List<CurrencyRate>>()
        coEvery { repository.upsertCurrencyData(capture(stored), any()) } returns Unit

        runAndAwait()

        assertEquals(listOf("EUR"), stored.captured.map { it.isoCode })
    }

    @Test
    fun missingResponseMarksTheFetchAsFailedAndStoresNothing() {
        coEvery { api.makeGetCurrenciesRequest() } returns mapOf("EUR" to "Euro")
        coEvery { api.makeGetRatesRequest() } returns null

        runAndAwait()

        assertTrue(task.lastFetchFailed.value)
        coVerify(exactly = 0) { repository.upsertCurrencyData(any(), any()) }
    }

    @Test
    fun refreshWaitsAndReportsWhetherTheFetchSucceeded() = runBlocking {
        coEvery { api.makeGetCurrenciesRequest() } returns mapOf("EUR" to "Euro")
        coEvery { api.makeGetRatesRequest() } returns null

        assertFalse(task.refresh())
        assertTrue(task.lastFetchFailed.value)

        coEvery { api.makeGetRatesRequest() } returns mapOf("EUR" to BigDecimal("0.9"))

        assertTrue(task.refresh())
        assertFalse(task.isRefreshing.value)
        coVerify(exactly = 1) { repository.upsertCurrencyData(any(), any()) }
    }

    @Test
    fun networkErrorMarksTheFetchAsFailedAndAllowsARetry() {
        coEvery { api.makeGetCurrenciesRequest() } throws IOException("offline")
        coEvery { api.makeGetRatesRequest() } throws IOException("offline")

        runAndAwait()

        assertTrue(task.lastFetchFailed.value)
        assertFalse(task.isRefreshing.value)

        coEvery { api.makeGetCurrenciesRequest() } returns mapOf("EUR" to "Euro")
        coEvery { api.makeGetRatesRequest() } returns mapOf("EUR" to BigDecimal("0.9"))

        runAndAwait()

        assertFalse(task.lastFetchFailed.value)
    }
}
