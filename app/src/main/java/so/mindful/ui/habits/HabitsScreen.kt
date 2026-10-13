package so.mindful.ui.habits

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import so.mindful.R
import so.mindful.planner.HabitCell
import so.mindful.planner.HabitSummary
import so.mindful.planner.RecurrenceRule
import so.mindful.planner.WeekProgress
import so.mindful.ui.components.MCard
import so.mindful.ui.components.OutlineButton
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.repeatText
import so.mindful.ui.components.ProgressRing
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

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
        ScreenHeader(stringResource(R.string.habits_title), stringResource(R.string.habits_subtitle, HabitsViewModel.WINDOW_DAYS)) {
            androidx.compose.foundation.layout.Box(
                Modifier.size(40.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp)).background(Tokens.Selected)
                    .clickable(onClick = onNewHabit),
                contentAlignment = Alignment.Center,
            ) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Add, stringResource(R.string.habit_new_title), tint = androidx.compose.ui.graphics.Color.White) }
            if (ui.habits.size > 1) {
                androidx.compose.material3.Icon(
                    androidx.compose.material.icons.Icons.Outlined.SwapVert, stringResource(R.string.habits_reorder), tint = Tokens.Ink,
                    modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape).clickable(onClick = onReorder).padding(6.dp),
                )
            }
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (ui.habits.isNotEmpty()) item { TodayCard(ui) }
            item {
                MCard(padding = 0.dp) {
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
                    ui.habits.forEachIndexed { i, h ->
                        if (i > 0) HorizontalDivider(color = Tokens.Border)
                        HabitRow(h, ui.today, ui.week[h.activity.id], ui.slips[h.activity.id].orEmpty(), onToggle, onOpen = { onOpenHabit(h.activity.id) })
                    }
                }
            }
            if (ui.stopped.isNotEmpty()) item { StoppedCard(ui.stopped, onOpenHabit) }
        }
    }
}

@Composable
private fun cadence(rule: RecurrenceRule): String = when (rule) {
    RecurrenceRule.Daily -> stringResource(R.string.entry_daily)
    RecurrenceRule.Weekdays -> stringResource(R.string.entry_weekdays)
    is RecurrenceRule.Weekly -> {
        val names = stringArrayResource(R.array.weekdays_short)
        so.mindful.planner.weekOrder(so.mindful.ui.LocalWeekStart.current).filter { it in rule.days }.joinToString(" ") { names[it - 1] }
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
            // The habit's icon inside its week ring (ring in the habit's colour).
            val color = so.mindful.ui.icons.HabitPalette.of(h.activity.colorKey)
            ProgressRing(
                progress = if (week != null && week.scheduled > 0) week.done.toFloat() / week.scheduled else 0f,
                size = 46.dp,
                stroke = 3.dp,
                color = color,
                center = { so.mindful.ui.icons.IconTile(h.activity.iconKey, h.activity.colorKey, h.activity.category, size = 32.dp) },
            )
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(h.activity.title, style = Type.CardTitle.copy(fontWeight = FontWeight.Normal))
                Text(
                    if (h.activity.kind == so.mindful.planner.HabitKind.QUIT) stringResource(R.string.habits_quit_rate, h.percent)
                    else stringResource(R.string.habits_cadence_rate, cadence(h.activity.rule), h.percent),
                    style = Type.Secondary,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                StreakFlame(h.streak)
                Text(stringResource(R.string.habits_best, h.best), style = Type.Secondary)
            }
        }
        HabitStrip(h.cells, today, so.mindful.ui.icons.HabitPalette.of(h.activity.colorKey), slips) { onToggle(h.activity.id, it) }
    }
}

@Composable
private fun HabitStrip(cells: List<HabitCell>, today: LocalDate, color: androidx.compose.ui.graphics.Color, slips: Set<LocalDate>, onTap: (LocalDate) -> Unit) {
    val haptics = LocalHapticFeedback.current
    // Start scrolled to the newest days; swipe right for older ones.
    val state = rememberLazyListState(initialFirstVisibleItemIndex = maxOf(0, cells.size - 1))
    LazyRow(state = state, modifier = Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        items(cells, key = { it.date.toEpochDay() }) { c ->
            val shape = RoundedCornerShape(3.dp)
            Box(
                Modifier.width(13.dp).height(30.dp).clip(shape)
                    .background(
                        when {
                            c.date in slips -> Tokens.Danger.copy(alpha = 0.55f)
                            c.done -> color
                            c.scheduled -> Tokens.StripMid
                            else -> Tokens.StripFaint
                        },
                    )
                    .then(if (c.date == today) Modifier.border(1.5.dp, Tokens.Ink, shape) else Modifier)
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onTap(c.date)
                    },
            )
        }
    }
}

/** Ended habits, history kept; tap one to see it or restart it. */
@Composable
private fun StoppedCard(stopped: List<HabitSummary>, onOpenHabit: (Long) -> Unit) {
    MCard(padding = 0.dp) {
        so.mindful.ui.components.SectionLabel(stringResource(R.string.habits_stopped), Modifier.padding(start = 18.dp, top = 16.dp, bottom = 6.dp))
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
                    androidx.compose.material.icons.Icons.AutoMirrored.Outlined.KeyboardArrowRight, null,
                    tint = Tokens.Label, modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
