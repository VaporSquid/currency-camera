package com.vaporsquid.currencycamera

import com.vaporsquid.currencycamera.domain.format
import com.vaporsquid.currencycamera.model.NumberStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

class TextConverterTest {

    @Test
    fun testFormatExtensionUSD() {
        val formatted = BigDecimal("10.50").format("USD", Locale.US)
        assertNotNull(formatted)
        assertEquals(true, formatted!!.contains("10.50"))
    }

    @Test
    fun testFormatExtensionJPY() {
        val formatted = BigDecimal("1000").format("JPY", Locale.JAPAN)
        assertNotNull(formatted)
        assertEquals(true, formatted!!.contains("1000") || formatted.contains("1,000"))
    }

    @Test
    fun commaStyleOverridesTheLocaleSeparators() {
        val formatted = BigDecimal("1234.5").format("USD", Locale.US, NumberStyle.COMMA_DECIMAL)
        assertEquals("$1.234,50", formatted)
    }

    @Test
    fun periodStyleOverridesTheLocaleSeparators() {
        val formatted = BigDecimal("1234.5").format("EUR", Locale.GERMANY, NumberStyle.PERIOD_DECIMAL)
        assertEquals(true, formatted!!.contains("1,234.50"))
        assertEquals(true, formatted.contains("€"))
    }

    @Test
    fun systemStyleFollowsTheLocale() {
        val formatted = BigDecimal("1234.5").format("EUR", Locale.GERMANY, NumberStyle.SYSTEM)
        assertEquals(true, formatted!!.contains("1.234,50"))
    }

    @Test
    fun testFormatExtensionZeroReturnsNull() {
        assertNull(BigDecimal.ZERO.format("USD", Locale.US))
    }
}
