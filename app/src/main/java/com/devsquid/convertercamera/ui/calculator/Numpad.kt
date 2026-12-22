package com.devsquid.convertercamera.ui.calculator

import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.devsquid.convertercamera.R
import com.devsquid.convertercamera.ui.theme.Dimens
import java.text.DecimalFormatSymbols

/** Visible height of one key. */
private val KEY_HEIGHT = 52.dp
/** Visible space between keys. Touches in it still go to the nearest key. */
private val KEY_GAP = Dimens.spacingLarge
/** Height of one numpad row: a key plus half the gap above and below it. */
private val CELL_HEIGHT = KEY_HEIGHT + KEY_GAP
private val KEY_SHAPE = RoundedCornerShape(Dimens.cornerRadiusMedium)

/** A key press on the [Numpad]. */
sealed interface NumpadKey {
    /** Insert [text] (digits, or the decimal separator) at the cursor. */
    data class Insert(val text: String) : NumpadKey

    /** Delete the selection or the character before the cursor. */
    data object Backspace : NumpadKey

    /** All clear: reset the calculator. */
    data object Clear : NumpadKey

    /** Clear: empty both amounts of the current row only. */
    data object ClearRow : NumpadKey

    /** Start a new row below the current one. */
    data object Enter : NumpadKey
}

/**
 * On-screen number pad that replaces the system keyboard in the calculator.
 *
 * ```
 *  7   8   9   AC
 *  4   5   6   C
 *  1   2   3   ⌫
 *  00  0   .   ⏎
 * ```
 *
 * The keys can't take focus, so pressing them leaves the cursor in the amount field.
 *
 * @param decimalSeparator Shown on, and inserted by, the separator key. Defaults to the locale's.
 */
@Composable
fun Numpad(
    onKey: (NumpadKey) -> Unit,
    modifier: Modifier = Modifier,
    decimalSeparator: Char = remember { DecimalFormatSymbols.getInstance().decimalSeparator },
) {
    val haptics = LocalHapticFeedback.current
    val press: (NumpadKey) -> Unit = {
        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
        onKey(it)
    }
    val clearRowDescription = stringResource(R.string.numpad_clear_row)
    val digitRows = listOf(
        listOf("7", "8", "9"),
        listOf("4", "5", "6"),
        listOf("1", "2", "3"),
        listOf("00", "0", decimalSeparator.toString()),
    )

    // No spacing between cells: each key draws itself inset by half the gap, but its touch area
    // fills the whole cell, so a press in a gap goes to the nearest key.
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                horizontal = Dimens.paddingMedium - KEY_GAP / 2,
                vertical = (Dimens.paddingSmall - KEY_GAP / 2).coerceAtLeast(0.dp)
            )
    ) {
        Column(modifier = Modifier.weight(3f)) {
            digitRows.forEach { keys ->
                Row {
                    keys.forEach { key ->
                        NumpadButton(
                            onClick = { press(NumpadKey.Insert(key)) },
                            modifier = Modifier
                                .weight(1f)
                                .height(CELL_HEIGHT)
                        ) {
                            Text(key, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            FunctionKey(onClick = { press(NumpadKey.Clear) }) {
                Text(
                    stringResource(R.string.numpad_all_clear),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            FunctionKey(onClick = { press(NumpadKey.ClearRow) }) {
                Text(
                    stringResource(R.string.numpad_clear),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics {
                        contentDescription = clearRowDescription
                    }
                )
            }
            FunctionKey(onClick = { press(NumpadKey.Backspace) }) {
                Icon(
                    Icons.AutoMirrored.Outlined.Backspace,
                    contentDescription = stringResource(R.string.numpad_backspace)
                )
            }
            NumpadButton(
                onClick = { press(NumpadKey.Enter) },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CELL_HEIGHT)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.KeyboardReturn,
                    contentDescription = stringResource(R.string.numpad_new_row)
                )
            }
        }
    }
}

/** A key in the right-hand column, in the secondary container color. */
@Composable
private fun FunctionKey(onClick: () -> Unit, content: @Composable () -> Unit) {
    NumpadButton(
        onClick = onClick,
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .height(CELL_HEIGHT),
        content = content
    )
}

/**
 * A key filling its cell: the whole cell (including its half of the gaps around it) is
 * clickable, while the key is drawn inset by half of [KEY_GAP], and the ripple stays inside it.
 */
@Composable
private fun NumpadButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            // Keep focus (and the cursor) in the amount field being edited.
            .focusProperties { canFocus = false }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(KEY_GAP / 2)
    ) {
        Surface(
            shape = KEY_SHAPE,
            color = containerColor,
            contentColor = contentColor,
            modifier = Modifier
                .fillMaxSize()
                .clip(KEY_SHAPE)
                .indication(interactionSource, ripple())
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun NumpadPreview() {
    Numpad(onKey = {}, decimalSeparator = '.')
}
