package com.devsquid.convertercamera.data.remote

import android.util.Log
import com.devsquid.convertercamera.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jetbrains.annotations.VisibleForTesting
import java.math.BigDecimal

class ApiInterface {

    private val client = OkHttpClient()

    /**
     * Asynchronous function for calling the currencies data API
     *
     * @return  a map containing the values of the currency iso code and name
     */
    suspend fun makeGetCurrenciesRequest(): Map<String, String>? {
        Log.d(TAG, "makeGetCurrenciesRequest")
        val responseBody = fetchBody("$BASE_URL$CURRENCIES_REQUEST") ?: return null
        return parseCurrenciesJson(responseBody)
    }

    /**
     * Asynchronous function for calling the latest rates (against USD) API
     *
     * @return  a map containing the currency iso code and the current rate against USD
     */
    suspend fun makeGetRatesRequest(): Map<String, BigDecimal>? {
        // The URL isn't logged: it contains the API key.
        Log.d(TAG, "makeGetRatesRequest")
        val responseBody = fetchBody("$BASE_URL$LATEST_REQUEST$APP_ID$API_KEY") ?: return null
        return parseLatestRatesJson(responseBody)
    }

    /**
     * GETs [url] and returns its body, or null if the request failed or the body is empty.
     * The response is always closed, so its connection goes back to the pool.
     */
    private suspend fun fetchBody(url: String): String? = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                Log.e(TAG, "Request failed: HTTP ${response.code}")
                return@withContext null
            }
            response.body.string().ifEmpty {
                Log.e(TAG, "Request returned an empty body")
                null
            }
        }
    }

    /**
     * Pareses the JSON response from the Supported Currencies API call.
     *
     * @param   responseBody    The JSON formatted string to be parsed
     */
    @VisibleForTesting
    fun parseCurrenciesJson(responseBody: String): Map<String, String>? =
        json.decodeFromString<Map<String, String>?>(responseBody)

    /**
     * Pareses the JSON response from the Latest Rates API call.
     *
     * @param   responseBody    The JSON formatted string to be parsed
     */
    @VisibleForTesting
    fun parseLatestRatesJson(responseBody: String): Map<String, BigDecimal>? {
        val root = json.parseToJsonElement(responseBody) as? JsonObject ?: return null
        val rates = root["rates"] as? JsonObject ?: return emptyMap()
        // Read each rate from its JSON text rather than via a Double, so no precision is lost.
        return rates.mapNotNull { (isoCode, rate) ->
            (rate as? JsonPrimitive)?.content?.toBigDecimalOrNull()?.let { isoCode to it }
        }.toMap()
    }

    companion object {
        private const val TAG = "ApiInterface"
        private const val BASE_URL = "https://openexchangerates.org/api/"
        private const val LATEST_REQUEST = "latest.json"
        private const val CURRENCIES_REQUEST = "currencies.json"
        private const val APP_ID = "?app_id="
        private const val API_KEY=BuildConfig.API_KEY

        private val json = Json { ignoreUnknownKeys = true }
    }
}