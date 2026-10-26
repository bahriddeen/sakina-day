package uz.sakina.ui.upcoming

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.serialization.Serializable
import uz.sakina.R
import uz.sakina.planner.Anchor
import uz.sakina.planner.PlannedTask
import uz.sakina.planner.calendarLead
import uz.sakina.planner.startOfWeek
import uz.sakina.planner.weekOrder
import uz.sakina.ui.clock
import uz.sakina.ui.components.OutlineButton
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.durationText
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.prayerName
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

@Serializable data object UpcomingRoute

@Composable
fun UpcomingScreen(
    onBack: () -> Unit,
    onOpenTask: (PlannedTask) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onAdd: (LocalDate) -> Unit,
    vm: UpcomingViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    UpcomingContent(
        ui ?: return, onBack = onBack, onOpenTask = onOpenTask, onOpenDay = onOpenDay, onAdd = onAdd,
        onToggle = vm::toggleDone, onShowUntil = vm::showUntil, onLoadMore = vm::loadMore,
    )
}

/**
 * Upcoming, opened from Today's date: a week strip that opens into a month (tap the month or drag the handle), and
 * below it every day from today with its tasks in time order and its habits folded into one line. The strip follows
 * the list; tapping a day scrolls to it. A day's heading (or a past day in the month) opens that day on Today.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun UpcomingContent(
    ui: UpcomingUi,
    onBack: () -> Unit,
    onOpenTask: (PlannedTask) -> Unit,
    onOpenDay: (LocalDate) -> Unit,
    onAdd: (LocalDate) -> Unit,
    onToggle: (PlannedTask) -> Unit,
    onShowUntil: (LocalDate) -> Unit,
    onLoadMore: () -> Unit,
    startExpanded: Boolean = false,
) {
    val list = rememberLazyListState()
    // Every day is two list items, its heading and its card, so day i starts at item 2i.
    val selected by remember(ui.days) { derivedStateOf { ui.days.getOrNull(list.firstVisibleItemIndex / 2)?.date ?: ui.today } }
    var expanded by rememberSaveable { mutableStateOf(startExpanded) }
    var scrollTo by remember { mutableStateOf<LocalDate?>(null) }
    val openHabits = remember { mutableStateMapOf<LocalDate, Boolean>() }

    // A picked day past what's loaded waits for it, then scrolls there.
    LaunchedEffect(scrollTo, ui.days.size) {
        val target = scrollTo ?: return@LaunchedEffect
        val i = ui.days.indexOfFirst { it.date == target }
        if (i >= 0) { list.animateScrollToItem(i * 2); scrollTo = null }
    }
    // Near the end, load the next days.
    LaunchedEffect(list, ui.days.size) {
        // Only once laid out: before the first frame there are no items, which would look like the end.
        snapshotFlow { list.layoutInfo.totalItemsCount > 0 && (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= list.layoutInfo.totalItemsCount - 8 }
            .distinctUntilChanged().filter { it }.collect { onLoadMore() }
    }

    fun pick(day: LocalDate) {
        if (day < ui.today) { onOpenDay(day); return }
        if (day > ui.today.plusDays(UpcomingViewModel.MAX_DAYS - 1L)) return
        onShowUntil(day)
        scrollTo = day
    }

    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(R.string.upcoming_title), onBack = onBack) {
            if (selected != ui.today) OutlineButton(stringResource(R.string.today_back_to_today), onClick = { pick(ui.today) })
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Tokens.Selected)
                    .clickable(role = Role.Button) { onAdd(selected) },
                contentAlignment = Alignment.Center,
            ) { Icon(Cupertino.Plus, stringResource(R.string.add), tint = Tokens.OnSelected) }
        }
        CalendarStrip(ui, selected, expanded, onToggleExpanded = { expanded = !expanded }, onPick = ::pick, onShowRange = onShowUntil)
        HorizontalDivider(color = Tokens.Hairline)
        LazyColumn(state = list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp), modifier = Modifier.fillMaxSize()) {
            for (day in ui.days) {
                stickyHeader(key = "h-${day.date}") { DayHeading(day.date, ui.today) { onOpenDay(day.date) } }
                item(key = "d-${day.date}") {
                    DayCard(
                        day, ui, open = openHabits[day.date] == true,
                        onToggleHabits = { openHabits[day.date] = openHabits[day.date] != true },
                        onOpenTask = onOpenTask, onToggle = onToggle,
                    )
                }
            }
        }
    }
}

/** "Monday, 26 Oct · Today": pinned while its day scrolls by; tap it to open the day on Today. */
@Composable
private fun DayHeading(date: LocalDate, today: LocalDate, onOpen: () -> Unit) {
    val label = stringResource(
        R.string.today_date_label,
        stringArrayResource(R.array.today_weekdays)[date.dayOfWeek.value - 1], date.dayOfMonth,
        stringArrayResource(R.array.today_months)[date.monthValue - 1],
    )
    val suffix = when (date) {
        today -> stringResource(R.string.today_back_to_today)
        today.plusDays(1) -> stringResource(R.string.quick_add_tomorrow)
        else -> null
    }
    Row(
        Modifier.fillMaxWidth().background(Tokens.Page).heightIn(min = 52.dp)
            .clickable(role = Role.Button, onClick = onOpen).padding(start = 4.dp, top = 12.dp, bottom = 6.dp)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = Type.BodyStrong.copy(fontWeight = FontWeight.SemiBold))
        if (suffix != null) Text(" · $suffix", style = Type.Body.copy(color = Tokens.TextSecondary))
        Spacer(Modifier.weight(1f))
        Icon(Cupertino.ChevronForward, null, tint = Tokens.Label, modifier = Modifier.size(16.dp))
    }
}

/** A day's tasks on one card, and its habits as one line ("5 habits ⌄") that opens to list them. Nothing for a free day. */
@Composable
private fun DayCard(
    day: UpcomingDay,
    ui: UpcomingUi,
    open: Boolean,
    onToggleHabits: () -> Unit,
    onOpenTask: (PlannedTask) -> Unit,
    onToggle: (PlannedTask) -> Unit,
) {
    if (day.tasks.isEmpty() && day.habits.isEmpty()) {
        Text(stringResource(R.string.upcoming_free), style = Type.Secondary.copy(fontSize = 14.sp), modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
        return
    }
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.padding(bottom = 8.dp).fillMaxWidth().clip(shape).background(Tokens.Card).border(1.dp, Tokens.Border, shape).animateContentSize()) {
        day.tasks.forEachIndexed { i, task ->
            if (i > 0) HorizontalDivider(color = Tokens.Hairline)
            TaskRow(task, ui, onOpen = { onOpenTask(task) }, onToggle = { onToggle(task) })
        }
        if (day.habits.isNotEmpty()) {
            if (day.tasks.isNotEmpty()) HorizontalDivider(color = Tokens.Hairline)
            val turn by animateFloatAsState(if (open) 180f else 0f, label = "habitsChevron")
            val count = LocalContext.current.resources.getQuantityString(R.plurals.upcoming_habits, day.habits.size, day.habits.size)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(open, role = Role.Button) { onToggleHabits() }.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Cupertino.Flame, null, tint = Tokens.TextSecondary, modifier = Modifier.size(18.dp))
                Text(count, style = Type.Body.copy(fontSize = 15.sp, color = Tokens.TextSecondary), modifier = Modifier.padding(start = 10.dp).weight(1f))
                Icon(Cupertino.ChevronDown, null, tint = Tokens.TextSecondary, modifier = Modifier.size(16.dp).rotate(turn))
            }
            if (open) day.habits.forEach { task ->
                HorizontalDivider(color = Tokens.Hairline)
                TaskRow(task, ui, onOpen = { onOpenTask(task) }, onToggle = { onToggle(task) })
            }
        }
    }
}

/** Tick, name and "After Fajr · 05:38 · 20 min". Only today's tick works: a future day can't be done yet. */
@Composable
private fun TaskRow(task: PlannedTask, ui: UpcomingUi, onOpen: () -> Unit, onToggle: () -> Unit) {
    val isToday = task.date == ui.today
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 4.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(48.dp)
                .then(if (isToday) Modifier.toggleable(task.isDone, role = Role.Checkbox) { onToggle() }.semantics { contentDescription = task.activity.title } else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.size(22.dp).clip(CircleShape)
                    .background(if (task.isDone) Tokens.Selected else Color.Transparent)
                    .then(if (task.isDone) Modifier else Modifier.border(1.5.dp, if (isToday) Tokens.Label else Tokens.Border, CircleShape)),
                contentAlignment = Alignment.Center,
            ) { if (task.isDone) Icon(Cupertino.Checkmark, null, tint = Tokens.OnSelected, modifier = Modifier.size(14.dp)) }
        }
        Column(Modifier.padding(vertical = 11.dp).weight(1f)) {
            Text(task.activity.title, style = Type.TaskTitle.copy(fontSize = 16.sp, color = if (task.isDone) Tokens.TextSecondary else Tokens.Ink))
            val after = (task.activity.anchor as? Anchor.AfterPrayer)?.let {
                stringResource(R.string.habit_after_prayer, prayerName(it.prayer)).replaceFirstChar { c -> c.uppercase() }
            }
            Text(
                listOfNotNull(after, task.start?.let { clock(it, ui.zone) }, durationText(task.activity.durationMin)).joinToString(" · "),
                style = Type.Secondary.copy(fontSize = 13.5.sp, fontFeatureSettings = "tnum"),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

/**
 * The week the list is at, Monday (or the user's first day) to Sunday; tap the month name or drag the handle to open
 * the whole month. Swipe for other weeks or months. Today is in bold accent, the shown day filled, a dot marks tasks.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalendarStrip(
    ui: UpcomingUi,
    selected: LocalDate,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onPick: (LocalDate) -> Unit,
    onShowRange: (LocalDate) -> Unit,
) {
    val order = weekOrder(ui.weekStart)
    val dayNames = stringArrayResource(R.array.weekdays_min)
    val months = stringArrayResource(R.array.months)
    val firstWeek = ui.today.startOfWeek(ui.weekStart).minusWeeks(WEEKS_BACK.toLong())
    val firstMonth = ui.today.withDayOfMonth(1).minusMonths(MONTHS_BACK.toLong())
    val weekPage = { d: LocalDate -> ChronoUnit.WEEKS.between(firstWeek, d.startOfWeek(ui.weekStart)).toInt() }
    val monthPage = { d: LocalDate -> ChronoUnit.MONTHS.between(firstMonth, d.withDayOfMonth(1)).toInt() }
    val weeks = rememberPagerState(initialPage = weekPage(selected)) { WEEKS_BACK + WEEKS_AHEAD }
    val monthsPager = rememberPagerState(initialPage = monthPage(selected)) { MONTHS_BACK + MONTHS_AHEAD }
    // Follow the list with the pager on screen only: the hidden one isn't laid out, and scrolling it would wait forever.
    LaunchedEffect(selected, expanded) {
        if (expanded) monthsPager.animateScrollToPage(monthPage(selected).coerceIn(0, monthsPager.pageCount - 1))
        else weeks.animateScrollToPage(weekPage(selected).coerceIn(0, weeks.pageCount - 1))
    }
    // Load the days of the week or month swiped to, so their dots show.
    LaunchedEffect(expanded, weeks.currentPage, monthsPager.currentPage) {
        val end = if (expanded) firstMonth.plusMonths(monthsPager.currentPage + 1L).minusDays(1) else firstWeek.plusWeeks(weeks.currentPage.toLong()).plusDays(6)
        onShowRange(end)
    }
    val shownMonth = if (expanded) firstMonth.plusMonths(monthsPager.currentPage.toLong()) else firstWeek.plusWeeks(weeks.currentPage.toLong())
    val turn by animateFloatAsState(if (expanded) 180f else 0f, label = "monthChevron")
    val handleLabel = stringResource(if (expanded) R.string.upcoming_show_week else R.string.upcoming_show_month)

    Column(
        Modifier.fillMaxWidth().background(Tokens.Card).animateContentSize()
            .pointerInput(expanded) {
                // Drag down to open the month, up to close it.
                detectVerticalDragGestures { _, dy -> if ((dy > 8 && !expanded) || (dy < -8 && expanded)) onToggleExpanded() }
            },
    ) {
        Row(
            Modifier.padding(start = 12.dp, top = 4.dp).heightIn(min = 44.dp).clip(RoundedCornerShape(10.dp))
                .toggleable(expanded, role = Role.Button) { onToggleExpanded() }.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("${months[shownMonth.monthValue - 1]} ${shownMonth.year}", style = Type.BodyStrong.copy(fontWeight = FontWeight.SemiBold))
            Icon(Cupertino.ChevronDown, null, tint = Tokens.TextSecondary, modifier = Modifier.padding(start = 6.dp).size(16.dp).rotate(turn))
        }
        Row(Modifier.padding(horizontal = 8.dp)) {
            order.forEach { Text(dayNames[it - 1], style = Type.Secondary.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), textAlign = TextAlign.Center) }
        }
        if (expanded) {
            HorizontalPager(monthsPager, modifier = Modifier.fillMaxWidth()) { page ->
                val first = firstMonth.plusMonths(page.toLong())
                val cells = List(calendarLead(first, ui.weekStart)) { null } + (1..first.lengthOfMonth()).map { first.withDayOfMonth(it) }
                Column(Modifier.padding(horizontal = 8.dp)) {
                    // Always six rows, so the strip keeps its height from month to month.
                    cells.chunked(7).let { it + List(6 - it.size) { emptyList() } }.forEach { week ->
                        Row { for (i in 0 until 7) DayCell(week.getOrNull(i), ui, selected, showMonth = false, onPick = onPick) }
                    }
                }
            }
        } else {
            HorizontalPager(weeks, modifier = Modifier.fillMaxWidth()) { page ->
                val start = firstWeek.plusWeeks(page.toLong())
                Row(Modifier.padding(horizontal = 8.dp)) { for (i in 0 until 7) DayCell(start.plusDays(i.toLong()), ui, selected, showMonth = true, onPick = onPick) }
            }
        }
        // The handle: tap (or drag) to open or close the month.
        Box(
            Modifier.fillMaxWidth().height(24.dp).toggleable(expanded, role = Role.Button) { onToggleExpanded() }
                .semantics { contentDescription = handleLabel },
            contentAlignment = Alignment.Center,
        ) { Box(Modifier.size(36.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(Tokens.Hairline)) }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.DayCell(day: LocalDate?, ui: UpcomingUi, selected: LocalDate, showMonth: Boolean, onPick: (LocalDate) -> Unit) {
    Box(Modifier.weight(1f).height(if (showMonth) 60.dp else 52.dp), contentAlignment = Alignment.Center) {
        if (day == null) return@Box
        val isSel = day == selected
        val isToday = day == ui.today
        val past = day < ui.today
        val beyond = day > ui.today.plusDays(UpcomingViewModel.MAX_DAYS - 1L)
        val months = stringArrayResource(R.array.today_months)
        // TalkBack hears the whole day ("Thursday, 29 Oct"), not just "29".
        val label = stringResource(
            R.string.today_date_label, stringArrayResource(R.array.today_weekdays)[day.dayOfWeek.value - 1], day.dayOfMonth, months[day.monthValue - 1],
        )
        Column(
            Modifier.clip(RoundedCornerShape(14.dp)).clickable(enabled = !beyond, role = Role.Button) { onPick(day) }
                .semantics(mergeDescendants = true) { this.selected = isSel; contentDescription = label }
                .padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The first of a month in the week strip says which month it starts ("Nov / 1").
            if (showMonth) Text(if (day.dayOfMonth == 1) months[day.monthValue - 1] else "", style = Type.Secondary.copy(fontSize = 11.sp), maxLines = 1)
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(if (isSel) Tokens.Selected else Color.Transparent),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "${day.dayOfMonth}",
                    style = Type.Body.copy(
                        color = when {
                            isSel -> Tokens.OnSelected
                            isToday -> Tokens.Selected // today in the accent, so it's found at a glance
                            past || beyond -> Tokens.Label
                            else -> Tokens.Ink
                        },
                        fontWeight = if (isSel || isToday) FontWeight.Bold else null,
                    ),
                )
            }
            Box(Modifier.padding(top = 2.dp).size(4.dp).clip(CircleShape).background(if (day in ui.busy && !isSel) Tokens.Label else Color.Transparent))
        }
    }
}

private const val WEEKS_BACK = 26
private const val WEEKS_AHEAD = 60
private const val MONTHS_BACK = 12
private const val MONTHS_AHEAD = 14
