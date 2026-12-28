package com.vaporsquid.currencycamera.ui.calculator

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.res.stringResource
import com.vaporsquid.currencycamera.R
import com.vaporsquid.currencycamera.ui.calculator.CalculatorViewModel.Totals
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.InterceptPlatformTextInput
import kotlinx.coroutines.awaitCancellation
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vaporsquid.currencycamera.ui.calculator.CalculatorViewModel.CalculatorRow
import com.vaporsquid.currencycamera.ui.calculator.CalculatorViewModel.Side
import com.vaporsquid.currencycamera.ui.theme.Dimens
import com.vaporsquid.currencycamera.ui.theme.PreviewTheme
import com.vaporsquid.currencycamera.ui.theme.ScreenPreviews
import com.vaporsquid.currencycamera.ui.theme.ThemePreviews
import org.koin.androidx.compose.koinViewModel

private const val SYMBOL_ALPHA = 0.6f

/**
 * Removes line breaks (the field wraps visually but holds a single number) and leading zeros as
 * the user types ("007" -> "7", "00" -> "0"), while keeping a single zero in front of a
 * separator ("0.5", "0,5").
 */
private val StripLeadingZeros = InputTransformation {
    for (i in length - 1 downTo 0) {
        if (charAt(i) == '\n' || charAt(i) == '\r') delete(i, i + 1)
    }
    val text = asCharSequence()
    var zeros = 0
    while (zeros < text.length - 1 && text[zeros] == '0' && text[zeros + 1].isDigit()) zeros++
    if (zeros > 0) delete(0, zeros)
}

@Composable
fun CalculatorRoute(
    fromSymbol: String,
    toSymbol: String,
    fromName: String,
    toName: String,
    fromIsoCode: String,
    toIsoCode: String,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    viewModel: CalculatorViewModel = koinViewModel(),
) {
    with (viewModel) {
        val rows by rows.collectAsStateWithLifecycle()
        val totals by totals.collectAsStateWithLifecycle()
        val decimalSeparator by decimalSeparator.collectAsStateWithLifecycle()
        CalculatorContent(
            rows = rows,
            totals = totals,
            decimalSeparator = decimalSeparator,
            fromSymbol = fromSymbol,
            toSymbol = toSymbol,
            fromName = fromName,
            toName = toName,
            fromIsoCode = fromIsoCode,
            toIsoCode = toIsoCode,
            contentPadding = contentPadding,
            onFromAmountChanged = ::onFromAmountChanged,
            onToAmountChanged = ::onToAmountChanged,
            onNewRow = ::insertRowAfter,
            onDeleteRow = ::deleteRow,
            onClearAll = ::clearAll,
            onClearRow = ::clearRow,
            modifier = modifier,
        )
    }
}

/** A field the UI should move focus to once it has been composed. */
private data class FocusTarget(val rowId: Long, val side: Side)

@Composable
fun CalculatorContent(
    rows: List<CalculatorRow>,
    totals: Totals,
    decimalSeparator: Char,
    fromSymbol: String,
    toSymbol: String,
    fromName: String,
    toName: String,
    fromIsoCode: String,
    toIsoCode: String,
    contentPadding: PaddingValues,
    onFromAmountChanged: (Long, String) -> Unit,
    onToAmountChanged: (Long, String) -> Unit,
    onNewRow: (Long, Side) -> Long?,
    onDeleteRow: (Long) -> Long?,
    onClearAll: () -> Long,
    onClearRow: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()

    // The field that last had focus; the numpad types into it.
    var lastFocused by remember { mutableStateOf<FocusTarget?>(null) }
    var lastFocusedState by remember { mutableStateOf<TextFieldState?>(null) }
    var anyFieldFocused by remember { mutableStateOf(false) }

    // Start with the first "from" field focused so typing goes there on entering the screen.
    var pendingFocus by remember {
        mutableStateOf(rows.firstOrNull()?.let { FocusTarget(it.id, Side.FROM) })
    }

    val onNumpadKey: (NumpadKey) -> Unit = { key ->
        // Ignore a field whose row has since been deleted.
        val target = lastFocused?.takeIf { t -> rows.any { it.id == t.rowId } }
        val field = lastFocusedState?.takeIf { target != null }
        when (key) {
            NumpadKey.Clear -> pendingFocus = FocusTarget(onClearAll(), Side.FROM)
            NumpadKey.ClearRow -> if (target != null) onClearRow(target.rowId)
            NumpadKey.Enter -> if (target != null) {
                onNewRow(target.rowId, target.side)?.let {
                    pendingFocus = FocusTarget(it, target.side)
                }
            }
            NumpadKey.Backspace -> if (target != null && field != null) {
                if (field.text.isEmpty()) {
                    onDeleteRow(target.rowId)?.let { pendingFocus = FocusTarget(it, target.side) }
                } else {
                    field.edit { backspace() }
                }
            }
            is NumpadKey.Insert -> field?.edit { insertAtCursor(key.text) }
        }
        // Typing after focus moved elsewhere brings the cursor back to the edited field.
        if (!anyFieldFocused && pendingFocus == null && target != null) pendingFocus = target
    }

    // Make sure the target row is on screen so it can be composed and focused.
    LaunchedEffect(pendingFocus, rows) {
        val target = pendingFocus ?: return@LaunchedEffect
        val index = rows.indexOfFirst { it.id == target.rowId }
        if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.index == index }) {
            listState.animateScrollToItem(index)
        }
    }

    val separatorColor = MaterialTheme.colorScheme.outline

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(contentPadding)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(Dimens.paddingMedium)
                // Continuous separator between the two columns, through the header and the rows
                // (both are symmetric, so it's centred).
                .drawBehind {
                    val x = size.width / 2
                    drawLine(
                        color = separatorColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = DividerDefaults.Thickness.toPx()
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.paddingExtraLarge),
                horizontalArrangement = Arrangement.spacedBy(Dimens.paddingExtraLarge)
            ) {
                ColumnHeader(fromName, Modifier.weight(1f))
                ColumnHeader(toName, Modifier.weight(1f))
            }
            // The numpad below replaces the system keyboard: swallow the fields' requests for it.
            InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
                AmountRows(
                    rows = rows,
                    listState = listState,
                    fromSymbol = fromSymbol,
                    toSymbol = toSymbol,
                    selectedRowId = lastFocused?.rowId,
                    pendingFocus = pendingFocus,
                    onFocusConsumed = { pendingFocus = null },
                    onFieldFocused = { target, state ->
                        lastFocused = target
                        lastFocusedState = state
                    },
                    onFromAmountChanged = onFromAmountChanged,
                    onToAmountChanged = onToAmountChanged,
                    onNewRow = { id, side ->
                        onNewRow(id, side)?.let { pendingFocus = FocusTarget(it, side) }
                    },
                    onDeleteRow = { id, side ->
                        onDeleteRow(id)?.let { pendingFocus = FocusTarget(it, side) }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onFocusChanged { anyFieldFocused = it.hasFocus }
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.paddingExtraLarge)
                    .padding(top = Dimens.paddingMedium),
                horizontalArrangement = Arrangement.spacedBy(Dimens.paddingExtraLarge)
            ) {
                ColumnTotal(fromIsoCode, fromSymbol, totals.from, Modifier.weight(1f))
                ColumnTotal(toIsoCode, toSymbol, totals.to, Modifier.weight(1f))
            }
        }
        Numpad(onKey = onNumpadKey, decimalSeparator = decimalSeparator)
    }
}

@Composable
private fun AmountRows(
    rows: List<CalculatorRow>,
    listState: LazyListState,
    fromSymbol: String,
    toSymbol: String,
    selectedRowId: Long?,
    pendingFocus: FocusTarget?,
    onFocusConsumed: () -> Unit,
    onFieldFocused: (FocusTarget, TextFieldState) -> Unit,
    onFromAmountChanged: (Long, String) -> Unit,
    onToAmountChanged: (Long, String) -> Unit,
    onNewRow: (Long, Side) -> Unit,
    onDeleteRow: (Long, Side) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(vertical = Dimens.paddingSmall),
        modifier = modifier
    ) {
        items(rows, key = { it.id }) { row ->
            val fromFocus = remember { FocusRequester() }
            val toFocus = remember { FocusRequester() }

            LaunchedEffect(pendingFocus) {
                val target = pendingFocus
                if (target?.rowId == row.id) {
                    when (target.side) {
                        Side.FROM -> fromFocus.requestFocus()
                        Side.TO -> toFocus.requestFocus()
                    }
                    onFocusConsumed()
                }
            }

            val isSelected = selectedRowId == row.id

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Dimens.paddingExtraLarge),
                horizontalArrangement = Arrangement.spacedBy(Dimens.paddingExtraLarge)
            ) {
                AmountField(
                    value = row.fromText,
                    symbol = fromSymbol,
                    bold = isSelected,
                    onValueChange = { onFromAmountChanged(row.id, it) },
                    onEnter = { onNewRow(row.id, Side.FROM) },
                    onBackspaceWhenEmpty = { onDeleteRow(row.id, Side.FROM) },
                    onFocused = { onFieldFocused(FocusTarget(row.id, Side.FROM), it) },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(fromFocus)
                )
                AmountField(
                    value = row.toText,
                    symbol = toSymbol,
                    bold = isSelected,
                    onValueChange = { onToAmountChanged(row.id, it) },
                    onEnter = { onNewRow(row.id, Side.TO) },
                    onBackspaceWhenEmpty = { onDeleteRow(row.id, Side.TO) },
                    onFocused = { onFieldFocused(FocusTarget(row.id, Side.TO), it) },
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(toFocus)
                )
            }
        }
    }
}

/**
 * Types [text] over the selection, as the field's own input would: at most one decimal
 * separator (a leading one gets a "0" in front), and no leading zeros.
 */
private fun TextFieldBuffer.insertAtCursor(text: String) {
    val start = selection.min
    val end = selection.max
    var insert = text
    if (text.any { !it.isDigit() }) {
        val rest = asCharSequence().removeRange(start, end)
        if (rest.any { it == '.' || it == ',' }) return
        if (start == 0) insert = "0$text"
    }
    replace(start, end, insert)
    selection = TextRange(start + insert.length)
    with(StripLeadingZeros) { transformInput() }
}

/** Deletes the selection, or the character before the cursor. */
private fun TextFieldBuffer.backspace() {
    when {
        !selection.collapsed -> delete(selection.min, selection.max)
        selection.start > 0 -> delete(selection.start - 1, selection.start)
        else -> return
    }
    with(StripLeadingZeros) { transformInput() }
}

/** A column's total: a small grey "Total (ISO)" label above the bold amount. */
@Composable
private fun ColumnTotal(
    isoCode: String,
    symbol: String,
    total: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.calculator_total, isoCode),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = symbol,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.alpha(SYMBOL_ALPHA)
            )
            Spacer(Modifier.width(Dimens.paddingMedium))
            Text(
                modifier = Modifier.alpha(0.7f),
                text = total,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

/** A currency's full name, in small grey text, above its column of amounts. */
@Composable
private fun ColumnHeader(name: String, modifier: Modifier = Modifier) {
    Text(
        text = name,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

/**
 * Compact, borderless, left-aligned numeric field with a faded currency symbol in front.
 * Enter/Next calls [onEnter]; backspace on an empty field calls [onBackspaceWhenEmpty].
 */
@Composable
private fun AmountField(
    value: String,
    symbol: String,
    bold: Boolean,
    onValueChange: (String) -> Unit,
    onEnter: () -> Unit,
    onBackspaceWhenEmpty: () -> Unit,
    onFocused: (TextFieldState) -> Unit,
    modifier: Modifier = Modifier,
) {
    // One style for symbol, text and placeholder so the size never changes.
    val textStyle = MaterialTheme.typography.headlineSmall.copy(
        color = MaterialTheme.colorScheme.onBackground,
        fontWeight = FontWeight.Normal,
    )
    val amountStyle = textStyle.copy(
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal
    )

    val state = rememberTextFieldState(value, TextRange(value.length))
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)

    // External updates (e.g. the converted amount) replace the text and put the cursor at the end.
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text != currentValue) currentOnValueChange(text)
        }
    }

    BasicTextField(
        state = state,
        inputTransformation = StripLeadingZeros,
        modifier = modifier
            .onFocusChanged { if (it.isFocused) onFocused(state) }
            .onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when {
                event.key == Key.Backspace && state.text.isEmpty() -> {
                    onBackspaceWhenEmpty()
                    true
                }
                // Multi-line fields would insert a newline on hardware Enter; add a row instead.
                event.key == Key.Enter || event.key == Key.NumPadEnter -> {
                    onEnter()
                    true
                }
                else -> false
            }
        },
        lineLimits = TextFieldLineLimits.MultiLine(),
        textStyle = amountStyle,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Next
        ),
        onKeyboardAction = { onEnter() },
        decorator = { innerTextField ->
            Row(
                // Keep the symbol beside the first line when the amount wraps.
                verticalAlignment = Alignment.Top,
                modifier = Modifier.padding(vertical = Dimens.paddingSmall)
            ) {
                Text(
                    text = symbol,
                    style = textStyle,
                    modifier = Modifier.alpha(SYMBOL_ALPHA)
                )
                Spacer(Modifier.width(Dimens.paddingSmall))
                Box(Modifier.weight(1f)) {
                    if (state.text.isEmpty()) {
                        Text("0", style = amountStyle, modifier = Modifier.alpha(SYMBOL_ALPHA))
                    }
                    innerTextField()
                }
            }
        }
    )
}

@Composable
private fun PreviewCalculatorContent(rows: List<CalculatorRow>, totals: Totals) {
    PreviewTheme {
        CalculatorContent(
            rows = rows,
            totals = totals,
            decimalSeparator = '.',
            fromSymbol = "¥",
            toSymbol = "$",
            fromName = "Japanese Yen",
            toName = "US Dollar",
            fromIsoCode = "JPY",
            toIsoCode = "USD",
            contentPadding = PaddingValues(),
            onFromAmountChanged = { _, _ -> },
            onToAmountChanged = { _, _ -> },
            onNewRow = { id, _ -> id + 1 },
            onDeleteRow = { null },
            onClearAll = { 0 },
            onClearRow = {},
        )
    }
}

@ScreenPreviews
@Composable
private fun CalculatorContentPreview() {
    PreviewCalculatorContent(
        rows = listOf(
            CalculatorRow(id = 0, fromText = "1500", toText = "10.05", lastEdited = Side.FROM),
            CalculatorRow(id = 1, fromText = "2980", toText = "19.97", lastEdited = Side.FROM),
            CalculatorRow(id = 2, fromText = "74.52", toText = "0.5", lastEdited = Side.TO),
            CalculatorRow(id = 3),
        ),
        totals = Totals(from = "4554.52", to = "30.52"),
    )
}

@ScreenPreviews
@Composable
private fun CalculatorContentEmptyPreview() {
    PreviewCalculatorContent(rows = listOf(CalculatorRow(id = 0)), totals = Totals("0", "0"))
}

@ThemePreviews
@Composable
private fun AmountFieldStatesPreview() {
    PreviewTheme {
        Column(Modifier.width(180.dp).padding(Dimens.paddingMedium)) {
            listOf(
                "" to false,
                "1500" to false,
                "1500" to true,
                "123456789012.3456" to false,
            ).forEach { [value, bold] ->
                AmountField(
                    value = value,
                    symbol = "¥",
                    bold = bold,
                    onValueChange = {},
                    onEnter = {},
                    onBackspaceWhenEmpty = {},
                    onFocused = {},
                )
            }
        }
    }
}

@ThemePreviews
@Composable
private fun ColumnTotalPreview() {
    PreviewTheme {
        Row(
            modifier = Modifier.padding(Dimens.paddingExtraLarge),
            horizontalArrangement = Arrangement.spacedBy(Dimens.paddingExtraLarge)
        ) {
            Column(Modifier.weight(1f)) {
                ColumnHeader("Japanese Yen")
                ColumnTotal("JPY", "¥", "4554.52")
            }
            Column(Modifier.weight(1f)) {
                ColumnHeader("US Dollar")
                ColumnTotal("USD", "$", "30.52")
            }
        }
    }
}
