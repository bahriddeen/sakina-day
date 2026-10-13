package so.mindful.ui.habits

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlin.math.roundToInt
import so.mindful.R
import so.mindful.ui.components.MCard
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SectionLabel
import so.mindful.ui.components.ProgressRing
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

@Composable
fun HabitDetailScreen(activityId: Long, onBack: () -> Unit, vm: HabitDetailViewModel = hiltViewModel()) {
    LaunchedEffect(activityId) { vm.load(activityId) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val missing by vm.missing.collectAsStateWithLifecycle()
    LaunchedEffect(missing) { if (missing) onBack() }
    HabitDetailContent(ui ?: return, onBack = onBack, onToggle = vm::toggle, onStop = vm::stop, onRestart = vm::restart, onKeepGoing = vm::keepGoing)
}

@Composable
fun HabitDetailContent(
    ui: HabitDetailUi,
    onBack: () -> Unit,
    onToggle: (LocalDate) -> Unit,
    onStop: () -> Unit = {},
    onRestart: () -> Unit = {},
    onKeepGoing: () -> Unit = {},
) {
    val s = ui.summary
    val strengthNow = ((ui.strength.lastOrNull()?.second ?: 0.0) * 100).roundToInt()
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(ui.activity.title, stringResource(R.string.habit_detail_subtitle)) {
            Icon(Icons.AutoMirrored.Outlined.ArrowBack, null, tint = Tokens.Ink, modifier = Modifier.clickable(onClick = onBack).padding(6.dp))
        }
        LazyColumn(contentPadding = so.mindful.ui.components.screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MCard(Modifier.weight(1f), padding = 14.dp) {
                        SectionLabel(stringResource(R.string.habit_detail_streak))
                        StreakFlame(s.streak, big = true, modifier = Modifier.padding(top = 6.dp))
                        Text(stringResource(R.string.habits_best, s.best), style = Type.Secondary.copy(fontSize = 13.sp))
                    }
                    // A stopped habit has no "this week"; the streak card takes the row.
                    if (!ui.stopped) MCard(Modifier.weight(1f), padding = 14.dp) {
                        SectionLabel(stringResource(R.string.habit_detail_week))
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                            ProgressRing(
                                progress = if (ui.week.scheduled == 0) 0f else ui.week.done.toFloat() / ui.week.scheduled,
                                size = 46.dp,
                                stroke = 5.dp,
                            )
                            Text("${ui.week.done}/${ui.week.scheduled}", style = Type.Number.copy(fontSize = 22.sp), modifier = Modifier.padding(start = 10.dp))
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MCard(Modifier.weight(1f), padding = 14.dp) {
                        SectionLabel(stringResource(R.string.habit_detail_completion))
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
                    Text(stringResource(R.string.habit_detail_year), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal), modifier = Modifier.padding(bottom = 10.dp))
                    YearHeatmap(ui.year, ui.today, onTap = onToggle)
                }
            }
            item {
                MCard {
                    Text(stringResource(R.string.habit_detail_strength_90), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal))
                    Text(stringResource(R.string.habit_detail_strength_explain), style = Type.Secondary, modifier = Modifier.padding(bottom = 10.dp))
                    StrengthChart(ui.strength, Modifier.fillMaxWidth().height(120.dp))
                }
            }
            item {
                MCard {
                    Text(stringResource(R.string.habit_detail_weekdays), style = Type.CardTitle.copy(fontWeight = FontWeight.Normal), modifier = Modifier.padding(bottom = 10.dp))
                    WeekdayBars(ui.weekdays)
                }
            }
            item {
                // Stop keeps everything (Statistics, streaks, this page); Delete in the editor removes it all.
                Column(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (ui.stopped) {
                        val end = ui.activity.endDate
                        if (end != null) {
                            Text(
                                stringResource(R.string.habit_stopped_on, end.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM))),
                                style = Type.Secondary, modifier = Modifier.padding(bottom = 10.dp),
                            )
                        }
                        so.mindful.ui.components.PrimaryButton(stringResource(R.string.habit_restart), onClick = onRestart, modifier = Modifier.fillMaxWidth())
                    } else if (ui.endsOn != null) {
                        // Stopping tonight (done today) or an "until" date ahead: say so, and allow undoing it.
                        val endsText = if (ui.endsOn == ui.today) stringResource(R.string.habit_stops_after_today)
                        else stringResource(R.string.habit_stops_after, ui.endsOn.format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.MEDIUM)))
                        Text(endsText, style = Type.Secondary, modifier = Modifier.padding(bottom = 10.dp))
                        so.mindful.ui.components.OutlineButton(stringResource(R.string.habit_keep_going), onClick = onKeepGoing, modifier = Modifier.fillMaxWidth())
                    } else {
                        so.mindful.ui.components.OutlineButton(stringResource(R.string.habit_stop), onClick = onStop, modifier = Modifier.fillMaxWidth())
                        Text(stringResource(R.string.habit_stop_hint), style = Type.Secondary.copy(fontSize = 12.sp), modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
    }
}
