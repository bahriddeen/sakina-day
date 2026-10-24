package uz.sakina.ui.habits

import uz.sakina.ui.icons.Cupertino
import androidx.compose.foundation.background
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
import uz.sakina.planner.HabitCell
import uz.sakina.planner.HabitSummary
import uz.sakina.planner.RecurrenceRule
import uz.sakina.planner.WeekProgress
import uz.sakina.ui.components.MCard
import uz.sakina.ui.components.SlicePos
import uz.sakina.ui.components.cardSlice
import uz.sakina.ui.components.OutlineButton
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.repeatText
import uz.sakina.ui.components.ProgressRing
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
    HabitsContent(ui ?: return, onToggle = vm::toggle, onOpenToday = onOpenToday, onOpenHabit = onOpenHabit, onReorder = onReorder, onNewHabit = onNewHabit)
}

@Composable
fun HabitsContent(
    ui: HabitsUi,
    onToggle: (Long, LocalDate) -> Unit,
    onOpenToday: () -> Unit,
    onOpenHabit: (Long) -> Unit = {},
    onReorder: () -> Unit = {},
    onNewHabit: () -> Unit = {},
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
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
            if (ui.habits.isNotEmpty()) item(key = "today") { Box(Modifier.padding(bottom = 12.dp)) { TodayCard(ui) } }
            // One card, but each habit is its own list item, so only the rows on screen are built. Building all
            // of them at once made opening Habits stutter.
            item(key = "header") {
                Column(Modifier.cardSlice(if (ui.habits.isEmpty()) SlicePos.ALONE else SlicePos.TOP, Tokens.Card, Tokens.Border)) {
                    Column(Modifier.padding(18.dp)) {
                        val n = ui.habits.size
                        Text(
                            if (n == 1) stringResource(R.string.habits_tracking_one) else stringResource(R.string.habits_tracking, n),
                            style = Type.CardTitle.copy(fontWeight = FontWeight.Normal),
                        )
                        Text(stringResource(R.string.habits_legend), style = Type.Secondary)
                    }
                    if (ui.habits.isEmpty()) {
                        Column(Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp)) {
                            Text(stringResource(R.string.habits_empty_title), style = Type.BodyStrong)
                            Text(stringResource(R.string.habits_empty_body), style = Type.Secondary, modifier = Modifier.padding(vertical = 8.dp))
                            OutlineButton(stringResource(R.string.open_today), onClick = onOpenToday)
                        }
                    }
                }
            }
            itemsIndexed(ui.habits, key = { _, h -> h.activity.id }) { i, h ->
                Column(Modifier.cardSlice(if (i == ui.habits.lastIndex) SlicePos.BOTTOM else SlicePos.MIDDLE, Tokens.Card, Tokens.Border)) {
                    if (i > 0) HorizontalDivider(color = Tokens.Border)
                    HabitRow(h, ui.today, ui.week[h.activity.id], ui.slips[h.activity.id].orEmpty(), onToggle, onOpen = { onOpenHabit(h.activity.id) })
                }
            }
            if (ui.stopped.isNotEmpty()) item(key = "stopped") { Box(Modifier.padding(top = 12.dp)) { StoppedCard(ui.stopped, onOpenHabit) } }
        }
    }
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

/** Today's ring across all habits, plus the longest running streak. */
@Composable
private fun TodayCard(ui: HabitsUi) {
    val p = ui.todayProgress
    MCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                progress = if (p.scheduled == 0) 0f else p.done.toFloat() / p.scheduled,
                size = 72.dp,
                stroke = 8.dp,
                center = { Text("${p.done}/${p.scheduled}", style = Type.BodyStrong) },
            )
            Column(Modifier.padding(start = 16.dp).weight(1f)) {
                Text(stringResource(R.string.habits_today), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal))
                Text(stringResource(R.string.habits_today_done, p.done, p.scheduled), style = Type.Secondary)
            }
            ui.best?.let { b ->
                Column(horizontalAlignment = Alignment.End) {
                    StreakFlame(b.streak, big = true)
                    Text(b.activity.title, style = Type.Secondary.copy(fontSize = 12.sp), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun HabitRow(h: HabitSummary, today: LocalDate, week: WeekProgress?, slips: Set<LocalDate>, onToggle: (Long, LocalDate) -> Unit, onOpen: () -> Unit) {
    Column(Modifier.clickable(onClick = onOpen).padding(horizontal = 18.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The habit's icon inside its week ring (ring in the habit's colour), its tint filling the ring's inside
            // with a 2dp gap: 46dp less two 3dp strokes and two 2dp gaps.
            val color = uz.sakina.ui.icons.HabitPalette.color(h.activity.colorKey)
            ProgressRing(
                progress = if (week != null && week.scheduled > 0) week.done.toFloat() / week.scheduled else 0f,
                size = 46.dp,
                stroke = 3.dp,
                color = color,
                center = { uz.sakina.ui.icons.IconTile(h.activity.iconKey, h.activity.colorKey, h.activity.category, size = 36.dp, shape = androidx.compose.foundation.shape.CircleShape) },
            )
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(h.activity.title, style = Type.CardTitle.copy(fontWeight = FontWeight.Normal))
                Text(
                    if (h.activity.kind == uz.sakina.planner.HabitKind.QUIT) stringResource(R.string.habits_quit_rate, h.percent)
                    else stringResource(R.string.habits_cadence_rate, cadence(h.activity.rule), h.percent),
                    style = Type.Secondary,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                StreakFlame(h.streak)
                Text(stringResource(R.string.habits_best, h.best), style = Type.Secondary)
            }
        }
        HabitStrip(h.activity.title, h.activity.kind == uz.sakina.planner.HabitKind.QUIT, h.cells, today, uz.sakina.ui.icons.HabitPalette.color(h.activity.colorKey), slips) { onToggle(h.activity.id, it) }
    }
}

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
    // Start scrolled to the newest days; swipe right for older ones.
    val state = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(0, cells.size - 1))
    val ink = Tokens.Ink
    val open = Tokens.StripMid
    val off = Tokens.Label
    val slipped = Tokens.Danger.copy(alpha = 0.55f)
    // Spread the gaps so a whole number of days fits: no half-cut day at the left edge.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.padding(top = 10.dp).fillMaxWidth()) {
    val fit = ((maxWidth + 3.dp) / 25.dp).toInt().coerceAtLeast(2)
    val gap = (maxWidth - 22.dp * fit) / (fit - 1)
    LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(gap)) {
        items(cells, key = { it.date.toEpochDay() }) { c ->
            // A scheduled day is a rounded square (the habit's colour once done), a day off a small dot, today ringed.
            // Drawn rather than built from nested boxes: there are hundreds of cells, and layers made Habits stutter.
            val fill = when {
                c.date in slips -> slipped
                c.done -> color
                c.scheduled -> open
                else -> null
            }
            val isToday = c.date == today
            Box(
                Modifier.width(22.dp).height(30.dp)
                    .drawBehind {
                        val side = 22.dp.toPx()
                        val top = (size.height - side) / 2
                        if (isToday) {
                            val w = 1.5.dp.toPx()
                            drawRoundRect(ink, Offset(w / 2, top + w / 2), Size(side - w, side - w), CornerRadius(7.dp.toPx()), Stroke(w))
                        }
                        if (fill != null) {
                            val inset = if (isToday) 3.dp.toPx() else 1.dp.toPx()
                            val radius = if (isToday) 4.dp.toPx() else 5.dp.toPx()
                            drawRoundRect(fill, Offset(inset, top + inset), Size(side - 2 * inset, side - 2 * inset), CornerRadius(radius))
                        } else {
                            drawCircle(off, 2.5.dp.toPx(), Offset(size.width / 2, size.height / 2))
                        }
                    }
                    .semantics {
                        contentDescription = "$title, ${dayFormat.format(c.date)}"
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
}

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
                                end.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)),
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
