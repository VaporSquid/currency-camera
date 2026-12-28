package com.vaporsquid.currencycamera.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.util.Date

@Dao
interface CurrencyDataDao {

    @Insert
    suspend fun insertCurrency(currency: CurrencyData)

    /** Inserts new currencies and updates existing ones in a single transaction. */
    @Upsert
    suspend fun upsertCurrencies(currencies: List<CurrencyData>)

    @Query("SELECT * FROM CurrencyData WHERE isoCode=:isoCode")
    suspend fun getCurrency(isoCode: String): CurrencyData

    @Query("SELECT * FROM CurrencyData " +
            "WHERE name NOT NULL AND name != '' AND rate > 0 " +
            "ORDER BY isoCode ASC")
    fun currencyFlow(): Flow<List<CurrencyData>>

    /** Emits the time of the most recent refresh, or null while the table is empty. */
    @Query("SELECT MAX(timeStamp) FROM CurrencyData")
    fun lastUpdatedFlow(): Flow<Date?>
}