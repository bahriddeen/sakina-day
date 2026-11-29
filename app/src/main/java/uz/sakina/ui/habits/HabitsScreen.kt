package uz.sakina.ui.habits

import uz.sakina.ui.icons.Cupertino
import androidx.compose.foundation.background
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import uz.sakina.R
import uz.sakina.planner.HabitKind
import uz.sakina.planner.HabitCell
import uz.sakina.planner.HabitSummary
import uz.sakina.planner.RecurrenceRule
import uz.sakina.planner.WeekProgress
import uz.sakina.ui.components.MCard
import uz.sakina.ui.components.SlicePos
import uz.sakina.ui.components.cardSlice
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.repeatText
import uz.sakina.ui.components.ProgressRing
import uz.sakina.ui.formatUi
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

@Composable
fun HabitsScreen(
    onOpenToday: () -> Unit,
    onOpenHabit: (Long) -> Unit,
    onReorder: () -> Unit = {},
    onNewHabit: () -> Unit = {},
    vm: HabitsViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    HabitsContent(ui ?: return, onToggle = vm::toggle, onOpenToday = onOpenToday, onOpenHabit = onOpenHabit, onReorder = onReorder, onNewHabit = onNewHabit, onSuggest = vm::addSuggestion)
}

@Composable
fun HabitsContent(
    ui: HabitsUi,
    onToggle: (Long, LocalDate) -> Unit,
    onOpenToday: () -> Unit,
    onOpenHabit: (Long) -> Unit = {},
    onReorder: () -> Unit = {},
    onNewHabit: () -> Unit = {},
    onSuggest: (HabitSuggestion, String, String) -> Unit = { _, _, _ -> },
) {
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.habits_title)) {
            androidx.compose.foundation.layout.Box(
                Modifier.size(40.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).background(Tokens.Selected)
                    .clickable(onClick = onNewHabit),
                contentAlignment = Alignment.Center,
            ) { androidx.compose.material3.Icon(Cupertino.Plus, stringResource(R.string.habit_new_title), tint = Tokens.OnSelected) }
            if (ui.habits.size > 1) {
                androidx.compose.material3.Icon(
                    Cupertino.ArrowUpArrowDown, stringResource(R.string.habits_reorder), tint = Tokens.Ink,
                    modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape).clickable(onClick = onReorder).padding(6.dp),
                )
            }
        }
        // Three groups, so what is left today is plain to see: habits due today (each with a tick), the others, and
        // the ones being quit (marked only on a slip). Each habit is its own list item, so only the rows on screen
        // are built.
        val groups = habitGroups(ui)
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp)) {
            if (ui.habits.isEmpty()) item(key = "empty") { EmptyHabitsCard(onNewHabit, onSuggest) }
            else item(key = "summary") { SummaryCard(ui) }
            for ((label, list) in groups) {
                if (list.isEmpty()) continue
                item(key = "label-$label") {
                    uz.sakina.ui.components.SectionLabel(stringResource(label), Modifier.padding(start = 4.dp, top = 20.dp, bottom = 8.dp))
                }
                itemsIndexed(list, key = { _, h -> h.activity.id }) { i, h ->
                    val pos = when {
                        list.size == 1 -> SlicePos.ALONE
                        i == 0 -> SlicePos.TOP
                        i == list.lastIndex -> SlicePos.BOTTOM
                        else -> SlicePos.MIDDLE
                    }
                    Column(Modifier.cardSlice(pos, Tokens.Card, Tokens.Border)) {
                        if (i > 0) HorizontalDivider(color = Tokens.Border)
                        HabitRow(h, ui.today, ui.slips[h.activity.id].orEmpty(), dueToday = label == R.string.habits_group_today, onToggle, onOpen = { onOpenHabit(h.activity.id) })
                    }
                }
            }
            if (ui.habits.isNotEmpty()) {
                item(key = "legend") {
                    Text(stringResource(R.string.habits_strip_legend), style = Type.Secondary.copy(fontSize = 13.sp), modifier = Modifier.padding(start = 4.dp, top = 10.dp))
                }
            }
            if (ui.stopped.isNotEmpty()) item(key = "stopped") { Box(Modifier.padding(top = 20.dp)) { StoppedCard(ui.stopped, onOpenHabit) } }
        }
    }
}

/** Today (build habits due today), Not today (the other build habits) and Quitting, each in the user's order. */
private fun habitGroups(ui: HabitsUi): List<Pair<Int, List<HabitSummary>>> {
    val (quit, build) = ui.habits.partition { it.activity.kind == HabitKind.QUIT }
    val (due, notDue) = build.partition { h -> h.cells.lastOrNull { it.date == ui.today }?.scheduled == true }
    return listOf(R.string.habits_group_today to due, R.string.habits_group_not_today to notDue, R.string.habits_group_quitting to quit)
}

@Composable
private fun cadence(rule: RecurrenceRule): String = when (rule) {
    RecurrenceRule.Daily -> stringResource(R.string.entry_daily)
    RecurrenceRule.Weekdays -> stringResource(R.string.entry_weekdays)
    is RecurrenceRule.Weekly -> {
        val names = stringArrayResource(R.array.weekdays_short)
        uz.sakina.planner.weekOrder(uz.sakina.ui.LocalWeekStart.current).filter { it in rule.days }.joinToString(" ") { names[it - 1] }
    }
    else -> repeatText(rule).orEmpty()
}

/** A habit's streak in words: "12 days in a row", "9 days clean", else its best, else that it hasn't started. */
@Composable
private fun streakWords(h: HabitSummary): String {
    val res = LocalContext.current.resources
    val quit = h.activity.kind == HabitKind.QUIT
    return when {
        h.streak > 0 -> res.getQuantityString(if (quit) R.plurals.habit_clean_words else R.plurals.habit_streak_words, h.streak, h.streak)
        h.best > 0 -> res.getQuantityString(R.plurals.habit_best_words, h.best, h.best)
        else -> stringResource(R.string.habit_streak_none)
    }
}

/** Today's ring for the habits due today, the words for what is left, and the longest streak running. */
@Composable
private fun SummaryCard(ui: HabitsUi) {
    val p = ui.todayProgress
    val left = p.scheduled - p.done
    MCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                progress = if (p.scheduled == 0) 0f else p.done.toFloat() / p.scheduled,
                size = 64.dp,
                stroke = 7.dp,
                center = { Text("${p.done}/${p.scheduled}", style = Type.BodyStrong) },
            )
            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                Text(
                    when {
                        p.scheduled == 0 -> stringResource(R.string.habits_nothing_today)
                        left == 0 -> stringResource(R.string.habits_all_done_today)
                        else -> stringResource(R.string.habits_left_today, left)
                    },
                    style = Type.CardTitle.copy(fontWeight = FontWeight.SemiBold),
                )
                ui.best?.let { b ->
                    Text("${b.activity.title} · ${streakWords(b)}", style = Type.Secondary, maxLines = 2, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

@Composable
private fun HabitRow(h: HabitSummary, today: LocalDate, slips: Set<LocalDate>, dueToday: Boolean, onToggle: (Long, LocalDate) -> Unit, onOpen: () -> Unit) {
    val color = uz.sakina.ui.icons.HabitPalette.color(h.activity.colorKey)
    val quit = h.activity.kind == HabitKind.QUIT
    Column(Modifier.clickable(onClick = onOpen).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            uz.sakina.ui.icons.IconTile(h.activity.iconKey, h.activity.colorKey, h.activity.category, size = 40.dp, shape = CircleShape)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(h.activity.title, style = Type.CardTitle.copy(fontWeight = FontWeight.Normal), maxLines = 2)
                Text(
                    if (quit) streakWords(h) else "${cadence(h.activity.rule).replaceFirstChar { it.uppercase() }} · ${streakWords(h)}",
                    style = Type.Secondary, modifier = Modifier.padding(top = 1.dp),
                )
            }
            if (dueToday) {
                val done = h.cells.lastOrNull { it.date == today }?.done == true
                TodayCheck(h.activity.title, done, color, h.activity.colorKey) { onToggle(h.activity.id, today) }
            }
        }
        HabitStrip(h.activity.title, quit, h.cells.takeLast(STRIP_DAYS), today, color, slips) { onToggle(h.activity.id, it) }
    }
}

/** The tick for today on a habit due today: a ring, filled with the habit's colour once done. */
@Composable
private fun TodayCheck(title: String, done: Boolean, color: androidx.compose.ui.graphics.Color, colorKey: String?, onToggle: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val ring = Tokens.Label
    Box(
        Modifier.padding(start = 8.dp).size(48.dp).clip(CircleShape)
            .toggleable(value = done, role = Role.Checkbox) {
                haptics.performHapticFeedback(if (done) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                onToggle()
            }
            .semantics { contentDescription = title },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(32.dp).clip(CircleShape)
                .then(if (done) Modifier.background(color) else Modifier.border(2.dp, ring, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            // White reads on every palette colour; "ink" and no colour follow the theme, so they take the page colour.
            if (done) androidx.compose.material3.Icon(
                Cupertino.Checkmark, null,
                tint = if (colorKey == null || colorKey == "ink") Tokens.Page else androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

/**
 * The last fourteen days, oldest first, spread across the row: a scheduled day is a rounded square (filled in the
 * habit's colour once done, a slip in red), a day off a small dot, today ringed. Tap a day to tick or clear it.
 */
@Composable
private fun HabitStrip(
    title: String,
    quit: Boolean,
    cells: List<HabitCell>,
    today: LocalDate,
    color: androidx.compose.ui.graphics.Color,
    slips: Set<LocalDate>,
    onTap: (LocalDate) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    // TalkBack: "Morning Dhikr, Tuesday 13 October", then "Done" / "Not done" / "Slipped".
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val dayFormat = remember(locale) { java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", locale) }
    val states = listOf(R.string.habit_day_slipped, R.string.habit_detail_clean, R.string.habit_day_done, R.string.habit_day_open, R.string.habit_day_off)
        .map { stringResource(it) }
    val ink = Tokens.Ink
    val open = Tokens.StripMid
    val off = Tokens.Label
    val slipped = Tokens.Danger.copy(alpha = 0.55f)
    Row(Modifier.padding(top = 10.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (c in cells) {
            // Drawn rather than built from nested boxes: there is a strip on every row.
            val fill = when {
                c.date in slips -> slipped
                c.done -> color
                c.scheduled -> open
                else -> null
            }
            val isToday = c.date == today
            Box(
                Modifier.weight(1f).height(30.dp)
                    .drawBehind {
                        val side = minOf(size.width, size.height)
                        val left = (size.width - side) / 2
                        val top = (size.height - side) / 2
                        val corner = side * 0.3f
                        if (isToday) {
                            val w = 1.5.dp.toPx()
                            drawRoundRect(ink, Offset(left + w / 2, top + w / 2), Size(side - w, side - w), CornerRadius(corner), Stroke(w))
                        }
                        if (fill != null) {
                            val inset = if (isToday) 3.dp.toPx() else 0f
                            drawRoundRect(fill, Offset(left + inset, top + inset), Size(side - 2 * inset, side - 2 * inset), CornerRadius(corner - inset / 2))
                        } else {
                            drawCircle(off, 2.5.dp.toPx(), Offset(size.width / 2, size.height / 2))
                        }
                    }
                    .semantics {
                        contentDescription = "$title, ${dayFormat.formatUi(c.date, locale)}"
                        stateDescription = when {
                            c.date in slips -> states[0]
                            c.done -> if (quit) states[1] else states[2]
                            c.scheduled -> states[3]
                            else -> states[4]
                        }
                    }
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onTap(c.date)
                    },
            )
        }
    }
}

private const val STRIP_DAYS = 14

/** Ended habits, history kept; tap one to see it or restart it. */
@Composable
private fun StoppedCard(stopped: List<HabitSummary>, onOpenHabit: (Long) -> Unit) {
    MCard(padding = 0.dp) {
        uz.sakina.ui.components.SectionLabel(stringResource(R.string.habits_stopped), Modifier.padding(start = 18.dp, top = 16.dp, bottom = 6.dp))
        stopped.forEachIndexed { i, h ->
            if (i > 0) HorizontalDivider(color = Tokens.Border, modifier = Modifier.padding(start = 18.dp))
            val end = h.activity.endDate
            Row(
                Modifier.fillMaxWidth().clickable { onOpenHabit(h.activity.id) }.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(h.activity.title, style = Type.Body.copy(color = Tokens.TextSecondary))
                    if (end != null) {
                        Text(
                            stringResource(
                                R.string.habits_stopped_line,
                                java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM).formatUi(end),
                                h.best,
                            ),
                            style = Type.Secondary.copy(fontSize = 12.sp),
                        )
                    }
                }
                androidx.compose.material3.Icon(
                    Cupertino.ChevronForward, null,
                    tint = Tokens.Label, modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
