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
import so.mindful.ui.components.MCard
import so.mindful.ui.components.OutlineButton
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.repeatText
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

@Composable
fun HabitsScreen(onOpenToday: () -> Unit, vm: HabitsViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    HabitsContent(ui ?: return, onToggle = vm::toggle, onOpenToday = onOpenToday)
}

@Composable
fun HabitsContent(ui: HabitsUi, onToggle: (Long, LocalDate) -> Unit, onOpenToday: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.habits_title), stringResource(R.string.habits_subtitle, HabitsViewModel.WINDOW_DAYS))
        LazyColumn(contentPadding = PaddingValues(16.dp)) {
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
                        HabitRow(h, ui.today, onToggle)
                    }
                }
            }
        }
    }
}

@Composable
private fun cadence(rule: RecurrenceRule): String = when (rule) {
    RecurrenceRule.Daily -> stringResource(R.string.entry_daily)
    RecurrenceRule.Weekdays -> stringResource(R.string.entry_weekdays)
    is RecurrenceRule.Weekly -> {
        val names = stringArrayResource(R.array.weekdays_short)
        listOf(6, 7, 1, 2, 3, 4, 5).filter { it in rule.days }.joinToString(" ") { names[it - 1] }
    }
    else -> repeatText(rule).orEmpty()
}

@Composable
private fun HabitRow(h: HabitSummary, today: LocalDate, onToggle: (Long, LocalDate) -> Unit) {
    Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(h.activity.title, style = Type.CardTitle.copy(fontWeight = FontWeight.Normal))
                Text(stringResource(R.string.habits_cadence_rate, cadence(h.activity.rule), h.percent), style = Type.Secondary)
            }
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${h.streak}", style = Type.Number.copy(color = if (h.streak > 0) Tokens.StreakGreen else Tokens.Ink))
                    Text(" " + stringResource(R.string.habits_streak_unit), style = Type.Secondary, modifier = Modifier.padding(bottom = 3.dp))
                }
                Text(stringResource(R.string.habits_best, h.best), style = Type.Secondary)
            }
        }
        HabitStrip(h.cells, today) { onToggle(h.activity.id, it) }
    }
}

@Composable
private fun HabitStrip(cells: List<HabitCell>, today: LocalDate, onTap: (LocalDate) -> Unit) {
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
                            c.done -> Tokens.StripDone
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
