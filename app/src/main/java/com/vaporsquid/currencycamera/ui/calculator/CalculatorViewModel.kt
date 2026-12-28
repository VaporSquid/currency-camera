package com.vaporsquid.currencycamera.ui.calculator

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vaporsquid.currencycamera.domain.AmountFormatter
import com.vaporsquid.currencycamera.domain.PriceConverter
import com.vaporsquid.currencycamera.scanner.api.TextParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal

/**
 * ViewModel for the calculator content. Holds rows of from/to amounts; editing one side of a row
 * converts the amount into the other side's currency.
 *
 * @param textParser Validates and parses the typed amounts.
 * @param priceConverter Converts amounts between the selected currencies.
 * @param amountFormatter Writes the converted amounts and totals in the user's number style.
 */
class CalculatorViewModel(
    private val textParser: TextParser,
    private val priceConverter: PriceConverter,
    private val amountFormatter: AmountFormatter,
) : ViewModel() {

    /** The character the numpad's separator key types, from the user's number style. */
    val decimalSeparator: StateFlow<Char> = amountFormatter.numberStyle
        .map { it.decimalSeparator() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, amountFormatter.decimalSeparator)

    private val _rows = MutableStateFlow(listOf(CalculatorRow(id = 0)))

    /** The calculator rows. Starts with a single empty row; more are added via [insertRowAfter]. */
    val rows = _rows.asStateFlow()

    /**
     * Sum of each column's amounts, formatted to its currency's decimal places. Blank and
     * half-typed (malformed) amounts are skipped. Also updates when the currencies change, so
     * the number of decimal places follows them, and when the number style changes.
     */
    val totals: StateFlow<Totals> = combine(
        _rows,
        priceConverter.currencyDataState,
        amountFormatter.numberStyle
    ) { rows, _, _ -> totalsOf(rows) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, totalsOf(_rows.value))

    private fun totalsOf(rows: List<CalculatorRow>): Totals {
        val fromIso = priceConverter.fromIsoCode()
        val toIso = priceConverter.toIsoCode()
        return Totals(
            from = sum(rows.map { it.fromText }, fromIso),
            to = sum(rows.map { it.toText }, toIso),
        )
    }

    private fun sum(amounts: List<String>, iso: String): String {
        val total = amounts
            .filter { it.isNotBlank() }
            .map { textParser.parsePriceText(it, iso) }
            .filter { it.status != TextParser.Status.MALFORMED }
            .mapNotNull { it.value }
            .fold(BigDecimal.ZERO, BigDecimal::add)
        return amountFormatter.formatEditable(total, TextParser.currencyExponent(iso))
    }

    private var nextId = 1L

    /**
     * Inserts a new empty row directly below the row with [id], unless the [side] the user is
     * editing is empty or zero.
     *
     * @return the id of the new row, or null if no row was added.
     */
    fun insertRowAfter(id: Long, side: Side): Long? {
        val row = _rows.value.firstOrNull { it.id == id } ?: return null
        val text = when (side) {
            Side.FROM -> row.fromText
            Side.TO -> row.toText
        }
        if (text.isZeroOrBlank()) return null

        val newRow = CalculatorRow(id = nextId++)
        _rows.update { rows ->
            val index = rows.indexOfFirst { it.id == id }
            if (index < 0) rows + newRow
            else rows.toMutableList().apply { add(index + 1, newRow) }
        }
        return newRow.id
    }

    /** True for "", "0", "0.", "0.00", "0,0" etc. */
    private fun String.isZeroOrBlank() = filter { it.isDigit() }.all { it == '0' }

    /**
     * Removes the row with [id] unless it is the only row.
     *
     * @return the id of the row that should receive focus (the one above, or below if the first
     * row was removed), or null if nothing was removed.
     */
    fun deleteRow(id: Long): Long? {
        val rows = _rows.value
        if (rows.size <= 1) return null
        val index = rows.indexOfFirst { it.id == id }
        if (index < 0) return null
        val focusId = if (index > 0) rows[index - 1].id else rows[1].id
        _rows.update { current -> current.filterNot { it.id == id } }
        return focusId
    }

    /** Clear: empties both amounts of the row with [id], leaving the other rows alone. */
    fun clearRow(id: Long) = updateRow(id) {
        it.copy(fromText = "", toText = "", lastEdited = null)
    }

    /**
     * All clear: replaces every row with a single empty one.
     *
     * @return the id of the new row.
     */
    fun clearAll(): Long {
        val row = CalculatorRow(id = nextId++)
        _rows.value = listOf(row)
        return row.id
    }

    init {
        // Re-convert every row when the selected currencies, their rates or the number style
        // change.
        viewModelScope.launch {
            combine(
                priceConverter.currencyDataState.map {
                    Triple(
                        it?.fromCurrencyData?.isoCode,
                        it?.toCurrencyData?.isoCode,
                        it?.conversionRate
                    )
                },
                amountFormatter.numberStyle
            ) { currencies, style -> currencies to style }
                .distinctUntilChanged()
                .collect { recalculateAll() }
        }
    }

    /** Called when the "from" amount of the row with [id] changes. */
    fun onFromAmountChanged(id: Long, text: String) = updateRow(id) {
        it.copy(fromText = text, lastEdited = Side.FROM).recalculated()
    }

    /** Called when the "to" amount of the row with [id] changes. */
    fun onToAmountChanged(id: Long, text: String) = updateRow(id) {
        it.copy(toText = text, lastEdited = Side.TO).recalculated()
    }

    private fun updateRow(id: Long, transform: (CalculatorRow) -> CalculatorRow) {
        _rows.update { rows -> rows.map { if (it.id == id) transform(it) else it } }
    }

    private fun recalculateAll() {
        _rows.update { rows -> rows.map { it.recalculated() } }
    }

    /** Rebuilds the side that was not last edited from the side that was. */
    private fun CalculatorRow.recalculated(): CalculatorRow = when (lastEdited) {
        Side.FROM -> copy(
            toText = convert(fromText, priceConverter.fromIsoCode(), priceConverter.toIsoCode(), toText) {
                priceConverter.convertPrice(it)
            }
        )
        Side.TO -> copy(
            fromText = convert(toText, priceConverter.toIsoCode(), priceConverter.fromIsoCode(), fromText) {
                priceConverter.reverseConvertPrice(it)
            }
        )
        null -> this
    }

    /**
     * Parses [input] in [inputIso] and converts it into [outputIso].
     * Returns "" for blank input or when no rate is available, and [current] when the input is
     * malformed (e.g. mid-typing "12,") so the other column doesn't flicker.
     */
    private inline fun convert(
        input: String,
        inputIso: String,
        outputIso: String,
        current: String,
        conversion: (BigDecimal) -> BigDecimal?,
    ): String {
        if (input.isBlank()) return ""
        val parsed = textParser.parsePriceText(input, inputIso)
        val value = parsed.value
        if (parsed.status == TextParser.Status.MALFORMED || value == null) return current
        val converted = conversion(value) ?: return ""
        if (converted < BigDecimal.ZERO) return ""
        return amountFormatter.formatEditable(converted, TextParser.currencyExponent(outputIso))
    }

    enum class Side { FROM, TO }

    /** Column totals, as display strings. */
    data class Totals(val from: String = "", val to: String = "")

    /** A single calculator row: an amount in the "from" currency and its "to" counterpart. */
    data class CalculatorRow(
        val id: Long,
        val fromText: String = "",
        val toText: String = "",
        val lastEdited: Side? = null,
    )
}
