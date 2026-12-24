package com.devsquid.convertercamera

import com.devsquid.convertercamera.database.SessionRepository.CurrencyDataState
import com.devsquid.convertercamera.domain.CurrencyRate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class CurrencyDataStateTest {

    private val usd = CurrencyRate("USD", "US Dollar", "$", BigDecimal.ONE, 2)
    private val jpy = CurrencyRate("JPY", "Japanese Yen", "¥", BigDecimal("150"), 0)
    private val eur = CurrencyRate("EUR", "Euro", "€", BigDecimal("0.9"), 2)

    private fun assertSameValue(expected: String, actual: BigDecimal?) =
        assertEquals("expected $expected but was $actual", 0, actual?.let { BigDecimal(expected).compareTo(it) })

    @Test
    fun conversionRateIsToRateOverFromRate() {
        val state = CurrencyDataState(fromCurrencyData = jpy, toCurrencyData = usd)
        assertSameValue("0.0066666667", state.conversionRate)
    }

    @Test
    fun convertsBetweenTwoNonUsdCurrencies() {
        val state = CurrencyDataState(fromCurrencyData = eur, toCurrencyData = jpy)
        // 9 EUR = 10 USD = 1500 JPY
        assertSameValue("1500", state.convertPrice(BigDecimal("9"))!!.setScale(0, java.math.RoundingMode.HALF_UP))
    }

    @Test
    fun reverseConvertUndoesConvert() {
        val state = CurrencyDataState(fromCurrencyData = jpy, toCurrencyData = usd)
        val toUsd = state.convertPrice(BigDecimal("1500"))!!
        val backToJpy = state.reverseConvertPrice(toUsd)!!
        assertSameValue("1500", backToJpy.setScale(0, java.math.RoundingMode.HALF_UP))
    }

    @Test
    fun sameCurrencyConvertsOneToOne() {
        val state = CurrencyDataState(fromCurrencyData = usd, toCurrencyData = usd)
        assertSameValue("12.34", state.convertPrice(BigDecimal("12.34")))
    }

    @Test
    fun missingCurrencyGivesNoRate() {
        val state = CurrencyDataState(fromCurrencyData = usd, toCurrencyData = null)
        assertNull(state.conversionRate)
        assertNull(state.convertPrice(BigDecimal.TEN))
        assertNull(state.reverseConvertPrice(BigDecimal.TEN))
    }

    @Test
    fun zeroFromRateGivesNoRateInsteadOfDividingByZero() {
        val broken = usd.copy(rateAgainstUsd = BigDecimal.ZERO)
        val state = CurrencyDataState(fromCurrencyData = broken, toCurrencyData = jpy)
        assertNull(state.conversionRate)
        assertNull(state.convertPrice(BigDecimal.TEN))
    }

    @Test
    fun zeroToRateCannotBeReversed() {
        val broken = jpy.copy(rateAgainstUsd = BigDecimal.ZERO)
        val state = CurrencyDataState(fromCurrencyData = usd, toCurrencyData = broken)
        assertSameValue("0", state.convertPrice(BigDecimal.TEN))
        assertNull(state.reverseConvertPrice(BigDecimal.TEN))
    }
}
