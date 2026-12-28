package com.vaporsquid.currencycamera.data.remote

import android.util.Log
import com.vaporsquid.currencycamera.RATES_URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jetbrains.annotations.VisibleForTesting
import java.math.BigDecimal
import java.util.Date

/** Downloads exchange rates from the app's backend, which caches them from Open Exchange Rates. */
class ApiInterface {

    private val client = OkHttpClient()

    /** The currency names and rates in one response. */
    data class RatesResponse(
        /** ISO code -> display name. */
        val currencies: Map<String, String>,
        /** ISO code -> rate against USD. */
        val rates: Map<String, BigDecimal>,
        /** When the rates were published, or null if the response didn't say. */
        val publishedAt: Date? = null,
    )

    /** Fetches the latest rates and currency names, or returns null if they couldn't be fetched. */
    suspend fun fetchRates(): RatesResponse? {
        Log.d(TAG, "fetchRates")
        val responseBody = fetchBody(RATES_URL) ?: return null
        return parseRatesJson(responseBody)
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
     * Parses the backend's response: latest.json's fields plus the names under `currencies`.
     *
     * @return null if the response isn't a JSON object or has no `rates` or `currencies`.
     */
    @VisibleForTesting
    fun parseRatesJson(responseBody: String): RatesResponse? {
        val root = json.parseToJsonElement(responseBody) as? JsonObject ?: return null
        val rates = root["rates"] as? JsonObject ?: return null
        val currencies = root["currencies"] as? JsonObject ?: return null
        return RatesResponse(
            currencies = currencies.mapNotNull { (isoCode, name) ->
                (name as? JsonPrimitive)?.takeIf { it.isString }?.content?.let { isoCode to it }
            }.toMap(),
            // Read each rate from its JSON text rather than via a Double, so no precision is lost.
            rates = rates.mapNotNull { (isoCode, rate) ->
                (rate as? JsonPrimitive)?.content?.toBigDecimalOrNull()?.let { isoCode to it }
            }.toMap(),
            // Seconds since the epoch, as Open Exchange Rates sends it.
            publishedAt = (root["timestamp"] as? JsonPrimitive)?.content?.toLongOrNull()
                ?.let { Date(it * 1000) },
        )
    }

    companion object {
        private const val TAG = "ApiInterface"

        private val json = Json { ignoreUnknownKeys = true }
    }
}
