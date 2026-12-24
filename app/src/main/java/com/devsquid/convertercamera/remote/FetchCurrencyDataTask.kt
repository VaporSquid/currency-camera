package com.devsquid.convertercamera.remote

import com.devsquid.convertercamera.domain.CurrencyRate
import com.devsquid.convertercamera.domain.CurrencyRepository
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Currency
import java.util.Date

/** Fetches the currencies and their rates from the remote API and stores them. */
class FetchCurrencyDataTask(
    private val currencyRepository: CurrencyRepository,
    private val apiInterface: ApiInterface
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

    private val coroutineExceptionHandler = CoroutineExceptionHandler{_, throwable ->
        throwable.printStackTrace()
    }
    private val scope = CoroutineScope(Dispatchers.IO + coroutineExceptionHandler)

    /** Fetches the latest currencies and rates and saves them. Ignored if a fetch is already running. */
    fun run() {
        if (!_isRefreshing.compareAndSet(expect = false, update = true)) return
        scope.launch {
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
            } finally {
                // Reset even if the request throws, so later refreshes aren't blocked.
                _isRefreshing.value = false
            }
        }
    }

    /** @return true if new data was received and stored. */
    private suspend fun fetchAndStore(): Boolean = coroutineScope {
        val getCurrencies = async { apiInterface.makeGetCurrenciesRequest() }
        val getRates = async { apiInterface.makeGetRatesRequest() }
        val receivedCurrency = getCurrencies.await()
        val receivedRates = getRates.await()

        if (receivedCurrency == null || receivedRates == null) return@coroutineScope false

        val currentIsoCodes = currencyRepository.getCurrencyIsoCodes()
        val timeStamp = Date()
        val newCurrencies = mutableListOf<CurrencyRate>()
        val updateCurrencies = mutableListOf<CurrencyRate>()

        receivedRates.forEach { (isoCode, rate) ->
            val currencyName = receivedCurrency[isoCode]
            if (!currencyName.isNullOrEmpty()) {
                val currency = CurrencyRate(
                    isoCode = isoCode,
                    name = currencyName,
                    symbol = getCurrencySymbol(isoCode),
                    rateAgainstUsd = rate,
                    decimalPlaces = 2
                )
                if (isoCode in currentIsoCodes) {
                    updateCurrencies.add(currency)
                } else {
                    newCurrencies.add(currency)
                }
            }
        }
        currencyRepository.insertCurrencyData(newCurrencies, timeStamp)
        currencyRepository.updateCurrencyData(updateCurrencies, timeStamp)
        true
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


    private fun getDecimalPlaces(isoCode: String): Int {
        return when (isoCode.lowercase()) {
            "jpy" -> 0
            else -> 2
        }
    }

    companion object {
        private const val TAG = "FetchCurrencyDataTask"
    }
}