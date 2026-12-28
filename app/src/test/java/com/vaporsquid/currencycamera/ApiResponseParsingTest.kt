package com.vaporsquid.currencycamera

import com.vaporsquid.currencycamera.data.remote.ApiInterface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.util.Date

class ApiResponseParsingTest {

    private val api = ApiInterface()

    @Test
    fun parsesRatesAndCurrencyNames() {
        val json = """
            {
              "timestamp": 1766534400,
              "base": "USD",
              "rates": {
                "EUR": 0.9123,
                "JPY": 156.7,
                "USD": 1
              },
              "currencies": {
                "EUR": "Euro",
                "JPY": "Japanese Yen",
                "USD": "United States Dollar"
              }
            }
        """.trimIndent()

        val response = api.parseRatesJson(json)!!

        assertEquals(setOf("EUR", "JPY", "USD"), response.rates.keys)
        assertEquals(0, BigDecimal("0.9123").compareTo(response.rates.getValue("EUR")))
        assertEquals(0, BigDecimal("156.7").compareTo(response.rates.getValue("JPY")))
        assertEquals(0, BigDecimal.ONE.compareTo(response.rates.getValue("USD")))
        assertEquals("Japanese Yen", response.currencies["JPY"])
        assertEquals(3, response.currencies.size)
        assertEquals(Date(1766534400_000L), response.publishedAt)
    }

    @Test
    fun missingTimestampGivesNullPublishTime() {
        assertNull(api.parseRatesJson("""{"rates": {}, "currencies": {}}""")!!.publishedAt)
    }

    @Test
    fun parsesVerySmallRatesWithoutLosingTheValue() {
        val json = """{"rates": {"BTC": 0.0000123, "XAG": 1.2e-7}, "currencies": {}}"""

        val rates = api.parseRatesJson(json)!!.rates

        assertEquals(0, BigDecimal("0.0000123").compareTo(rates.getValue("BTC")))
        assertEquals(0, BigDecimal("0.00000012").compareTo(rates.getValue("XAG")))
    }

    @Test
    fun skipsValuesOfTheWrongType() {
        val json = """{"rates": {"EUR": "abc", "JPY": 150}, "currencies": {"EUR": 5, "JPY": "Japanese Yen"}}"""

        val response = api.parseRatesJson(json)!!

        assertEquals(setOf("JPY"), response.rates.keys)
        assertEquals(mapOf("JPY" to "Japanese Yen"), response.currencies)
    }

    @Test
    fun responseMissingRatesOrCurrenciesGivesNull() {
        assertNull(api.parseRatesJson("""{"currencies": {"EUR": "Euro"}}"""))
        assertNull(api.parseRatesJson("""{"rates": {"EUR": 0.9}}"""))
        assertNull(api.parseRatesJson("""{"error": "Rates not available yet"}"""))
        assertNull(api.parseRatesJson("null"))
    }
}
