package com.devsquid.convertercamera.ui.calculator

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.DividerDefaults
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.devsquid.convertercamera.ui.calculator.CalculatorViewModel.CalculatorRow
import com.devsquid.convertercamera.ui.calculator.CalculatorViewModel.Side
import com.devsquid.convertercamera.ui.theme.Dimens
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
    contentPadding: PaddingValues,
    /** Increment to refocus the last-edited field and show the keyboard. */
    showKeyboardRequest: Int,
    modifier: Modifier = Modifier,
    viewModel: CalculatorViewModel = koinViewModel(),
) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    CalculatorContent(
        rows = rows,
        fromSymbol = fromSymbol,
        toSymbol = toSymbol,
        contentPadding = contentPadding,
        onFromAmountChanged = viewModel::onFromAmountChanged,
        onToAmountChanged = viewModel::onToAmountChanged,
        onNewRow = viewModel::insertRowAfter,
        onDeleteRow = viewModel::deleteRow,
        showKeyboardRequest = showKeyboardRequest,
        modifier = modifier,
    )
}

/** A field the UI should move focus to once it has been composed. */
private data class FocusTarget(val rowId: Long, val side: Side)

@Composable
fun CalculatorContent(
    rows: List<CalculatorRow>,
    fromSymbol: String,
    toSymbol: String,
    contentPadding: PaddingValues,
    onFromAmountChanged: (Long, String) -> Unit,
    onToAmountChanged: (Long, String) -> Unit,
    /** Inserts a row below the given row id; returns the new row's id, or null if refused. */
    onNewRow: (Long, Side) -> Long?,
    /** Deletes the given row and returns the id of the row to focus, or null if not deleted. */
    onDeleteRow: (Long) -> Long?,
    modifier: Modifier = Modifier,
    /** Increment to refocus the last-edited field and show the keyboard. */
    showKeyboardRequest: Int = 0,
) {
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current

    // The field that last had focus, so showing the keyboard again returns to it.
    var lastFocused by remember { mutableStateOf<FocusTarget?>(null) }

    // Start with the first "from" field focused so the keyboard opens on entering the screen.
    var pendingFocus by remember {
        mutableStateOf(rows.firstOrNull()?.let { FocusTarget(it.id, Side.FROM) })
    }

    // Requests made from the app frame's toolbar. Ignore the value we started with, since the
    // screen already focuses the first field on entry.
    val initialKeyboardRequest = remember { showKeyboardRequest }
    LaunchedEffect(showKeyboardRequest) {
        if (showKeyboardRequest == initialKeyboardRequest) return@LaunchedEffect
        pendingFocus = lastFocused?.takeIf { target -> rows.any { it.id == target.rowId } }
            ?: rows.firstOrNull()?.let { FocusTarget(it.id, Side.FROM) }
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

    Column(modifier = modifier.fillMaxSize().padding(contentPadding)) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(vertical = Dimens.paddingMedium),
            modifier = Modifier
                .weight(1f)
                .padding(Dimens.paddingMedium)
                .fillMaxWidth()
                // Continuous separator between the two columns (rows are symmetric, so it's centred).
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
                        keyboard?.show()
                        pendingFocus = null
                    }
                }

                val deleteRow = { side: Side ->
                    onDeleteRow(row.id)?.let { pendingFocus = FocusTarget(it, side) }
                }

                // The row holding the cursor is "selected" and drawn bold.
                val isSelected = lastFocused?.rowId == row.id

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
                        onEnter = {
                            onNewRow(row.id, Side.FROM)?.let { pendingFocus = FocusTarget(it, Side.FROM) }
                        },
                        onBackspaceWhenEmpty = { deleteRow(Side.FROM) },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(fromFocus)
                            .onFocusChanged {
                                if (it.isFocused) lastFocused = FocusTarget(row.id, Side.FROM)
                            }
                    )
                    AmountField(
                        value = row.toText,
                        symbol = toSymbol,
                        bold = isSelected,
                        onValueChange = { onToAmountChanged(row.id, it) },
                        onEnter = {
                            onNewRow(row.id, Side.TO)?.let { pendingFocus = FocusTarget(it, Side.TO) }
                        },
                        onBackspaceWhenEmpty = { deleteRow(Side.TO) },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(toFocus)
                            .onFocusChanged {
                                if (it.isFocused) lastFocused = FocusTarget(row.id, Side.TO)
                            }
                    )
                }
            }
        }
    }
}

/**
 * Compact, borderless, left-aligned numeric field with a faded currency symbol in front.
 * Enter/Next calls [onEnter]; backspace on an empty field calls [onBackspaceWhenEmpty].
 */
@Composable
private fun AmountField(
    value: String,
    symbol: String,
    /** Bold amount text (for the selected row). The currency symbol is always regular. */
    bold: Boolean,
    onValueChange: (String) -> Unit,
    onEnter: () -> Unit,
    onBackspaceWhenEmpty: () -> Unit,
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
    // Report user edits.
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { text ->
            if (text != currentValue) currentOnValueChange(text)
        }
    }

    BasicTextField(
        state = state,
        inputTransformation = StripLeadingZeros,
        modifier = modifier.onPreviewKeyEvent { event ->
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
        // Wrap long amounts onto extra lines instead of scrolling horizontally.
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
                Spacer(Modifier.width(Dimens.paddingMedium))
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

@Preview(showBackground = true)
@Composable
private fun CalculatorContentPreview() {
    CalculatorContent(
        rows = listOf(
            CalculatorRow(id = 0, fromText = "1500", toText = "10.05"),
            CalculatorRow(id = 1),
        ),
        fromSymbol = "¥",
        toSymbol = "$",
        contentPadding = PaddingValues(),
        onFromAmountChanged = { _, _ -> },
        onToAmountChanged = { _, _ -> },
        onNewRow = { id, _ -> id + 1 },
        onDeleteRow = { null },
    )
}
