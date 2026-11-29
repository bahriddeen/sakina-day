package uz.sakina.ui.habits

import uz.sakina.ui.icons.Cupertino
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.Role
import uz.sakina.R
import uz.sakina.data.DayNote
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.HabitKind
import uz.sakina.ui.clock
import uz.sakina.ui.durationText
import uz.sakina.ui.prayerName
import uz.sakina.ui.repeatText
import uz.sakina.ui.components.DayMark
import uz.sakina.ui.components.MCard
import uz.sakina.ui.components.MonthCalendar
import uz.sakina.ui.components.OutlineButton
import uz.sakina.ui.components.Pill
import uz.sakina.ui.components.PrimaryButton
import uz.sakina.ui.components.ProgressRing
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.components.SectionLabel
import uz.sakina.ui.components.screenPadding
import uz.sakina.ui.formatUi
import uz.sakina.ui.icons.HabitPalette
import uz.sakina.ui.icons.IconTile
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

private val DATE = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

@Composable
fun HabitDetailScreen(activityId: Long, onBack: () -> Unit, onEdit: (Long) -> Unit = {}, vm: HabitDetailViewModel = hiltViewModel()) {
    LaunchedEffect(activityId) { vm.load(activityId) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val notes by vm.notes.collectAsStateWithLifecycle()
    val missing by vm.missing.collectAsStateWithLifecycle()
    LaunchedEffect(missing) { if (missing) onBack() }
    val u = ui ?: return
    HabitDetailContent(
        u, onBack = onBack, onToggle = vm::toggle, onStop = vm::stop, onRestart = vm::restart, onKeepGoing = vm::keepGoing,
        notes = notes, onSaveNote = vm::saveNote, onSetGoal = vm::setGoal, onEdit = { onEdit(u.activity.id) },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HabitDetailContent(
    ui: HabitDetailUi,
    onBack: () -> Unit,
    onToggle: (LocalDate) -> Unit,
    onStop: () -> Unit = {},
    onRestart: () -> Unit = {},
    onKeepGoing: () -> Unit = {},
    notes: List<DayNote> = emptyList(),
    onSaveNote: (LocalDate, String) -> Unit = { _, _ -> },
    onSetGoal: (Int?) -> Unit = {},
    onEdit: () -> Unit = {},
) {
    val s = ui.summary
    val a = ui.activity
    val quit = a.kind == HabitKind.QUIT
    val color = HabitPalette.color(a.colorKey)
    val strengthNow = ((ui.strength.lastOrNull()?.second ?: 0.0) * 100).roundToInt()
    var noteDay by remember { mutableStateOf<LocalDate?>(null) }
    var pickGoal by remember { mutableStateOf(false) }
    val noteDays = notes.associateBy { it.date }
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.habit_detail_title), onBack = onBack) {
            Icon(
                Cupertino.Pencil, stringResource(R.string.habit_edit_title), tint = Tokens.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onEdit).padding(6.dp),
            )
        }
        LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Who: icon, name, when, and the running streak at the end (flame and number).
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                    IconTile(a.iconKey, a.colorKey, a.category, size = 56.dp)
                    Column(Modifier.padding(start = 14.dp).weight(1f)) {
                        Text(a.title, style = Type.ScreenTitle.copy(fontSize = 22.sp))
                        Text(
                            a.description ?: if (quit) stringResource(R.string.habit_quit_tag) else habitWhen(a),
                            style = Type.Secondary,
                        )
                    }
                    val streakWords = androidx.compose.ui.platform.LocalContext.current.resources
                        .getQuantityString(if (quit) R.plurals.habit_clean_words else R.plurals.habit_streak_words, s.streak, s.streak)
                    StreakFlame(
                        s.streak,
                        Modifier.padding(start = 12.dp).clearAndSetSemantics { contentDescription = streakWords },
                    )
                }
            }
            // Best, this week, goal.
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(color) { Text(stringResource(R.string.habits_best, s.best), style = Type.Secondary.copy(fontSize = 13.sp, color = Tokens.Ink)) }
                    if (!ui.stopped && !quit && ui.week.scheduled > 0) {
                        Chip(color) { Text(stringResource(R.string.habit_this_week, ui.week.done, ui.week.scheduled), style = Type.Secondary.copy(fontSize = 13.sp, color = Tokens.Ink)) }
                    }
                    val goal = a.streakGoal
                    Chip(color, onClick = { pickGoal = true }) {
                        if (goal == null) {
                            Icon(Cupertino.Flag, null, tint = Tokens.TextSecondary, modifier = Modifier.size(16.dp))
                            Text(stringResource(R.string.habit_no_goal), style = Type.Secondary.copy(fontSize = 13.sp), modifier = Modifier.padding(start = 6.dp))
                        } else {
                            ProgressRing((s.streak.toFloat() / goal).coerceAtMost(1f), size = 18.dp, stroke = 3.dp, color = color)
                            Text(
                                stringResource(R.string.habit_goal_progress, s.streak.coerceAtMost(goal), goal),
                                style = Type.Secondary.copy(fontSize = 13.sp, color = Tokens.Ink), modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                }
            }
            item {
                MCard {
                    Text(stringResource(R.string.habit_detail_year), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal), modifier = Modifier.padding(bottom = 10.dp))
                    YearHeatmap(ui.year, ui.today, onTap = onToggle, color = color, slips = ui.slips)
                }
            }
            item {
                MCard {
                    MonthCalendar(
                        today = ui.today,
                        color = color,
                        mark = { d ->
                            when {
                                d in ui.slips -> DayMark.SLIP
                                d in ui.doneDates -> DayMark.DONE
                                d < a.startDate -> DayMark.OFF
                                else -> DayMark.NONE
                            }
                        },
                        hasNote = { it in noteDays },
                        onTap = onToggle,
                        onLongPress = { noteDay = it },
                    )
                }
            }
            item { NotesCard(notes, ui.today, stringResource(R.string.notes_other_day_hold), onOpen = { noteDay = it }) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MCard(Modifier.weight(1f), padding = 14.dp) {
                        SectionLabel(stringResource(if (quit) R.string.habit_detail_clean else R.string.habit_detail_completion))
                        Text("${s.percent}%", style = Type.Number, modifier = Modifier.padding(top = 6.dp))
                        Text(stringResource(R.string.habit_detail_last_30), style = Type.Secondary.copy(fontSize = 13.sp))
                    }
                    MCard(Modifier.weight(1f), padding = 14.dp) {
                        SectionLabel(stringResource(R.string.habit_detail_strength))
                        Text("$strengthNow%", style = Type.Number, modifier = Modifier.padding(top = 6.dp))
                        Text(stringResource(R.string.habit_detail_strength_note), style = Type.Secondary.copy(fontSize = 13.sp))
                    }
                }
            }
            item {
                MCard {
                    Text(stringResource(R.string.habit_detail_strength_90), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal))
                    Text(stringResource(R.string.habit_detail_strength_explain), style = Type.Secondary, modifier = Modifier.padding(bottom = 10.dp))
                    StrengthChart(ui.strength, Modifier.fillMaxWidth().height(120.dp), color = color)
                }
            }
            item {
                MCard {
                    Text(stringResource(R.string.habit_detail_weekdays), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal), modifier = Modifier.padding(bottom = 10.dp))
                    WeekdayBars(ui.weekdays, color = color)
                }
            }
            item {
                // Stop keeps everything (Statistics, streaks, this page); Delete in the editor removes it all.
                Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    val end = ui.endsOn
                    when {
                        ui.stopped -> {
                            if (end != null) Text(stringResource(R.string.habit_stopped_on, DATE.formatUi(end)), style = Type.Secondary, modifier = Modifier.padding(bottom = 10.dp))
                            PrimaryButton(stringResource(R.string.habit_restart), onClick = onRestart, modifier = Modifier.fillMaxWidth())
                        }
                        end != null -> {
                            val endsText = if (end == ui.today) stringResource(R.string.habit_stops_after_today) else stringResource(R.string.habit_stops_after, DATE.formatUi(end))
                            Text(endsText, style = Type.Secondary, modifier = Modifier.padding(bottom = 10.dp))
                            OutlineButton(stringResource(R.string.habit_keep_going), onClick = onKeepGoing, modifier = Modifier.fillMaxWidth())
                        }
                        else -> {
                            OutlineButton(stringResource(R.string.habit_stop), onClick = onStop, modifier = Modifier.fillMaxWidth())
                            Text(stringResource(R.string.habit_stop_hint), style = Type.Secondary.copy(fontSize = 12.sp), modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            }
        }
    }
    noteDay?.let { day ->
        NoteDialog(day, noteDays[day]?.text.orEmpty(), onDismiss = { noteDay = null }, onSave = { text -> onSaveNote(day, text); noteDay = null })
    }
    if (pickGoal) {
        AlertDialog(
            onDismissRequest = { pickGoal = false },
            containerColor = Tokens.Card,
            title = { Text(stringResource(R.string.habit_streak_goal), style = Type.CardTitle) },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(stringResource(R.string.habit_goal_none), a.streakGoal == null, { onSetGoal(null); pickGoal = false })
                    for (g in STREAK_GOALS) Pill(stringResource(R.string.habit_goal_days, g), a.streakGoal == g, { onSetGoal(g); pickGoal = false })
                }
            },
            confirmButton = {},
        )
    }
}

@Composable
private fun Chip(color: Color, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).background(color.copy(alpha = 0.10f))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

/**
 * A habit's or book's day notes, newest first; tap one to change it. Writing one never depends on a hidden gesture:
 * "+ Add" (or, with no notes yet, "Write today's note") opens today's, and [otherDays] says how to reach another day.
 */
@Composable
fun NotesCard(notes: List<DayNote>, today: LocalDate, otherDays: String, onOpen: (LocalDate) -> Unit) {
    val hasToday = notes.any { it.date == today }
    MCard(padding = 0.dp) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel(stringResource(R.string.notes_title), Modifier.weight(1f))
            if (notes.isNotEmpty() && !hasToday) {
                Row(
                    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { onOpen(today) }.padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Cupertino.Plus, null, tint = Tokens.Ink, modifier = Modifier.size(16.dp))
                    Text(stringResource(R.string.notes_add), style = Type.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 4.dp))
                }
            } else {
                Spacer(Modifier.height(48.dp))
            }
        }
        if (notes.isEmpty()) {
            Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 16.dp)) {
                Text(stringResource(R.string.notes_empty), style = Type.Body.copy(fontSize = 15.sp))
                Row(
                    Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp))
                        .border(1.dp, Tokens.PillBorder, RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button) { onOpen(today) },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Cupertino.SquarePencil, null, tint = Tokens.Ink, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.notes_add_today), style = Type.Body.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 8.dp))
                }
                Text(otherDays, style = Type.Secondary.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 10.dp))
            }
        }
        notes.forEachIndexed { i, n ->
            if (i > 0) HorizontalDivider(color = Tokens.Border, modifier = Modifier.padding(start = 18.dp))
            Column(Modifier.fillMaxWidth().clickable { onOpen(n.date) }.padding(horizontal = 18.dp, vertical = 12.dp)) {
                Text(DATE.formatUi(n.date), style = Type.Label)
                Spacer(Modifier.height(2.dp))
                Text(n.text, style = Type.Body.copy(fontSize = 15.sp))
            }
        }
    }
}

/** Write, change or (by clearing it) remove the note for one day. */
@Composable
fun NoteDialog(day: LocalDate, initial: String, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Tokens.Card,
        title = { Text(DATE.formatUi(day), style = Type.CardTitle) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(500) },
                placeholder = { Text(stringResource(R.string.notes_hint), style = Type.Body.copy(color = Tokens.TextSecondary)) },
                minLines = 3,
                textStyle = Type.Body,
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tokens.Ink, cursorColor = Tokens.Ink),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = { TextButton(onClick = { onSave(text) }) { Text(stringResource(R.string.save), style = Type.Body) } },
        dismissButton = {
            Row {
                if (initial.isNotEmpty()) TextButton(onClick = { onSave("") }) { Text(stringResource(R.string.delete), style = Type.Body.copy(color = Tokens.Danger)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), style = Type.Body.copy(color = Tokens.TextSecondary)) }
            }
        },
    )
}

/** "After Fajr · 10 min · daily": what the header says about a habit that has no description of its own. */
@Composable
private fun habitWhen(a: Activity): String = listOfNotNull(
    when (val anchor = a.anchor) {
        is Anchor.AfterPrayer -> stringResource(R.string.habit_after_prayer, prayerName(anchor.prayer)).replaceFirstChar { it.uppercase() }
        is Anchor.Fixed -> clock(anchor.minuteOfDay)
    },
    durationText(a.durationMin),
    repeatText(a.rule),
).joinToString(" · ")
