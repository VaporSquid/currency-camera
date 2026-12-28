package com.vaporsquid.currencycamera.data

import com.vaporsquid.currencycamera.data.local.CurrencyData
import com.vaporsquid.currencycamera.data.local.CurrencyDataDao
import com.vaporsquid.currencycamera.model.CurrencyRate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Date

/**
 * Repository for exposing data from the Currency database
 */
class CurrencyRepository(private val currencyDataDao: CurrencyDataDao) {

    /**
     * Saves currency data on the database layer, adding new currencies and updating known ones
     * in a single transaction.
     *
     * @param   currencyRates    the domain layer object containing currency information
     */
    suspend fun upsertCurrencyData(currencyRates: List<CurrencyRate>, timestamp: Date) {
        currencyDataDao.upsertCurrencies(currencyRates.map {
            it.toCurrencyData(timestamp)
        })
    }

    /**
     * Returns the IsoCodes for all the currencies in the database
     */
    suspend fun getCurrencyRateFromIsoCode(isoCode: String): CurrencyRate =
        currencyDataDao.getCurrency(isoCode).toCurrencyRate()


    /**
     * Exposes changes in the Currency Data database
     *
     * @return  [Flow] that emits updates to the currency database
     */
    fun observeCurrencies(): Flow<Map<String, CurrencyRate>> =
        currencyDataDao.currencyFlow().map {
            it.associate { c ->
                c.isoCode to c.toCurrencyRate()
            }
        }

    /**
     * Exposes when the currency data was last refreshed from the remote API.
     *
     * @return  [Flow] of the latest refresh time, or null if no data has been stored yet
     */
    fun observeLastUpdated(): Flow<Date?> = currencyDataDao.lastUpdatedFlow()

    /**
     * Extension function to convert domain layer [CurrencyRate] to database layer [CurrencyData]
     *
     * @param timestamp the time of object creation
     */
    private fun CurrencyRate.toCurrencyData(timestamp: Date) = CurrencyData(
        isoCode, name, symbol, rateAgainstUsd, timestamp, decimalPlaces
    )

    /**
     * Extension function to convert database layer [CurrencyData] to domain layer [CurrencyRate]
     */
    private fun CurrencyData.toCurrencyRate() = CurrencyRate(
        isoCode, name, symbol, rate, decimalPlaces
    )
}