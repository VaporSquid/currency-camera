package com.vaporsquid.currencycamera.data.remote

import com.vaporsquid.currencycamera.data.CurrencyRepository
import com.vaporsquid.currencycamera.model.CurrencyRate
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Currency
import java.util.Date

/**
 * Fetches the currencies and their rates from the remote API and stores them.
 *
 * @param scope Scope [run] starts background fetches in; the app-wide scope in the app.
 */
class FetchCurrencyDataTask(
    private val currencyRepository: CurrencyRepository,
    private val apiInterface: ApiInterface,
    private val scope: CoroutineScope,
) {
    private val _isRefreshing = MutableStateFlow(false)

    /** True while a fetch from the remote API is in progress. */
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _lastFetchFailed = MutableStateFlow(false)

    /**
     * True if the most recent fetch couldn't get data (no connection, API error or bad response).
     * Stays as it is while a new fetch is running, and is reset when one succeeds.
     */
    val lastFetchFailed: StateFlow<Boolean> = _lastFetchFailed.asStateFlow()

    /** Starts fetching the latest currencies and rates in the background. Ignored if a fetch is already running. */
    fun run() {
        if (!_isRefreshing.compareAndSet(expect = false, update = true)) return
        scope.launch { fetchWhileRefreshing() }
    }

    /**
     * Fetches the latest currencies and rates, saves them, and returns once done. If a fetch is
     * already running, waits for that one instead of starting another.
     *
     * @return true if new data was received and stored.
     */
    suspend fun refresh(): Boolean {
        if (!_isRefreshing.compareAndSet(expect = false, update = true)) {
            isRefreshing.first { !it }
            return !_lastFetchFailed.value
        }
        return fetchWhileRefreshing()
    }

    /**
     * Runs the fetch and records whether it failed in [lastFetchFailed]. The caller must already
     * have set [isRefreshing], which this resets.
     *
     * @return true if new data was received and stored.
     */
    private suspend fun fetchWhileRefreshing(): Boolean {
        try {
            val succeeded = try {
                fetchAndStore()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // e.g. no network: OkHttp throws rather than returning an error response.
                Log.e(TAG, "Fetching currency data failed", e)
                false
            }
            _lastFetchFailed.value = !succeeded
            return succeeded
        } finally {
            // Reset even if the request throws, so later refreshes aren't blocked.
            _isRefreshing.value = false
        }
    }

    /**
     * Downloads the rates and names and saves every currency that has a name. Network errors are
     * thrown to the caller.
     *
     * @return true if new data was received and stored, false if the response was missing or bad.
     */
    private suspend fun fetchAndStore(): Boolean {
        val response = apiInterface.fetchRates() ?: return false

        val currencies = response.rates.mapNotNull { (isoCode, rate) ->
            val currencyName = response.currencies[isoCode]
            if (currencyName.isNullOrEmpty()) return@mapNotNull null
            CurrencyRate(
                isoCode = isoCode,
                name = currencyName,
                symbol = getCurrencySymbol(isoCode),
                rateAgainstUsd = rate,
                decimalPlaces = 2
            )
        }
        // The publish time rather than now, so the last updated time shows how old the rates are.
        currencyRepository.upsertCurrencyData(currencies, response.publishedAt ?: Date())
        return true
    }

    /**
     * Returns the currency symbol for the currency corresponding to the passed in ISO Code.
     *
     * @param   isoCode ISO code for the currency to get the symbol for
     * @return  the currency symbol if it is able to be retrieved from the ISO code or an empty string
     *          otherwise.
     */
    private fun getCurrencySymbol(isoCode: String): String {
        try {
            val currency = Currency.getInstance(isoCode)
            return currency.symbol
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return ""
    }

    companion object {
        private const val TAG = "FetchCurrencyDataTask"
    }
}