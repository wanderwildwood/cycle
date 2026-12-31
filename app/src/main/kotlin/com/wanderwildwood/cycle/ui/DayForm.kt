package com.wanderwildwood.cycle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mudita.mmd.components.text.TextMMD

/*
 * The day's form: a bold small heading per group, under it the words as plain text in even
 * columns, a chosen one filled black, and a dotted rule below. Every word is on the page and is
 * pressed where it stands.
 */

/** What a word is to a screen reader: one of several, ticked or not by itself, or a plain press. */
enum class WordKind { OneOf, Tick, Press }

/** One word of a group. [spoken] is what a screen reader says where the word alone says too little. */
class Word(
    val label: String,
    val kind: WordKind,
    val on: Boolean = false,
    val spoken: String? = null,
    val onPress: () -> Unit,
)

/** The shortest a word's touch target is. */
private val WORD_MIN = 48.dp

/** What a cell takes beside its word, both sides together: the gap between fills and the inset. */
private val CELL_GAP = 2.dp
private val CELL_INSET = 2.dp

/** Three columns if the widest word fits a third of [width], else two, else one. All in pixels. */
internal fun formColumns(widest: Int, width: Int): Int = (3 downTo 2).firstOrNull { widest <= width / it } ?: 1

/**
 * The words' places by index, row by row, in the order given. A word wider than a [cell] (one you
 * typed yourself can be) has a row to itself, so it is never cut.
 */
internal fun formRows(widths: List<Int>, columns: Int, cell: Int): List<List<Int>> {
    val rows = mutableListOf<List<Int>>()
    var row = mutableListOf<Int>()
    widths.forEachIndexed { i, width ->
        val alone = width > cell
        if (row.isNotEmpty() && (alone || row.size == columns)) {
            rows += row
            row = mutableListOf()
        }
        if (alone) rows += listOf(i) else row += i
    }
    if (row.isNotEmpty()) rows += row
    return rows
}

/**
 * A heading and its words. The columns are decided by the first [fixed] words (the app's own), so
 * a long word you typed does not thin out the rest. [below] stands between the words and the rule.
 */
@Composable
fun WordGroup(
    heading: String,
    words: List<Word>,
    fixed: Int = words.size,
    below: @Composable () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth()) {
        FormHeading(heading)
        val measurer = rememberTextMeasurer()
        // Measured bold, as a chosen word is drawn, so choosing one never moves the others.
        val bold = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold)
        val density = LocalDensity.current
        val spare = with(density) { ((CELL_GAP + CELL_INSET) * 2).roundToPx() }
        // The widest single word of each label: a label of two words may take two lines.
        val widths = words.map { word ->
            word.label.split(' ').maxOf { measurer.measure(it, bold, softWrap = false).size.width } + spare
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = constraints.maxWidth
            val columns = formColumns(widths.take(fixed).maxOrNull() ?: 0, width)
            Column(Modifier.fillMaxWidth()) {
                formRows(widths, columns, width / columns).forEach { row ->
                    val alone = row.size == 1 && widths[row[0]] > width / columns
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                        row.forEach { i -> WordCell(words[i], Modifier.weight(1f).fillMaxHeight()) }
                        if (!alone) repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        below()
        GroupRule()
    }
}

@Composable
fun FormHeading(text: String) {
    TextMMD(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 4.dp).semantics { heading() },
    )
}

/** The dotted rule under a group, with its room above and below. */
@Composable
private fun GroupRule() {
    DottedRule(Modifier.padding(vertical = 4.dp), start = 0.dp)
}

@Composable
private fun WordCell(word: Word, modifier: Modifier) {
    val press = when (word.kind) {
        WordKind.OneOf -> Modifier.selectable(
            selected = word.on,
            interactionSource = null,
            indication = null,
            role = Role.RadioButton,
            onClick = word.onPress,
        )
        WordKind.Tick -> Modifier.toggleable(
            value = word.on,
            interactionSource = null,
            indication = null,
            role = Role.Checkbox,
            onValueChange = { word.onPress() },
        )
        WordKind.Press -> Modifier.clickable(
            interactionSource = null,
            indication = null,
            role = Role.Button,
            onClick = word.onPress,
        )
    }
    val spoken = word.spoken
    Box(
        modifier = modifier
            .heightIn(min = WORD_MIN)
            .then(press)
            .then(if (spoken == null) Modifier else Modifier.semantics { contentDescription = spoken })
            .padding(horizontal = CELL_GAP, vertical = 4.dp),
        propagateMinConstraints = true,
    ) {
        Box(
            modifier = if (word.on) {
                Modifier.background(MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
            } else {
                Modifier
            },
            contentAlignment = Alignment.Center,
        ) {
            TextMMD(
                text = word.label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (word.on) FontWeight.Bold else FontWeight.Normal,
                color = if (word.on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = CELL_INSET, vertical = 4.dp),
            )
        }
    }
}
