package com.wanderwildwood.cycle

import android.content.Intent
import android.content.res.Resources
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalCursorBlinkEnabled
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.wanderwildwood.cycle.cycle.Summary
import com.wanderwildwood.cycle.cycle.forecast
import com.wanderwildwood.cycle.cycle.summary
import com.wanderwildwood.cycle.data.CycleDatabase
import com.wanderwildwood.cycle.data.DayNote
import com.wanderwildwood.cycle.data.Store
import com.wanderwildwood.cycle.data.Loaded
import com.wanderwildwood.cycle.data.IMPORT_CAP
import com.wanderwildwood.cycle.data.readBytes
import com.wanderwildwood.cycle.ui.CalendarScreen
import com.wanderwildwood.cycle.ui.CycleTheme
import com.wanderwildwood.cycle.ui.DayScreen
import com.wanderwildwood.cycle.ui.FirstRunNotice
import com.wanderwildwood.cycle.ui.TodayScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Writes that have to finish even though the screen asking for them is going away.
 *
 * A note is saved as the day screen leaves the composition, and backing out of the app disposes
 * that composition and cancels anything `rememberCoroutineScope` handed out in the same breath —
 * so a note typed and then backed straight out of would race the cancellation and usually lose.
 * This scope belongs to the process instead of to a screen. It is never cancelled because there is
 * nothing left to cancel it for: if the process goes, the write was never going to land anyway.
 */
private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // What is kept here is about the body: no screenshots, and nothing in the Recents picture.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            // A blinking cursor is a repaint twice a second on an e-ink panel, for nothing.
            CompositionLocalProvider(LocalCursorBlinkEnabled provides false) {
                CycleTheme {
                    // From Android 15 the page is drawn under the status and navigation bars, so
                    // every screen is kept clear of them here, over a white that runs to the edges.
                    // Before that the system keeps the bars clear itself and this adds nothing. The
                    // keyboard is left to the day screen, whose imePadding counts only what this has
                    // not already taken.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.White)
                            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
                    ) {
                        App()
                    }
                }
            }
        }
    }
}

@Composable
private fun App() {
    val context = LocalContext.current
    val store = remember { Store(CycleDatabase.of(context).dao()) }
    val scope = rememberCoroutineScope()

    val days by store.days.collectAsState(initial = emptyList())
    val unknownLengths by store.unknownLengthStarts.collectAsState(initial = emptySet())
    val intensities by store.intensities.collectAsState(initial = emptyMap())
    val recorded by store.recordedDays.collectAsState(initial = emptySet())
    val positives by store.positiveTests.collectAsState(initial = emptyList())

    var empty by remember { mutableStateOf(false) }
    LaunchedEffect(days.size) { empty = store.isEmpty() }
    // A day with only a mood or a note is worth a backup too, before any period day exists.
    var nothingToBackUp by remember { mutableStateOf(true) }
    LaunchedEffect(days.size, recorded.size) { nothingToBackUp = store.dayCount() == 0 }

    // What the last import or backup did, in words. It stays until the next thing you do.
    var notice by remember { mutableStateOf<String?>(null) }

    // Reading a document you pick needs no permission of any kind: the picker hands back a URI
    // that is already granted. This is the whole reason the import works without a manifest line.
    val pick = rememberLauncherForActivityResult(
        FilesOpenDocument(writable = false)
    ) { uri: Uri? ->
        // On [writes], like a backup: a restore cut off halfway by the screen going would leave
        // part of the record in.
        if (uri != null) writes.launch {
            val res = context.resources
            val message = withContext(Dispatchers.IO) {
                runCatching {
                    // A record of years is well under a megabyte; a bigger file is not one.
                    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        readAtMost(input, IMPORT_CAP + 1)
                    }
                    // Either file you might be holding: one of our own backups, or a Period Tracker
                    // export. Sniffed rather than asked about -- at the point this
                    // matters you are rebuilding a lost phone.
                    when (val loaded = readBytes(bytes)) {
                        is Loaded.FromBackup -> {
                            store.restore(loaded.backup)
                            res.getQuantityString(R.plurals.notice_restored, loaded.days, loaded.days)
                        }
                        is Loaded.FromExport -> {
                            store.take(loaded.imported)
                            val n = loaded.imported.periods.size
                            res.getQuantityString(R.plurals.notice_imported, n, n)
                        }
                        Loaded.Unreadable -> res.getString(R.string.notice_unreadable)
                        Loaded.TooLarge -> res.getString(R.string.notice_too_large)
                    }
                }.getOrElse { res.getString(R.string.notice_import_failed) }
            }
            notice = message
        }
    }

    // Writing a document you name needs no permission either, the same way reading one does
    // not. This runs on [writes] rather than the screen's scope: a backup cancelled halfway leaves
    // a truncated file that still looks like a backup, which is worse than not having written one.
    val save = rememberLauncherForActivityResult(
        FilesCreateDocument("text/plain")
    ) { uri: Uri? ->
        if (uri != null) writes.launch {
            val res = context.resources
            notice = runCatching {
                val text = store.backup(LocalDate.now())
                val days = store.dayCount()
                // "wt": over an older backup, "w" alone can leave that file's tail after the new text.
                val out = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
                    ?: context.contentResolver.openOutputStream(uri)
                    ?: error("no output stream")
                out.bufferedWriter().use { it.write(text) }
                res.getQuantityString(R.plurals.notice_backed_up, days, days)
            }.getOrElse { res.getString(R.string.notice_backup_failed) }
        }
    }

    // Read again each time the app comes back, so an app left open overnight is on the new day.
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { today = LocalDate.now() }
    val bleedingToday = today in days
    val outlook = forecast(days, today, unknownLengths, positives)

    // Saved, so a font-size or language change does not drop the open day back to Today.
    var showingCalendar by rememberSaveable { mutableStateOf(false) }
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today)) }
    var openDay by rememberSaveable { mutableStateOf<LocalDate?>(null) }

    // Said once, before anything else: what this is not. The same words are in About.
    val prefs = remember { context.getSharedPreferences("first_run", android.content.Context.MODE_PRIVATE) }
    var noticeSeen by remember { mutableStateOf(prefs.getBoolean("medical_seen", false)) }
    if (!noticeSeen) {
        FirstRunNotice {
            prefs.edit().putBoolean("medical_seen", true).apply()
            noticeSeen = true
        }
    }

    openDay?.let { day ->
        BackHandler { openDay = null }
        DayDetail(
            store = store,
            day = day,
            today = today,
            isBleeding = day in days,
            intensity = intensities[day] ?: DEFAULT_INTENSITY,
            onSetBleeding = { bleeding ->
                scope.launch { if (bleeding) store.mark(day) else store.unmark(day) }
            },
            onSetIntensity = { level -> scope.launch { store.mark(day, level) } },
            onSave = { note -> writes.launch { store.write(note) } },
            onBack = { openDay = null },
        )
        return
    }

    if (showingCalendar) {
        BackHandler { showingCalendar = false }
        CalendarScreen(
            month = month,
            today = today,
            marked = days.toSet(),
            recorded = recorded,
            forecast = outlook,
            onPreviousMonth = { month = month.minusMonths(1) },
            onNextMonth = { month = month.plusMonths(1) },
            // Tapping a day opens it rather than marking it. The one-tap mark lives on the today
            // screen, where it is the thing you came to do; on the calendar a stray tap while
            // paging months would otherwise write to your record with nothing to show it happened.
            onOpenDay = { day -> openDay = day },
            onThisMonth = { month = YearMonth.from(today) },
            onBack = { showingCalendar = false },
        )
        return
    }

    TodayScreen(
        today = today,
        bleedingToday = bleedingToday,
        forecast = outlook,
        offerImport = empty,
        onMarkToday = { scope.launch { store.mark(today) } },
        onUnmarkToday = { scope.launch { store.unmark(today) } },
        onOpenCalendar = {
            month = YearMonth.from(today)
            showingCalendar = true
        },
        onSend = {
            // The app cannot reach the network. Whatever you pick here does the sending, over
            // whichever channel you already trust, and only if you pick something.
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, summary(today, bleedingToday, outlook).words(context.resources))
            }
            runCatching { context.startActivity(Intent.createChooser(send, null)) }
                .onFailure { notice = context.getString(R.string.notice_send_failed) }
        },
        onImport = { pick.launch(arrayOf("text/plain", "text/*", "*/*")) },
        offerBackup = !nothingToBackUp,
        onBackUp = { save.launch("cycle-backup-$today.txt") },
        notice = notice,
        onDismissNotice = { notice = null },
    )
}

private fun readAtMost(input: java.io.InputStream, limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(64 * 1024)
    while (out.size() < limit) {
        val n = input.read(buf, 0, minOf(buf.size, limit - out.size()))
        if (n < 0) break
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

/** Marked without saying how heavy, which is most of them. */
private const val DEFAULT_INTENSITY = 2

private val DayAndDate = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())

/**
 * The line that goes out through "Send to…", in the reader's language.
 *
 * "Expected", not "due", and "later than expected", not "late".
 *
 * A date worked out from the median of three cycles is a guess, and it stays a guess after
 * thirty of them: more history makes it better, never certain. "Due" is the language of a
 * timetable, and against a timetable a body that arrives on its own schedule is at fault —
 * so the app was quietly reporting a failure of hers whenever its own arithmetic missed.
 * The estimate is the thing that was wrong. This says so, in the same breath and no more
 * words than before.
 */
private fun Summary.words(resources: Resources): String = when (this) {
    is Summary.Bleeding -> resources.getString(R.string.summary_day_of_period, day)
    is Summary.Started -> resources.getString(R.string.summary_started, on.format(DayAndDate))
    Summary.NothingYet -> resources.getString(R.string.summary_nothing_yet)
    is Summary.Expected -> when {
        days > 1 -> resources.getQuantityString(
            if (rough) R.plurals.summary_expected_in_rough else R.plurals.summary_expected_in,
            days, on.format(DayAndDate), days,
        )
        days == 1 -> resources.getString(
            if (rough) R.string.summary_expected_tomorrow_rough else R.string.summary_expected_tomorrow,
        )
        days == 0 -> resources.getString(
            if (rough) R.string.summary_expected_today_rough else R.string.summary_expected_today,
        )
        else -> resources.getQuantityString(
            if (rough) R.plurals.summary_later_rough else R.plurals.summary_later,
            -days, -days,
        )
    }
}

/**
 * Wait for the day's note before drawing the screen.
 *
 * Room's flow emits once for a day with no note as well as one with, so this only blanks for the
 * length of a query. Handing [DayScreen] a null it would seed itself from and then replacing it a
 * frame later would clear anything you had already started typing.
 */
@Composable
private fun DayDetail(
    store: Store,
    day: LocalDate,
    today: LocalDate,
    isBleeding: Boolean,
    intensity: Int,
    onSetBleeding: (Boolean) -> Unit,
    onSetIntensity: (Int) -> Unit,
    onSave: (DayNote) -> Unit,
    onBack: () -> Unit,
) {
    val loaded by produceState<List<DayNote?>?>(initialValue = null, key1 = day) {
        store.note(day).collect { value = listOf(it) }
    }
    val held = loaded ?: return

    DayScreen(
        day = day,
        today = today,
        isBleeding = isBleeding,
        intensity = intensity,
        stored = held.first(),
        onSetBleeding = onSetBleeding,
        onSetIntensity = onSetIntensity,
        onSave = onSave,
        onBack = onBack,
    )
}
