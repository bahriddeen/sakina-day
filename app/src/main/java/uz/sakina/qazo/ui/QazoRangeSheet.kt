package uz.sakina.qazo.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.planner.calendarLead
import uz.sakina.planner.weekOrder
import uz.sakina.ui.LocalWeekStart
import uz.sakina.ui.components.CircleIconButton
import uz.sakina.ui.components.DialogPillButton
import uz.sakina.ui.components.DialogTextButton
import uz.sakina.ui.formatUi
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

/**
 * Pick a span of days for a Qazo period: From and To tiles on top (tap one to change it), a month below with a
 * year list behind its title, so a period years back is three taps away. Days after [max] (today) and before
 * [min] (the birth date) can't be picked.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QazoRangeSheet(title: String, max: LocalDate, min: LocalDate?, onDismiss: () -> Unit, onSave: (LocalDate, LocalDate) -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    fun close(then: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { then(); onDismiss() }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Tokens.Card) {
        QazoRangeContent(title, max, min, onCancel = { close {} }, onSave = { a, b -> close { onSave(a, b) } })
    }
}

private enum class RangeEnd { FROM, TO }

/** What [QazoRangeSheet] shows, without the sheet (the screenshot tests render this). */
@Composable
fun QazoRangeContent(
    title: String,
    max: LocalDate,
    min: LocalDate?,
    onCancel: () -> Unit,
    onSave: (LocalDate, LocalDate) -> Unit,
    initialStart: LocalDate? = null,
    initialEnd: LocalDate? = null,
) {
    var start by remember { mutableStateOf(initialStart) }
    var end by remember { mutableStateOf(initialEnd) }
    var editing by remember { mutableStateOf(if (initialStart == null) RangeEnd.FROM else RangeEnd.TO) }
    var month by remember { mutableStateOf(YearMonth.from(initialEnd ?: initialStart ?: max)) }
    var choosingYear by remember { mutableStateOf(false) }
    val lastMonth = YearMonth.from(max)
    val firstMonth = YearMonth.from(min ?: max.minusYears(EARLIEST_YEARS))

    fun pick(day: LocalDate) {
        val from = start
        when {
            editing == RangeEnd.FROM || from == null -> {
                start = day
                if (end?.let { it < day } == true) end = null
                editing = RangeEnd.TO
            }
            day < from -> start = day
            else -> end = day
        }
    }
    fun edit(which: RangeEnd) {
        editing = which
        choosingYear = false
        (if (which == RangeEnd.FROM) start else end ?: start)?.let { month = YearMonth.from(it) }
    }

    Column(Modifier.fillMaxWidth().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(start = 22.dp, end = 22.dp, bottom = 16.dp)) {
        Text(title, style = Type.CardTitle.copy(fontWeight = FontWeight.SemiBold))
        Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateTile(stringResource(R.string.qazo_range_from), start, editing == RangeEnd.FROM) { edit(RangeEnd.FROM) }
            DateTile(stringResource(R.string.qazo_range_to), end, editing == RangeEnd.TO) { edit(RangeEnd.TO) }
        }
        val from = start
        Text(
            if (from == null) stringResource(R.string.qazo_range_hint)
            else (ChronoUnit.DAYS.between(from, end ?: from).toInt() + 1).let { pluralStringResource(R.plurals.qazo_days, it, it) },
            style = Type.Secondary.copy(fontSize = 13.sp),
            modifier = Modifier.padding(top = 8.dp, start = 2.dp),
        )

        val months = stringArrayResource(R.array.months)
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = stringResource(R.string.qazo_range_choose_year)) { choosingYear = !choosingYear }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${months[month.monthValue - 1]} ${month.year}", style = Type.CardTitle.copy(fontSize = 17.sp))
                Icon(
                    if (choosingYear) Cupertino.ChevronUp else Cupertino.ChevronDown, null, tint = Tokens.TextSecondary,
                    modifier = Modifier.padding(start = 6.dp).size(14.dp),
                )
            }
            if (!choosingYear) {
                CircleIconButton(Cupertino.ChevronLeft, stringResource(R.string.cd_previous_month), { month = month.minusMonths(1) }, size = 36.dp, enabled = month > firstMonth)
                CircleIconButton(
                    Cupertino.ChevronForward, stringResource(R.string.cd_next_month), { month = month.plusMonths(1) },
                    size = 36.dp, modifier = Modifier.padding(start = 8.dp), enabled = month < lastMonth,
                )
            }
        }
        // The month keeps its size under the year list, so the sheet doesn't jump between the two.
        Box(Modifier.padding(top = 8.dp)) {
            MonthGrid(month, start, end, max, min, enabled = !choosingYear, onPick = ::pick, modifier = Modifier.alpha(if (choosingYear) 0f else 1f))
            if (choosingYear) {
                YearGrid(
                    years = (firstMonth.year..lastMonth.year).toList(),
                    selected = month.year,
                    onPick = { y ->
                        month = YearMonth.of(y, month.monthValue).coerceIn(firstMonth, lastMonth)
                        choosingYear = false
                    },
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DialogTextButton(stringResource(R.string.cancel), onCancel)
            DialogPillButton(stringResource(R.string.save), { start?.let { s -> onSave(s, end ?: s) } }, enabled = start != null)
        }
    }
}

@Composable
private fun RowScope.DateTile(label: String, date: LocalDate?, active: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.weight(1f).clip(shape)
            .background(if (active) Tokens.Inset else Tokens.Card)
            .border(if (active) 1.5.dp else 1.dp, if (active) Tokens.Ink else Tokens.Border, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        Text(label, style = Type.Secondary.copy(fontSize = 12.sp))
        Text(
            date?.let { QAZO_DATE.formatUi(it) } ?: "—",
            style = Type.Body.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = if (date == null) Tokens.Label else Tokens.Ink),
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** Six rows of days in the user's week order; the chosen span is a band between two filled circles. */
@Composable
private fun MonthGrid(
    month: YearMonth,
    start: LocalDate?,
    end: LocalDate?,
    max: LocalDate,
    min: LocalDate?,
    enabled: Boolean,
    onPick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val weekStart = LocalWeekStart.current
    val names = stringArrayResource(R.array.weekdays_min)
    val band = Tokens.Selected.copy(alpha = 0.14f)
    val last = end ?: start
    Column(modifier) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            for (d in weekOrder(weekStart)) {
                Text(names[d - 1], style = Type.Label.copy(letterSpacing = 0.sp), textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
        val first = month.atDay(1)
        val cells = List(calendarLead(first, weekStart)) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
        for (week in 0 until 6) {
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                for (i in 0 until 7) {
                    val day = cells.getOrNull(week * 7 + i)
                    Box(Modifier.weight(1f).aspectRatio(1.1f), contentAlignment = Alignment.Center) {
                        if (day == null) return@Box
                        val pickable = day <= max && (min == null || day >= min)
                        val isEnd = day == start || day == last
                        val inside = start != null && last != null && day > start && day < last
                        // The band reaches the circle from its side only, so it starts and stops at the ends' centres.
                        if (start != null && last != null && start != last && (inside || isEnd)) {
                            Row(Modifier.fillMaxWidth().fillMaxHeight(0.82f)) {
                                Box(Modifier.weight(1f).fillMaxHeight().background(if (day == start) Color.Transparent else band))
                                Box(Modifier.weight(1f).fillMaxHeight().background(if (day == last) Color.Transparent else band))
                            }
                        }
                        Box(
                            Modifier.fillMaxHeight(0.82f).aspectRatio(1f).clip(CircleShape)
                                .background(if (isEnd) Tokens.Selected else Color.Transparent)
                                .clickable(enabled = enabled && pickable, role = Role.Button) { onPick(day) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "${day.dayOfMonth}",
                                style = Type.Figures.copy(
                                    fontSize = 15.sp,
                                    fontWeight = if (isEnd) FontWeight.SemiBold else FontWeight.Normal,
                                    color = when {
                                        isEnd -> Tokens.OnSelected
                                        !pickable -> Tokens.Label
                                        else -> Tokens.Ink
                                    },
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun YearGrid(years: List<Int>, selected: Int, onPick: (Int) -> Unit, modifier: Modifier = Modifier) {
    val state = rememberLazyGridState(initialFirstVisibleItemIndex = (years.indexOf(selected) - 8).coerceAtLeast(0))
    LazyVerticalGrid(
        GridCells.Fixed(4),
        modifier.background(Tokens.Card),
        state = state,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(years) { y ->
            val on = y == selected
            Box(
                Modifier.fillMaxWidth().height(44.dp).clip(CircleShape)
                    .background(if (on) Tokens.Selected else Tokens.Inset)
                    .clickable(role = Role.Button) { onPick(y) },
                contentAlignment = Alignment.Center,
            ) {
                Text("$y", style = Type.Figures.copy(fontSize = 16.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) Tokens.OnSelected else Tokens.Ink))
            }
        }
    }
}

private val QAZO_DATE = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

/** How far back the year list goes when the birth date isn't known yet. */
private const val EARLIEST_YEARS = 80L
