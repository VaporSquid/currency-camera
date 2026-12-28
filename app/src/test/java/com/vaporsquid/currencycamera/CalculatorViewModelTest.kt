package com.vaporsquid.currencycamera

import com.vaporsquid.currencycamera.data.prefs.SessionRepository
import com.vaporsquid.currencycamera.data.prefs.SettingsRepository
import com.vaporsquid.currencycamera.domain.AmountFormatter
import com.vaporsquid.currencycamera.domain.PriceConverter
import com.vaporsquid.currencycamera.model.CurrencyDataState
import com.vaporsquid.currencycamera.model.CurrencyRate
import com.vaporsquid.currencycamera.model.NumberStyle
import com.vaporsquid.currencycamera.scanner.api.TextParser
import com.vaporsquid.currencycamera.ui.calculator.CalculatorViewModel
import com.vaporsquid.currencycamera.ui.calculator.CalculatorViewModel.Side
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.math.BigDecimal

@OptIn(ExperimentalCoroutinesApi::class)
class CalculatorViewModelTest {

    private val usd = CurrencyRate("USD", "US Dollar", "$", BigDecimal.ONE, 2)
    private val jpy = CurrencyRate("JPY", "Japanese Yen", "¥", BigDecimal("150"), 0)
    private val eur = CurrencyRate("EUR", "Euro", "€", BigDecimal("0.9"), 2)

    private val currencyState = MutableStateFlow<CurrencyDataState?>(
        CurrencyDataState(fromCurrencyData = jpy, toCurrencyData = usd)
    )
    private val numberStyle = MutableStateFlow(NumberStyle.PERIOD_DECIMAL)
    private lateinit var viewModel: CalculatorViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val sessionRepository = mockk<SessionRepository> {
            every { currencyDataState } returns currencyState
            every { convertCurrency(any()) } answers {
                currencyState.value?.convertPrice(firstArg())
            }
            every { reverseConvertCurrency(any()) } answers {
                currencyState.value?.reverseConvertPrice(firstArg())
            }
        }
        val settingsRepository = mockk<SettingsRepository> {
            every { numberStyleFlow } returns numberStyle
        }
        val amountFormatter = AmountFormatter(
            settingsRepository,
            CoroutineScope(UnconfinedTestDispatcher())
        )
        viewModel = CalculatorViewModel(TextParser(), PriceConverter(sessionRepository), amountFormatter)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val firstRow get() = viewModel.rows.value.first()

    @Test
    fun startsWithOneEmptyRow() {
        assertEquals(1, viewModel.rows.value.size)
        assertEquals("", firstRow.fromText)
        assertEquals("", firstRow.toText)
    }

    @Test
    fun typingFromAmountConvertsToTargetCurrencyDecimals() {
        viewModel.onFromAmountChanged(firstRow.id, "1500")
        assertEquals("10.00", firstRow.toText)
    }

    @Test
    fun commaStyleWritesConvertedAmountsAndTotalsWithADecimalComma() {
        numberStyle.value = NumberStyle.COMMA_DECIMAL
        viewModel.onFromAmountChanged(firstRow.id, "1500")
        assertEquals("10,00", firstRow.toText)
        assertEquals("10,00", viewModel.totals.value.to)
        assertEquals(',', viewModel.decimalSeparator.value)
    }

    @Test
    fun changingTheStyleRewritesConvertedAmounts() {
        viewModel.onFromAmountChanged(firstRow.id, "1500")
        assertEquals("10.00", firstRow.toText)
        numberStyle.value = NumberStyle.COMMA_DECIMAL
        assertEquals("10,00", firstRow.toText)
    }

    @Test
    fun typingToAmountReverseConvertsWithSourceCurrencyDecimals() {
        viewModel.onToAmountChanged(firstRow.id, "10")
        assertEquals("1500", firstRow.fromText)
    }

    @Test
    fun malformedInputKeepsTheOtherSide() {
        viewModel.onFromAmountChanged(firstRow.id, "1500")
        viewModel.onFromAmountChanged(firstRow.id, "1,5,0")
        assertEquals("1,5,0", firstRow.fromText)
        assertEquals("10.00", firstRow.toText)
    }

    @Test
    fun clearingInputClearsTheOtherSide() {
        viewModel.onFromAmountChanged(firstRow.id, "1500")
        viewModel.onFromAmountChanged(firstRow.id, "")
        assertEquals("", firstRow.toText)
    }

    @Test
    fun missingRateLeavesTheOtherSideEmpty() {
        currencyState.value = CurrencyDataState(fromCurrencyData = jpy, toCurrencyData = null)
        viewModel.onFromAmountChanged(firstRow.id, "1500")
        assertEquals("", firstRow.toText)
    }

    @Test
    fun rateChangeReconvertsFromTheLastEditedSide() {
        viewModel.onFromAmountChanged(firstRow.id, "1500")
        currencyState.value = CurrencyDataState(fromCurrencyData = jpy, toCurrencyData = eur)
        assertEquals("1500", firstRow.fromText)
        assertEquals("9.00", firstRow.toText)
    }

    @Test
    fun totalsSumEachColumnAndSkipMalformedAmounts() {
        val first = firstRow.id
        viewModel.onFromAmountChanged(first, "1500")
        val second = viewModel.insertRowAfter(first, Side.FROM)!!
        viewModel.onFromAmountChanged(second, "3000")
        val third = viewModel.insertRowAfter(second, Side.FROM)!!
        viewModel.onFromAmountChanged(third, "1,2,3")

        assertEquals("4500", viewModel.totals.value.from)
        assertEquals("30.00", viewModel.totals.value.to)
    }

    @Test
    fun insertRowAfterIsRefusedWhileTheEditedSideIsEmptyOrZero() {
        assertNull(viewModel.insertRowAfter(firstRow.id, Side.FROM))
        viewModel.onFromAmountChanged(firstRow.id, "0.00")
        assertNull(viewModel.insertRowAfter(firstRow.id, Side.FROM))
        assertEquals(1, viewModel.rows.value.size)
    }

    @Test
    fun insertRowAfterAddsAnEmptyRowDirectlyBelow() {
        val first = firstRow.id
        viewModel.onFromAmountChanged(first, "100")
        val third = viewModel.insertRowAfter(first, Side.FROM)!!
        viewModel.onFromAmountChanged(third, "200")
        val second = viewModel.insertRowAfter(first, Side.FROM)!!

        assertEquals(listOf(first, second, third), viewModel.rows.value.map { it.id })
        assertEquals("", viewModel.rows.value[1].fromText)
    }

    @Test
    fun deleteRowKeepsTheLastRowAndMovesFocusToTheRowAbove() {
        val first = firstRow.id
        assertNull(viewModel.deleteRow(first))

        viewModel.onFromAmountChanged(first, "100")
        val second = viewModel.insertRowAfter(first, Side.FROM)!!

        assertEquals(first, viewModel.deleteRow(second))
        assertEquals(listOf(first), viewModel.rows.value.map { it.id })
    }

    @Test
    fun deletingTheFirstRowMovesFocusToTheRowBelow() {
        val first = firstRow.id
        viewModel.onFromAmountChanged(first, "100")
        val second = viewModel.insertRowAfter(first, Side.FROM)!!

        assertEquals(second, viewModel.deleteRow(first))
    }

    @Test
    fun clearRowEmptiesOnlyThatRow() {
        val first = firstRow.id
        viewModel.onFromAmountChanged(first, "1500")
        val second = viewModel.insertRowAfter(first, Side.FROM)!!
        viewModel.onFromAmountChanged(second, "3000")

        viewModel.clearRow(first)

        assertEquals("", viewModel.rows.value[0].fromText)
        assertEquals("", viewModel.rows.value[0].toText)
        assertEquals("3000", viewModel.rows.value[1].fromText)
    }

    @Test
    fun clearAllLeavesOneNewEmptyRow() {
        viewModel.onFromAmountChanged(firstRow.id, "1500")
        val newId = viewModel.clearAll()

        assertEquals(listOf(newId), viewModel.rows.value.map { it.id })
        assertNotNull(viewModel.totals.value)
        assertEquals("0", viewModel.totals.value.from)
    }
}
