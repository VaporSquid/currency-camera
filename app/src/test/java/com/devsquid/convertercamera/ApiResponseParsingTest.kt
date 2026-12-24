package com.devsquid.convertercamera

import com.devsquid.convertercamera.data.remote.ApiInterface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal

class ApiResponseParsingTest {

    private val api = ApiInterface()

    @Test
    fun parsesLatestRatesIncludingLeadingDisclaimerAndLicense() {
        val json = """
            {
              "disclaimer": "Usage subject to terms: https://openexchangerates.org/terms",
              "license": "https://openexchangerates.org/license",
              "timestamp": 1766534400,
              "base": "USD",
              "rates": {
                "EUR": 0.9123,
                "JPY": 156.7,
                "USD": 1
              }
            }
        """.trimIndent()

        val rates = api.parseLatestRatesJson(json)!!

        assertEquals(setOf("EUR", "JPY", "USD"), rates.keys)
        assertEquals(0, BigDecimal("0.9123").compareTo(rates.getValue("EUR")))
        assertEquals(0, BigDecimal("156.7").compareTo(rates.getValue("JPY")))
        assertEquals(0, BigDecimal.ONE.compareTo(rates.getValue("USD")))
    }

    @Test
    fun parsesVerySmallRatesWithoutLosingTheValue() {
        val json = """{"timestamp": 1, "base": "USD", "rates": {"BTC": 0.0000123}}"""

        val rates = api.parseLatestRatesJson(json)!!

        assertEquals(0, BigDecimal("0.0000123").compareTo(rates.getValue("BTC")))
    }

    @Test
    fun ratesResponseWithoutRatesGivesEmptyMap() {
        val rates = api.parseLatestRatesJson("""{"timestamp": 1, "base": "USD"}""")
        assertTrue(rates!!.isEmpty())
    }

    @Test
    fun parsesCurrencyNames() {
        val json = """{"EUR": "Euro", "JPY": "Japanese Yen", "USD": "United States Dollar"}"""

        val currencies = api.parseCurrenciesJson(json)!!

        assertEquals("Euro", currencies["EUR"])
        assertEquals("Japanese Yen", currencies["JPY"])
        assertEquals(3, currencies.size)
    }

    @Test
    fun nullJsonGivesNullCurrencies() {
        assertNull(api.parseCurrenciesJson("null"))
    }
}
