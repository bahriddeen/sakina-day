package uz.sakina.ui.today

import androidx.compose.ui.graphics.graphicsLayer
import uz.sakina.ui.components.AppSnackbarHost
import uz.sakina.ui.icons.Cupertino
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.PlannedTask
import uz.sakina.prayer.Prayer
import uz.sakina.ui.categoryName
import uz.sakina.ui.clock
import uz.sakina.ui.durationText
import uz.sakina.ui.components.CategoryDot
import uz.sakina.ui.components.MCard
import uz.sakina.ui.components.OutlineButton
import uz.sakina.ui.components.ScreenHeader
import uz.sakina.ui.hijriMonth
import uz.sakina.ui.prayerName
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type

data class TodayActions(
    val onAdd: (Prayer?) -> Unit = {},
    val onOpenTask: (PlannedTask) -> Unit = {},
    val onTogglePrayer: (Prayer) -> Unit = {},
    val onToggleDone: (PlannedTask) -> Unit = {},
    val onSkip: (PlannedTask) -> Unit = {},
    val onRestoreStatus: (PlannedTask, OccurrenceStatus?) -> Unit = { _, _ -> },
    val onSelectDate: (LocalDate?) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onUndoDelete: () -> Unit = {},
    val onDismissUndo: () -> Unit = {},
    val onSuggest: (TodaySuggestion, String) -> Unit = { _, _ -> },
    val onOpenQazo: () -> Unit = {},
    val onNewNote: () -> Unit = {},
)

@Composable
fun TodayScreen(
    onAdd: (Prayer?, LocalDate?) -> Unit,
    onOpenTask: (PlannedTask) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenQazo: () -> Unit = {},
    onNewNote: () -> Unit = {},
    vm: TodayViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val qazoLeft by vm.qazoLeft.collectAsStateWithLifecycle()
    val pendingUndo by vm.pendingUndo.collectAsStateWithLifecycle()
    val current = ui ?: return
    TodayContent(
        current,
        deletedTitle = pendingUndo?.activity?.title,
        qazoLeft = qazoLeft,
        actions = TodayActions(
            onAdd = { onAdd(it, if (current.isToday) null else current.day) },
            onOpenTask = onOpenTask,
            onTogglePrayer = vm::togglePrayer,
            onToggleDone = { vm.setDone(it, !it.isDone) },
            onSkip = vm::skip,
            onRestoreStatus = vm::setStatus,
            onSelectDate = vm::selectDate,
            onOpenSettings = onOpenSettings,
            onUndoDelete = vm::undoDelete,
            onDismissUndo = vm::dismissUndo,
            onSuggest = vm::addSuggestion,
            onOpenQazo = onOpenQazo,
            onNewNote = onNewNote,
        ),
    )
}

@Composable
fun TodayContent(ui: TodayUi, actions: TodayActions, deletedTitle: String? = null, qazoLeft: Int? = null) {
    val haptics = LocalHapticFeedback.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCalendar by remember { mutableStateOf(false) }
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val skippedText = stringResource(R.string.task_skipped_snack)
    val doneText = stringResource(R.string.task_done_snack)
    val undoText = stringResource(R.string.undo)
    val deletedText = stringResource(R.string.task_deleted_snack)
    LaunchedEffect(deletedTitle) {
        if (deletedTitle == null) return@LaunchedEffect
        snackbar.currentSnackbarData?.dismiss()
        val r = snackbar.showSnackbar("$deletedText · $deletedTitle", actionLabel = undoText, duration = SnackbarDuration.Long)
        if (r == SnackbarResult.ActionPerformed) actions.onUndoDelete() else actions.onDismissUndo()
    }

    fun announce(message: String, task: PlannedTask, previous: OccurrenceStatus?) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(message, actionLabel = undoText, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) actions.onRestoreStatus(task, previous)
        }
    }

    LaunchedEffect(ui.day) { expanded.clear() }

    fun done(task: PlannedTask) {
        haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
        if (!task.isDone) announce(doneText.format(task.activity.title), task, task.status)
        actions.onToggleDone(task)
    }

    fun skip(task: PlannedTask) {
        haptics.performHapticFeedback(HapticFeedbackType.ToggleOff)
        actions.onSkip(task)
        announce(skippedText, task, task.status)
    }

    val hijri = ui.state.hijri(ui.day)
    // Short names in English ("Thu 15 Oct"), full ones in Uzbek ("Payshanba, 15-oktabr") and Russian ("Четверг, 15 октября").
    val dateLabel = stringResource(
        R.string.today_date_label,
        stringArrayResource(R.array.today_weekdays)[ui.day.dayOfWeek.value - 1], ui.day.dayOfMonth,
        stringArrayResource(R.array.today_months)[ui.day.monthValue - 1],
    )
    val hijriLabel = "${hijri.day} ${hijriMonth(hijri)}"

    Box(Modifier.fillMaxSize().background(Tokens.Page)) {
        Column(Modifier.fillMaxSize()) {
            ScreenHeader(
                title = if (ui.isToday) stringResource(R.string.today_title, dateLabel) else dateLabel,
                subtitle = listOf(hijriLabel, ui.state.settings.city).filter { it.isNotBlank() }.joinToString(" · "),
            ) {
                if (!ui.isToday) {
                    OutlineButton(stringResource(R.string.today_back_to_today), onClick = { actions.onSelectDate(null) })
                }
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Tokens.Selected)
                        .clickable(role = Role.Button) { actions.onAdd(null) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Cupertino.Plus, stringResource(R.string.add), tint = Tokens.OnSelected) }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ui.phoneZoneDiffers?.let { zone ->
                    item(key = "zone") {
                        MCard {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Cupertino.MapPin, null, tint = Tokens.Now)
                                Text(stringResource(R.string.today_zone_title, zone), style = Type.BodyStrong, modifier = Modifier.padding(start = 8.dp))
                            }
                            Text(stringResource(R.string.today_zone_body, ui.state.settings.city.ifBlank { ui.state.settings.timezone }), style = Type.Secondary, modifier = Modifier.padding(vertical = 8.dp))
                            OutlineButton(stringResource(R.string.today_zone_cta), onClick = actions.onOpenSettings)
                        }
                    }
                }
                item(key = "dial") { DialCard(ui, actions, qazoLeft) }
                item(key = "calendar") {
                    MCard(Modifier.clickable { showCalendar = true }, padding = 14.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Cupertino.Calendar, null, tint = Tokens.Ink, modifier = Modifier.size(20.dp))
                            Text(stringResource(R.string.today_calendar), style = Type.Body, modifier = Modifier.padding(start = 10.dp).weight(1f))
                            Icon(Cupertino.ChevronDown, null, tint = Tokens.TextSecondary)
                        }
                    }
                }

                val totalTasks = ui.plan.blocks.sumOf { it.tasks.size } + ui.plan.looseTasks.size
                // An empty day from today on, with prayer times: how to plan it, and three tasks to start with.
                if (totalTasks == 0 && ui.day >= ui.state.today && ui.state.schedule(ui.day) != null) {
                    item(key = "plan") { PlanDayCard(actions.onSuggest) }
                } else if (totalTasks == 0) {
                    item(key = "empty") {
                        Text(
                            stringResource(if (ui.day < ui.state.today) R.string.today_empty_past else R.string.today_empty),
                            style = Type.Secondary,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        )
                    }
                }

                val hasSchedule = ui.state.schedule(ui.day) != null
                // Night: fixed-time tasks before Fajr, under a moon instead of a prayer's tick circle.
                if (hasSchedule && ui.plan.looseTasks.isNotEmpty()) {
                    item(key = "night") {
                        val fajr = ui.plan.blocks.firstOrNull()?.time
                        TaskGroupCard(
                            title = stringResource(R.string.today_night_group),
                            tasks = ui.plan.looseTasks, ui = ui,
                            isPast = ui.isToday && fajr != null && fajr <= ui.state.now,
                            expanded = expanded["night"] == true, onToggleExpanded = { expanded["night"] = expanded["night"] != true },
                            onDone = ::done, onSkip = ::skip, onOpen = actions.onOpenTask,
                            leading = { Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) { Icon(Cupertino.Moon, null, tint = Tokens.TextSecondary, modifier = Modifier.size(20.dp)) } },
                        )
                    }
                }

                for ((index, block) in ui.plan.blocks.withIndex()) {
                    val nextTime = ui.plan.blocks.getOrNull(index + 1)?.time ?: ui.state.schedule(ui.day)?.end
                    val key = block.prayer.name
                    item(key = "prayer-$key") {
                        val prayed = block.prayer in ui.prayed
                        val name = prayerName(block.prayer)
                        TaskGroupCard(
                            title = name,
                            time = block.time?.let { clock(it, ui.state.zone) },
                            isNow = ui.isToday && ui.state.currentPeriod == block.prayer,
                            tasks = block.tasks, ui = ui,
                            isPast = ui.isToday && nextTime != null && nextTime <= ui.state.now,
                            expanded = expanded[key] == true, onToggleExpanded = { expanded[key] = expanded[key] != true },
                            onDone = ::done, onSkip = ::skip, onOpen = actions.onOpenTask,
                            onAdd = if (hasSchedule) ({ actions.onAdd(block.prayer) }) else null,
                            addLabel = stringResource(R.string.today_add_after, name),
                            leading = {
                                CheckCircle(prayed, name) {
                                    haptics.performHapticFeedback(if (prayed) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                                    actions.onTogglePrayer(block.prayer)
                                }
                            },
                        )
                    }
                }

                if (!hasSchedule && ui.plan.looseTasks.isNotEmpty()) {
                    item(key = "loose") {
                        TaskGroupCard(
                            title = stringResource(R.string.unscheduled),
                            tasks = ui.plan.looseTasks, ui = ui, isPast = false,
                            expanded = false, onToggleExpanded = {},
                            onDone = ::done, onSkip = ::skip, onOpen = actions.onOpenTask,
                        )
                    }
                }
            }
        }
        AppSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp))
    }

    if (showCalendar) {
        CalendarPopup(
            selected = ui.day,
            today = ui.state.today,
            onPick = {
                actions.onSelectDate(if (it == ui.state.today) null else it)
                showCalendar = false
            },
            onDismiss = { showCalendar = false },
        )
    }
}

@Composable
private fun DialCard(ui: TodayUi, actions: TodayActions, qazoLeft: Int?) {
    val schedule = ui.state.schedule(ui.day)
    if (schedule == null) {
        MCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Cupertino.MapPin, null, tint = Tokens.Ink)
                Text(stringResource(R.string.today_set_location_title), style = Type.BodyStrong, modifier = Modifier.padding(start = 8.dp))
            }
            Text(stringResource(R.string.today_set_location_body), style = Type.Secondary, modifier = Modifier.padding(vertical = 8.dp))
            OutlineButton(stringResource(R.string.today_set_location_cta), onClick = actions.onOpenSettings)
        }
        return
    }
    val zone = ui.state.zone
    MCard(padding = 0.dp) {
        Box(Modifier.padding(8.dp)) {
            when (val c = dialCenter(ui.isToday, ui.state.next, schedule, ui.state.now)) {
                is DialCenter.Countdown -> PrayerDial(
                    schedule = schedule,
                    now = ui.state.now,
                    nextLabel = stringResource(R.string.today_next, prayerName(c.prayer).uppercase()),
                    countdown = stringResource(R.string.today_countdown, c.minutes / 60, c.minutes % 60),
                    atLabel = stringResource(R.string.today_at, clock(c.at, zone)),
                    prayed = ui.prayed,
                )
                // Another day: its Fajr in the middle and its Maghrib below, no countdown.
                is DialCenter.Times -> PrayerDial(
                    schedule = schedule,
                    now = null,
                    nextLabel = prayerName(Prayer.FAJR).uppercase(),
                    countdown = clock(c.fajr, zone),
                    atLabel = "${prayerName(Prayer.MAGHRIB).uppercase()} ${clock(c.maghrib, zone)}",
                    prayed = ui.prayed,
                )
            }
        }
        HorizontalDivider(color = Tokens.Hairline)
        Row(Modifier.height(IntrinsicSize.Min)) {
            Shortcut(
                Cupertino.MoonStars, stringResource(R.string.today_qazo),
                qazoLeft?.takeIf { it > 0 }?.let { stringResource(R.string.today_qazo_left, uz.sakina.qazo.ui.grouped(it)) },
                actions.onOpenQazo,
                short = qazoLeft?.takeIf { it > 0 }?.let { uz.sakina.qazo.ui.grouped(it) },
            )
            VerticalDivider(color = Tokens.Hairline)
            Shortcut(Cupertino.DocText, stringResource(R.string.today_note), null, actions.onNewNote)
        }
    }
}

/**
 * Half of the dial's footer: a mini-app one tap away from Today ("Qazo · 12 left", "Note"). A [detail] too long for
 * the half ("1,204 left" on a narrow phone) gives way to its [short] form ("1,204").
 */
@Composable
private fun RowScope.Shortcut(icon: ImageVector, label: String, detail: String?, onClick: () -> Unit, short: String? = null) {
    var useShort by remember(detail) { mutableStateOf(false) }
    Row(
        Modifier.weight(1f).heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Tokens.Ink, modifier = Modifier.size(20.dp))
        Text(
            label, style = Type.Body.copy(fontWeight = FontWeight.SemiBold), maxLines = 1,
            modifier = Modifier.padding(start = 8.dp),
        )
        if (detail != null) {
            Text(
                " · ${if (useShort && short != null) short else detail}", style = Type.Body.copy(color = Tokens.TextSecondary),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (it.hasVisualOverflow && short != null) useShort = true },
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

/**
 * One prayer (or Night) and the tasks after it, on one card. The header has the tick circle, the name and time,
 * "Now" for the current prayer, how far along its tasks are and a + to add one. Done tasks fold away: once the
 * prayer's time has passed, behind "1 done ⌄" while some are still open; and for any prayer, into the header's
 * "4 of 4 done ⌄" once all are.
 */
@Composable
private fun TaskGroupCard(
    title: String,
    tasks: List<PlannedTask>,
    ui: TodayUi,
    isPast: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onDone: (PlannedTask) -> Unit,
    onSkip: (PlannedTask) -> Unit,
    onOpen: (PlannedTask) -> Unit,
    time: String? = null,
    isNow: Boolean = false,
    onAdd: (() -> Unit)? = null,
    addLabel: String? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    val doneCount = tasks.count { it.isDone }
    val open = tasks.size - doneCount
    // A passed prayer folds its done tasks; any prayer folds once all its tasks are done, the current one too.
    val folds = doneCount > 0 && (isPast || open == 0)
    val shown = if (folds && !expanded) tasks.filterNot { it.isDone } else tasks
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(Tokens.Card)
            .border(if (isNow) 1.5.dp else 1.dp, if (isNow) Tokens.Selected else Tokens.Border, shape)
            .animateContentSize(),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 14.dp, end = if (onAdd != null) 2.dp else 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leading != null) {
                leading()
                Spacer(Modifier.width(12.dp))
            }
            Text(title, style = Type.BodyStrong.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
            if (time != null) {
                Text(time, style = Type.Secondary.copy(fontSize = 15.sp, fontFeatureSettings = "tnum"), modifier = Modifier.padding(start = 8.dp))
            }
            if (isNow) NowPill(Modifier.padding(start = 10.dp))
            Spacer(Modifier.weight(1f))
            when {
                tasks.isEmpty() -> Unit
                open > 0 -> Text(stringResource(R.string.today_left, open), style = Type.Secondary, modifier = Modifier.padding(start = 8.dp))
                else -> FoldToggle(stringResource(R.string.today_done_of, doneCount, tasks.size), expanded, onToggleExpanded)
            }
            if (onAdd != null) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onAdd)
                        .semantics { contentDescription = addLabel.orEmpty() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Cupertino.Plus, null, tint = Tokens.Ink, modifier = Modifier.size(20.dp)) }
            }
        }
        for (task in shown) {
            HorizontalDivider(color = Tokens.Hairline)
            SwipeTask(task, onDone = onDone, onSkip = onSkip) {
                TaskRow(task, ui, onToggle = { onDone(task) }, onOpen = { onOpen(task) })
            }
        }
        if (folds && open > 0) {
            HorizontalDivider(color = Tokens.Hairline)
            // 46 dp + the toggle's own 8 dp: in line with the task titles.
            Box(Modifier.padding(start = 46.dp, top = 4.dp, bottom = 4.dp)) {
                FoldToggle(stringResource(R.string.today_show_done, doneCount), expanded, onToggleExpanded)
            }
        }
    }
}

/** "1 done ⌄": shows or hides a prayer's done tasks; the chevron turns up while they're shown. */
@Composable
private fun FoldToggle(text: String, expanded: Boolean, onClick: () -> Unit) {
    val turn by animateFloatAsState(if (expanded) 180f else 0f, label = "foldChevron")
    val stateText = stringResource(if (expanded) R.string.state_expanded else R.string.state_collapsed)
    Row(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { stateDescription = stateText }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = Type.Secondary)
        Icon(Cupertino.ChevronDown, null, tint = Tokens.TextSecondary, modifier = Modifier.padding(start = 6.dp).size(13.dp).graphicsLayer { rotationZ = turn })
    }
}

@Composable
private fun NowPill(modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(Tokens.Inset).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(Tokens.Gold))
        Text(stringResource(R.string.today_now_badge), style = Type.Secondary.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Tokens.Ink), modifier = Modifier.padding(start = 6.dp))
    }
}

@Composable
private fun CheckCircle(checked: Boolean, label: String, onClick: () -> Unit) {
    val scale by animateFloatAsState(if (checked) 1f else 0.6f, label = "check")
    Box(
        Modifier.size(28.dp).clip(CircleShape)
            .background(if (checked) Tokens.CheckboxChecked else Color.Transparent)
            .border(1.5.dp, Tokens.CheckboxChecked, CircleShape)
            // TalkBack: "Maghrib, checkbox, checked", not an unnamed box with no state.
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        if (checked) Icon(Cupertino.Checkmark, null, tint = Tokens.OnSelected, modifier = Modifier.size(18.dp).scale(scale))
    }
}

@Composable
private fun SwipeTask(task: PlannedTask, onDone: (PlannedTask) -> Unit, onSkip: (PlannedTask) -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
    val scope = rememberCoroutineScope()
    val skipLabel = stringResource(R.string.task_skip_today)
    SwipeToDismissBox(
        state = state,
        // Swiping is the only other way to skip, and TalkBack can't swipe a row.
        modifier = Modifier.semantics { customActions = listOf(CustomAccessibilityAction(skipLabel) { onSkip(task); true }) },
        backgroundContent = {
            val dir = state.dismissDirection
            val color by animateColorAsState(
                when (dir) {
                    SwipeToDismissBoxValue.StartToEnd -> Tokens.Selected
                    SwipeToDismissBoxValue.EndToStart -> Tokens.Danger
                    else -> Color.Transparent
                },
                label = "swipe",
            )
            Box(
                Modifier.fillMaxSize().background(color).padding(horizontal = 18.dp),
                contentAlignment = if (dir == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart,
            ) {
                if (dir == SwipeToDismissBoxValue.StartToEnd) Icon(Cupertino.Checkmark, null, tint = Tokens.OnSelected)
                if (dir == SwipeToDismissBoxValue.EndToStart) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Cupertino.CalendarBadgeMinus, null, tint = Tokens.OnDanger)
                        Text(stringResource(R.string.task_skip_today), color = Tokens.OnDanger, modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }
        },
        onDismiss = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> onDone(task)
                SwipeToDismissBoxValue.EndToStart -> onSkip(task)
                else -> Unit
            }
            scope.launch { state.snapTo(SwipeToDismissBoxValue.Settled) }
        },
    ) { content() }
}

/** A task inside its prayer's card: tick box, title, then "16:07 · 20 min · ● Educational". */
@Composable
private fun TaskRow(task: PlannedTask, ui: TodayUi, onToggle: () -> Unit, onOpen: () -> Unit) {
    val boxShape = RoundedCornerShape(6.dp)
    Row(
        Modifier.fillMaxWidth().background(Tokens.Card).clickable(onClick = onOpen).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Lined up under the prayer's 28 dp circle.
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(22.dp).clip(boxShape)
                    .background(if (task.isDone) Tokens.CheckboxChecked else Color.Transparent)
                    .border(1.5.dp, if (task.isDone) Tokens.CheckboxChecked else Tokens.TextSecondary, boxShape)
                    .toggleable(value = task.isDone, role = Role.Checkbox, onValueChange = { onToggle() })
                    .semantics { contentDescription = task.activity.title },
                contentAlignment = Alignment.Center,
            ) { if (task.isDone) Icon(Cupertino.Checkmark, null, tint = Tokens.OnSelected, modifier = Modifier.size(16.dp)) }
        }
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(task.activity.title, style = Type.TaskTitle.copy(fontSize = 16.sp, color = if (task.isDone) Tokens.TextSecondary else Tokens.Ink))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                // No start time without a prayer schedule: just "15 min · ● Spiritual".
                val start = task.start?.let { clock(it, ui.state.zone) }
                val meta = Type.Secondary.copy(fontSize = 13.5.sp, fontFeatureSettings = "tnum")
                Text(listOfNotNull(start, durationText(task.activity.durationMin)).joinToString(" · ") + " · ", style = meta)
                CategoryDot(task.activity.category, size = 7.dp)
                Text(categoryName(task.activity.category), style = meta, modifier = Modifier.padding(start = 5.dp))
            }
        }
    }
}

/** "Choose a day" in a bottom sheet; picking a day (or "Today") slides it away first. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CalendarPopup(selected: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = Tokens.Card) {
        CalendarSheetContent(selected, today) { day -> scope.launch { sheetState.hide() }.invokeOnCompletion { onPick(day) } }
    }
}

/** A month of days, the user's week start first: the shown day filled, today in bold, "Today" at the bottom. */
@Composable
fun CalendarSheetContent(selected: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit) {
    var month by rememberSaveable { mutableStateOf(selected.withDayOfMonth(1).toEpochDay()) }
    val first = LocalDate.ofEpochDay(month)
    val months = stringArrayResource(R.array.months)
    val dayNames = stringArrayResource(R.array.weekdays_min)
    val center = androidx.compose.ui.text.style.TextAlign.Center
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
        Text(stringResource(R.string.today_choose_day), style = Type.CardTitle.copy(fontWeight = FontWeight.SemiBold))
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            MonthArrow(Cupertino.ChevronBack, stringResource(R.string.cd_previous_month)) { month = first.minusMonths(1).toEpochDay() }
            Text(
                "${months[first.monthValue - 1]} ${first.year}",
                style = Type.BodyStrong.copy(fontWeight = FontWeight.SemiBold),
                textAlign = center, modifier = Modifier.weight(1f),
            )
            MonthArrow(Cupertino.ChevronForward, stringResource(R.string.cd_next_month)) { month = first.plusMonths(1).toEpochDay() }
        }
        val weekStart = uz.sakina.ui.LocalWeekStart.current
        val order = uz.sakina.planner.weekOrder(weekStart)
        Row(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
            order.forEach { Text(dayNames[it - 1], style = Type.Secondary.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), textAlign = center) }
        }
        val lead = uz.sakina.planner.calendarLead(first, weekStart)
        val cells = List(lead) { null } + (1..first.lengthOfMonth()).map { first.withDayOfMonth(it) }
        // Always six rows, so the sheet keeps its height from month to month.
        val weeks = cells.chunked(7).let { it + List(6 - it.size) { emptyList() } }
        weeks.forEach { week ->
            Row {
                for (i in 0 until 7) {
                    val d = week.getOrNull(i)
                    Box(Modifier.weight(1f).height(52.dp), contentAlignment = Alignment.Center) {
                        if (d != null) {
                            val isSel = d == selected
                            Box(
                                Modifier.size(44.dp).clip(CircleShape).background(if (isSel) Tokens.Selected else Color.Transparent)
                                    .clickable { onPick(d) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "${d.dayOfMonth}",
                                    style = Type.Body.copy(
                                        color = if (isSel) Tokens.OnSelected else Tokens.Ink,
                                        fontWeight = if (isSel || d == today) FontWeight.Bold else null,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
            Box(
                Modifier.heightIn(min = 48.dp).clip(CircleShape).border(1.dp, Tokens.Label, CircleShape)
                    .clickable(role = Role.Button) { onPick(today) }.padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.today_back_to_today), style = Type.Body.copy(fontWeight = FontWeight.SemiBold)) }
        }
    }
}

@Composable
private fun MonthArrow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = Tokens.Ink, modifier = Modifier.size(20.dp)) }
}
