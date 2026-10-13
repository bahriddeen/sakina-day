package so.mindful.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import so.mindful.R
import so.mindful.planner.calendarLead
import so.mindful.planner.weekOrder
import so.mindful.ui.LocalWeekStart
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

/** How one day looks in [MonthCalendar]. */
enum class DayMark { NONE, DONE, SLIP, OFF }

/**
 * A month of days in the user's week order. Tap a day to mark it, press and hold to write a note; days with a
 * note get a dot. Future days are dimmed and can't be tapped.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MonthCalendar(
    today: LocalDate,
    color: Color,
    mark: (LocalDate) -> DayMark,
    hasNote: (LocalDate) -> Boolean,
    onTap: (LocalDate) -> Unit,
    onLongPress: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    hint: String = stringResource(R.string.calendar_hint),
) {
    var month by rememberSaveable { mutableStateOf(YearMonth.from(today).toString()) }
    val ym = YearMonth.parse(month)
    val first = ym.atDay(1)
    val weekStart = LocalWeekStart.current
    val names = stringArrayResource(R.array.weekdays_min)
    val months = stringArrayResource(R.array.months)
    val haptics = LocalHapticFeedback.current
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${months[ym.monthValue - 1]} ${ym.year}", style = Type.CardTitle.copy(fontSize = 17.sp), modifier = Modifier.weight(1f))
            CircleIconButton(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, stringResource(R.string.cd_previous_month), { month = ym.minusMonths(1).toString() }, size = 36.dp)
            CircleIconButton(
                Icons.AutoMirrored.Outlined.KeyboardArrowRight, stringResource(R.string.cd_next_month), { month = ym.plusMonths(1).toString() },
                size = 36.dp, modifier = Modifier.padding(start = 8.dp), enabled = ym < YearMonth.from(today),
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
            for (d in weekOrder(weekStart)) {
                Text(names[d - 1], style = Type.Label.copy(letterSpacing = 0.sp), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        val cells = List(calendarLead(first, weekStart)) { null } + (1..ym.lengthOfMonth()).map { ym.atDay(it) }
        for (week in cells.chunked(7)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (i in 0 until 7) {
                    val day = week.getOrNull(i)
                    Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                        if (day != null) DayCell(day, today, color, mark(day), hasNote(day), onTap = {
                            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            onTap(day)
                        }, onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongPress(day)
                        })
                    }
                }
            }
        }
        Text(hint, style = Type.Secondary.copy(fontSize = 12.sp), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayCell(day: LocalDate, today: LocalDate, color: Color, mark: DayMark, note: Boolean, onTap: () -> Unit, onLongPress: () -> Unit) {
    val future = day > today
    val shape = RoundedCornerShape(10.dp)
    val bg = when {
        mark == DayMark.DONE -> color.copy(alpha = 0.18f)
        mark == DayMark.SLIP -> Tokens.Danger.copy(alpha = 0.16f)
        else -> Color.Transparent
    }
    val textColor = when {
        future || mark == DayMark.OFF -> Tokens.Label
        mark == DayMark.DONE -> color
        mark == DayMark.SLIP -> Tokens.Danger
        else -> Tokens.Ink
    }
    Box(
        Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).background(bg)
            .then(if (day == today) Modifier.border(1.5.dp, color, shape) else Modifier)
            .combinedClickable(enabled = !future, onClick = onTap, onLongClick = onLongPress),
        contentAlignment = Alignment.Center,
    ) {
        Text("${day.dayOfMonth}", style = Type.Figures.copy(fontSize = 15.sp, color = textColor))
        if (note) Box(Modifier.offset(y = 13.dp).size(4.dp).clip(CircleShape).background(textColor))
    }
}
