package com.wanderwildwood.cycle.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import com.mudita.mmd.components.divider.HorizontalDividerMMD
import com.mudita.mmd.components.text.TextMMD
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.wanderwildwood.cycle.R
import com.wanderwildwood.cycle.data.DayNote
import com.wanderwildwood.cycle.data.MUCUS_VALUES
import com.wanderwildwood.cycle.data.TEST_NEGATIVE
import com.wanderwildwood.cycle.data.TEST_POSITIVE
import com.wanderwildwood.cycle.data.MAX_NOTE
import com.wanderwildwood.cycle.data.MAX_TAG
import com.wanderwildwood.cycle.data.capped
import com.wanderwildwood.cycle.data.cleanTag
import com.wanderwildwood.cycle.data.tagString
import com.wanderwildwood.cycle.data.tagsOf
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DayHeading = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.getDefault())

/**
 * The words offered for a day.
 *
 * Short lists on purpose. A long one is a scroll on a panel that redraws slowly, and every word you
 * never pick is a word you have to read past to reach the ones you do. These are a starting set,
 * not a considered vocabulary — they were chosen without anyone who has to use them, and
 * [tagString] keeps whatever is already recorded even after the lists change, so they can be
 * replaced once someone has lived with them.
 *
 * These English words are what gets stored and what saved days are matched against, so they stay
 * exactly as they are in every language. What is shown is [TAG_WORDS].
 */
val MOODS = listOf("Happy", "Calm", "Tired", "Low", "Anxious", "Irritable", "Energetic")

val SYMPTOMS = listOf(
    "Cramps", "Headache", "Backache", "Bloating", "Tender", "Nausea", "Acne", "Cravings", "Restless",
)

/** How each offered word is shown, by the stored word. A word of your own is shown as you typed it. */
private val TAG_WORDS = mapOf(
    "Happy" to R.string.day_mood_happy,
    "Calm" to R.string.day_mood_calm,
    "Tired" to R.string.day_mood_tired,
    "Low" to R.string.day_mood_low,
    "Anxious" to R.string.day_mood_anxious,
    "Irritable" to R.string.day_mood_irritable,
    "Energetic" to R.string.day_mood_energetic,
    "Cramps" to R.string.day_symptom_cramps,
    "Headache" to R.string.day_symptom_headache,
    "Backache" to R.string.day_symptom_backache,
    "Bloating" to R.string.day_symptom_bloating,
    "Tender" to R.string.day_symptom_tender,
    "Nausea" to R.string.day_symptom_nausea,
    "Acne" to R.string.day_symptom_acne,
    "Cravings" to R.string.day_symptom_cravings,
    "Restless" to R.string.day_symptom_restless,
)

/** How each stored [MUCUS_VALUES] entry is shown, in the same order. */
private val MUCUS_WORDS = listOf(R.string.day_mucus_eggwhite, R.string.day_mucus_watery, R.string.day_mucus_creamy)

/** What the three intensity buttons say, in order; the stored value is the index plus one. */
private val INTENSITIES = listOf(R.string.day_intensity_light, R.string.day_intensity_medium, R.string.day_intensity_heavy)

/**
 * One day, in full.
 *
 * Everything the database can hold about a day is on this one screen, because the alternative is
 * a second level of navigation on a phone where every screen change costs a full panel redraw.
 *
 * Bleeding and its intensity are written the moment you tap them: they move the prediction, and
 * the calendar behind this screen should already be right when you go back. The moods, symptoms,
 * intimacy and note are held here and written once on the way out — one write instead of one per
 * keystroke, which matters on this hardware. [DisposableEffect] covers the ways out that are not
 * the button, such as the back gesture; leaving the app from this screen writes too, as the app
 * goes out of sight, so a phone that then stops the app in the background loses nothing.
 */
@Composable
fun DayScreen(
    day: LocalDate,
    today: LocalDate,
    isBleeding: Boolean,
    intensity: Int,
    stored: DayNote?,
    onSetBleeding: (Boolean) -> Unit,
    onSetIntensity: (Int) -> Unit,
    onSave: (DayNote) -> Unit,
    onBack: () -> Unit,
) {
    // Seeded per day: moving to another day rebuilds the state rather than carrying yours over.
    var moods by remember(day, stored) { mutableStateOf(tagsOf(stored?.moods.orEmpty()).toSet()) }
    var symptoms by remember(day, stored) {
        mutableStateOf(tagsOf(stored?.symptoms.orEmpty()).toSet())
    }
    var intimacy by remember(day, stored) { mutableStateOf(stored?.intimacy ?: false) }
    var note by remember(day, stored) { mutableStateOf(stored?.note.orEmpty()) }
    var noteFull by remember(day, stored) { mutableStateOf(false) }
    var mucus by remember(day, stored) { mutableStateOf(stored?.mucus.orEmpty()) }
    var ovTest by remember(day, stored) { mutableStateOf(stored?.ovulationTest.orEmpty()) }

    val latest = rememberUpdatedState(
        DayNote(
            day = day.toEpochDay(),
            moods = tagString(moods, MOODS),
            symptoms = tagString(symptoms, SYMPTOMS),
            intimacy = intimacy,
            note = note,
            mucus = mucus,
            ovulationTest = ovTest,
        )
    )
    val save by rememberUpdatedState(onSave)
    DisposableEffect(day) { onDispose { save(latest.value) } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { save(latest.value) }

    // The keyboard takes room from the list and gives it back. Each time the room changes, or the
    // cursor goes into another field, the field being typed in is brought whole onto the page;
    // when the room comes back the page starts on a whole row again first.
    val list = rememberLazyListState()
    var listHeight by remember { mutableIntStateOf(0) }
    val typingIn = remember { mutableStateOf<BringIntoViewRequester?>(null) }
    LaunchedEffect(list) {
        var last = 0
        snapshotFlow { listHeight to typingIn.value }.collect { (height, field) ->
            if (last in 1 until height) list.scrollToItem(list.firstVisibleItemIndex)
            last = height
            withFrameNanos { }
            field?.bringIntoView()
        }
    }

    // The window is resized for the keyboard (adjustResize in the manifest) rather than slid up
    // under the status bar, so the date stays at the top and Done stays above the keys; the list
    // between them gives up the room. imePadding covers a window that is not resized for it.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .imePadding(),
    ) {
        TextMMD(
            text = day.format(DayHeading),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .semantics { heading() },
        )
        HorizontalDividerMMD(thickness = 3.dp)

        // A paged list, not a scrolling Column: it turns a page on whole rows to a swipe and
        // stops. A screen that coasts was the one screen in the app that did not behave like
        // the phone it is on.
        PagedColumn(
            modifier = Modifier
                .weight(1f)
                .padding(start = 16.dp, end = 8.dp, top = 4.dp)
                .onSizeChanged { listHeight = it.height },
            state = list,
            showCutRow = true,
        ) {
            // A day that has not happened yet is not yours to record, the same rule the calendar
            // already applies. You can still write a note against it.
            if (day <= today) {
                item {
                    val levels = INTENSITIES.mapIndexed { i, word ->
                        // Choosing how heavy also marks the day as bleeding; the chosen one again
                        // takes the day off.
                        val on = isBleeding && intensity == i + 1
                        Word(stringResource(word), WordKind.Tick, on = on) {
                            if (on) onSetBleeding(false) else onSetIntensity(i + 1)
                        }
                    }
                    WordGroup(stringResource(R.string.day_bleeding), levels)
                }
            }
            item {
                // Heading and words in one row, so a page never ends on a heading alone.
                Tags(
                    heading = stringResource(R.string.day_heading_mood),
                    vocabulary = MOODS,
                    chosen = moods,
                    onToggle = { tag -> moods = if (tag in moods) moods - tag else moods + tag },
                    onAdd = { tag -> moods = moods + tag },
                    typingIn = typingIn,
                )
            }
            item {
                Tags(
                    heading = stringResource(R.string.day_heading_symptoms),
                    vocabulary = SYMPTOMS,
                    chosen = symptoms,
                    onToggle = { tag -> symptoms = if (tag in symptoms) symptoms - tag else symptoms + tag },
                    onAdd = { tag -> symptoms = symptoms + tag },
                    typingIn = typingIn,
                )
            }
            if (day <= today) {
                item {
                    val none = Word(stringResource(R.string.day_mucus_none), WordKind.OneOf, on = mucus.isEmpty()) {
                        mucus = ""
                    }
                    val kinds = MUCUS_VALUES.mapIndexed { i, value ->
                        Word(stringResource(MUCUS_WORDS[i]), WordKind.OneOf, on = mucus == value) { mucus = value }
                    }
                    WordGroup(stringResource(R.string.day_heading_mucus), listOf(none) + kinds)
                }
                item {
                    // Tapping the chosen one again takes the test off the day.
                    val results = listOf(
                        TEST_POSITIVE to R.string.day_test_positive,
                        TEST_NEGATIVE to R.string.day_test_negative,
                    ).map { (value, word) ->
                        Word(stringResource(word), WordKind.OneOf, on = ovTest == value) {
                            ovTest = if (ovTest == value) "" else value
                        }
                    }
                    WordGroup(stringResource(R.string.day_heading_ovtest), results)
                }
            }
            item {
                val yes = Word(
                    label = stringResource(R.string.day_yes),
                    kind = WordKind.Tick,
                    on = intimacy,
                    spoken = stringResource(R.string.day_intimacy),
                ) { intimacy = !intimacy }
                WordGroup(stringResource(R.string.day_intimacy), listOf(yes))
            }
            item {
                Column {
                    FormHeading(stringResource(R.string.day_heading_note))
                    NoLearning {
                        BasicTextField(
                            value = note,
                            onValueChange = {
                                noteFull = it.length >= MAX_NOTE
                                note = capped(it, MAX_NOTE)
                            },
                            textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.Black),
                            cursorBrush = SolidColor(Color.Black),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .keptWhole(typingIn)
                                // Written on a line, as on a form.
                                .drawBehind {
                                    val y = size.height - 1.dp.toPx() / 2
                                    drawLine(Color.Black, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                                }
                                .padding(vertical = 10.dp),
                        )
                    }
                    if (noteFull) {
                        Spacer(Modifier.height(6.dp))
                        TextMMD(text = stringResource(R.string.day_note_full), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        HouseButton(
            label = stringResource(R.string.day_done),
            onClick = onBack,
            on = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/**
 * The offered words, then any you added yourself, then a way to add another.
 *
 * Words of your own are listed after the vocabulary rather than mixed into it, so the fixed list
 * stays in the order it was written and the ones you invented sit together where you left them.
 * They have to be drawn at all: [tagString] keeps a tag the vocabulary no longer contains, so a
 * word you typed and could not then see would be recorded against the day with no way to take it
 * off again.
 */
@Composable
private fun Tags(
    heading: String,
    vocabulary: List<String>,
    chosen: Set<String>,
    onToggle: (String) -> Unit,
    onAdd: (String) -> Unit,
    typingIn: MutableState<BringIntoViewRequester?>,
) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var typed by rememberSaveable { mutableStateOf("") }
    var typedFull by rememberSaveable { mutableStateOf(false) }

    val ownWords = (chosen - vocabulary.toSet()).sorted()

    val offered = vocabulary.map { tag ->
        val label = TAG_WORDS[tag]?.let { stringResource(it) } ?: tag
        Word(label, WordKind.Tick, on = tag in chosen) { onToggle(tag) }
    }
    val own = ownWords.map { tag -> Word(tag, WordKind.Tick, on = true) { onToggle(tag) } }
    val other = if (adding) {
        emptyList()
    } else {
        listOf(Word(stringResource(R.string.day_tag_other), WordKind.Press) { adding = true })
    }

    WordGroup(heading, offered + own + other, fixed = offered.size) {
        if (adding) {
            fun commit() {
                val tag = cleanTag(typed)
                if (tag.isNotEmpty()) onAdd(tag)
                typed = ""
                adding = false
            }

            // The field is where the next press goes, so it opens with the cursor in it and the
            // keyboard up, and the day screen moves the list until the field, and Add beside it, are
            // on the page: "Other…" at the foot of a page used to vanish and leave the field below
            // the fold, with no cursor in it.
            val field = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                withFrameNanos { }
                field.requestFocus()
            }

            Spacer(Modifier.height(8.dp))
            NoLearning {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    BasicTextField(
                        value = typed,
                        onValueChange = {
                            typedFull = it.length >= MAX_TAG
                            typed = capped(it, MAX_TAG)
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.Black),
                        cursorBrush = SolidColor(Color.Black),
                        // Enter commits, so the common case never needs the button beside it.
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { commit() }),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .focusRequester(field)
                            .keptWhole(typingIn)
                            .border(1.dp, Color.Black)
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    )
                    HouseButton(label = stringResource(R.string.day_tag_add), onClick = { commit() })
                }
            }
            if (typedFull) {
                Spacer(Modifier.height(6.dp))
                TextMMD(text = stringResource(R.string.day_tag_full), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/**
 * Marks a text field, border and all, as the one to keep on the page while the cursor is in it.
 * [typingIn] holds the field being typed in, or nothing; the day screen reads it.
 */
@Composable
private fun Modifier.keptWhole(typingIn: MutableState<BringIntoViewRequester?>): Modifier {
    val whole = remember { BringIntoViewRequester() }
    DisposableEffect(whole) { onDispose { if (typingIn.value === whole) typingIn.value = null } }
    return bringIntoViewRequester(whole).onFocusChanged {
        if (it.isFocused) typingIn.value = whole else if (typingIn.value === whole) typingIn.value = null
    }
}
