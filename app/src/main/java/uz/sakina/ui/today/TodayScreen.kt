package uz.sakina.ui.today

import androidx.compose.ui.graphics.graphicsLayer
import uz.sakina.ui.components.AppSnackbarHost
import uz.sakina.ui.icons.Cupertino
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import uz.sakina.R
import uz.sakina.planner.Anchor
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.PlannedTask
import uz.sakina.planner.PrayerBlock
import uz.sakina.prayer.Prayer
import uz.sakina.ui.categoryName
import uz.sakina.ui.clock
import uz.sakina.ui.components.Badge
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
    val onReorder: (List<Long>) -> Unit = {},
    val onSelectDate: (LocalDate?) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    val onUndoDelete: () -> Unit = {},
    val onDismissUndo: () -> Unit = {},
)

@Composable
fun TodayScreen(
    onAdd: (Prayer?, LocalDate?) -> Unit,
    onOpenTask: (PlannedTask) -> Unit,
    onOpenSettings: () -> Unit,
    vm: TodayViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val pendingUndo by vm.pendingUndo.collectAsStateWithLifecycle()
    val current = ui ?: return
    TodayContent(
        current,
        deletedTitle = pendingUndo?.activity?.title,
        actions = TodayActions(
            onAdd = { onAdd(it, if (current.isToday) null else current.day) },
            onOpenTask = onOpenTask,
            onTogglePrayer = vm::togglePrayer,
            onToggleDone = { vm.setDone(it, !it.isDone) },
            onSkip = vm::skip,
            onRestoreStatus = vm::setStatus,
            onReorder = vm::reorder,
            onSelectDate = vm::selectDate,
            onOpenSettings = onOpenSettings,
            onUndoDelete = vm::undoDelete,
            onDismissUndo = vm::dismissUndo,
        ),
    )
}

@Composable
fun TodayContent(ui: TodayUi, actions: TodayActions, deletedTitle: String? = null) {
    val haptics = LocalHapticFeedback.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCalendar by remember { mutableStateOf(false) }
    val expandedDone = remember { mutableStateMapOf<Prayer, Boolean>() }
    val localOrder = remember { mutableStateMapOf<Prayer, List<Long>>() }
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

    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val a = from.key as? String ?: return@rememberReorderableLazyListState
        val b = to.key as? String ?: return@rememberReorderableLazyListState
        val (pa, ida) = parseTaskKey(a) ?: return@rememberReorderableLazyListState
        val (pb, idb) = parseTaskKey(b) ?: return@rememberReorderableLazyListState
        if (pa != pb) return@rememberReorderableLazyListState
        val block = ui.plan.blocks.single { it.prayer == pa }
        val ids = localOrder[pa] ?: block.tasks.filter { it.activity.anchor is Anchor.AfterPrayer }.map { it.activity.id }
        if (ida !in ids || idb !in ids) return@rememberReorderableLazyListState
        localOrder[pa] = ids.toMutableList().apply { add(indexOf(idb), removeAt(indexOf(ida))) }
        haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
    }

    LaunchedEffect(ui.plan) { settledReorders(localOrder.toMap(), ui.plan).forEach { localOrder.remove(it) } }
    LaunchedEffect(ui.day) { localOrder.clear() }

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
                state = listState,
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
                item(key = "dial") { DialCard(ui, actions) }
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
                if (totalTasks == 0) {
                    item(key = "empty") {
                        Text(
                            stringResource(if (ui.day < ui.state.today) R.string.today_empty_past else R.string.today_empty),
                            style = Type.Secondary,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                        )
                    }
                }

                val hasSchedule = ui.state.schedule(ui.day) != null
                if (hasSchedule && ui.plan.looseTasks.isNotEmpty()) {
                    item(key = "night-label") { Text(stringResource(R.string.today_night_group), style = Type.Label, modifier = Modifier.padding(top = 4.dp, start = 4.dp)) }
                    for (task in ui.plan.looseTasks) {
                        item(key = "night-${task.activity.id}") {
                            TaskCard(task, ui, handle = null, onToggle = { actions.onToggleDone(task) }, onOpen = { actions.onOpenTask(task) })
                        }
                    }
                }

                for ((index, block) in ui.plan.blocks.withIndex()) {
                    val nextTime = ui.plan.blocks.getOrNull(index + 1)?.time ?: ui.state.schedule(ui.day)?.end
                    val isPast = ui.isToday && nextTime != null && nextTime <= ui.state.now
                    val isNow = ui.isToday && ui.state.currentPeriod == block.prayer
                    blockItems(
                        block = block,
                        ui = ui,
                        isNow = isNow,
                        isPast = isPast,
                        expanded = expandedDone[block.prayer] == true,
                        onToggleExpanded = { expandedDone[block.prayer] = expandedDone[block.prayer] != true },
                        order = localOrder[block.prayer],
                        reorderState = reorderState,
                        actions = actions,
                        // Keep the dragged order on screen until the database emits it (see settledReorders).
                        onDragStopped = { localOrder[block.prayer]?.let(actions.onReorder) },
                        onDone = { task ->
                            haptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                            if (!task.isDone) announce(doneText, task, task.status)
                            actions.onToggleDone(task)
                        },
                        onSkip = { task ->
                            haptics.performHapticFeedback(HapticFeedbackType.ToggleOff)
                            actions.onSkip(task)
                            announce(skippedText, task, task.status)
                        },
                    )
                }

                if (!hasSchedule && ui.plan.looseTasks.isNotEmpty()) {
                    item(key = "loose-label") { Text(stringResource(R.string.unscheduled), style = Type.Label, modifier = Modifier.padding(top = 8.dp, start = 4.dp)) }
                    for (task in ui.plan.looseTasks) {
                        item(key = "loose-${task.activity.id}") {
                            TaskCard(task, ui, handle = null, onToggle = { actions.onToggleDone(task) }, onOpen = { actions.onOpenTask(task) })
                        }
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

private fun taskKey(p: Prayer, id: Long) = "task-${p.name}-$id"

private fun parseTaskKey(key: String): Pair<Prayer, Long>? {
    val parts = key.split('-')
    if (parts.size != 3 || parts[0] != "task") return null
    return runCatching { Prayer.valueOf(parts[1]) to parts[2].toLong() }.getOrNull()
}

@Composable
private fun DialCard(ui: TodayUi, actions: TodayActions) {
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
    MCard(padding = 8.dp) {
        when (val c = dialCenter(ui.isToday, ui.state.next, schedule, ui.state.now)) {
            is DialCenter.Countdown -> PrayerDial(
                schedule = schedule,
                now = ui.state.now,
                nextLabel = stringResource(R.string.today_next, prayerName(c.prayer).uppercase()),
                countdown = stringResource(R.string.today_countdown, c.minutes / 60, c.minutes % 60),
                atLabel = stringResource(R.string.today_at, clock(c.at, zone)),
            )
            // Another day: its Fajr in the middle and its Maghrib below, no countdown.
            is DialCenter.Times -> PrayerDial(
                schedule = schedule,
                now = null,
                nextLabel = prayerName(Prayer.FAJR).uppercase(),
                countdown = clock(c.fajr, zone),
                atLabel = "${prayerName(Prayer.MAGHRIB).uppercase()} ${clock(c.maghrib, zone)}",
            )
        }
    }
}

private fun LazyListScope.blockItems(
    block: PrayerBlock,
    ui: TodayUi,
    isNow: Boolean,
    isPast: Boolean,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    order: List<Long>?,
    reorderState: sh.calvin.reorderable.ReorderableLazyListState,
    actions: TodayActions,
    onDragStopped: () -> Unit,
    onDone: (PlannedTask) -> Unit,
    onSkip: (PlannedTask) -> Unit,
) {
    item(key = "prayer-${block.prayer}") {
        PrayerRow(block, ui, prayed = block.prayer in ui.prayed, isNow = isNow, onToggle = { actions.onTogglePrayer(block.prayer) })
    }

    val anchoredIds = order ?: block.tasks.filter { it.activity.anchor is Anchor.AfterPrayer }.map { it.activity.id }
    val ordered = if (order == null) block.tasks else {
        val byId = block.tasks.associateBy { it.activity.id }
        order.mapNotNull { byId[it] } + block.tasks.filter { it.activity.id !in order }
    }
    val doneCount = ordered.count { it.isDone }
    val collapse = isPast && doneCount > 0 && !expanded
    val visible = if (collapse) ordered.filterNot { it.isDone } else ordered

    for (task in visible) {
        val key = taskKey(block.prayer, task.activity.id)
        item(key = key) {
            ReorderableItem(reorderState, key = key) { dragging ->
                val draggable = task.activity.anchor is Anchor.AfterPrayer && task.activity.id in anchoredIds
                SwipeTask(task, onDone = onDone, onSkip = onSkip) {
                    TaskCard(
                        task, ui,
                        dragging = dragging,
                        handle = if (draggable) Modifier.draggableHandle(onDragStopped = { onDragStopped() }) else null,
                        onToggle = { onDone(task) },
                        onOpen = { actions.onOpenTask(task) },
                    )
                }
            }
        }
    }

    if (isPast && doneCount > 0) {
        item(key = "done-toggle-${block.prayer}") {
            // A chevron shows it opens and closes: down while the done tasks are hidden, up while they're shown.
            val turn by androidx.compose.animation.core.animateFloatAsState(if (expanded) 180f else 0f, label = "doneChevron")
            Row(
                Modifier.padding(start = 20.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onToggleExpanded)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(if (expanded) R.string.today_hide_done else R.string.today_show_done, doneCount),
                    style = Type.Secondary.copy(fontSize = 13.sp),
                )
                Icon(
                    Cupertino.ChevronDown, null, tint = Tokens.TextSecondary,
                    modifier = Modifier.padding(start = 4.dp).size(13.dp).graphicsLayer { rotationZ = turn },
                )
            }
        }
    }

    if (ui.state.schedule(ui.day) != null) {
        item(key = "add-${block.prayer}") {
            AddAfterRow(prayerName(block.prayer)) { actions.onAdd(block.prayer) }
        }
    }
}

@Composable
private fun PrayerRow(block: PrayerBlock, ui: TodayUi, prayed: Boolean, isNow: Boolean, onToggle: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(20.dp)) { Box(Modifier.size(6.dp).clip(CircleShape).background(Tokens.Ink)) }
        MCard(Modifier.weight(1f), padding = 14.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CheckCircle(
                    checked = prayed,
                    label = prayerName(block.prayer),
                    onClick = {
                        haptics.performHapticFeedback(if (prayed) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                        onToggle()
                    },
                )
                Text(prayerName(block.prayer), style = Type.BodyStrong.copy(fontSize = 19.sp), modifier = Modifier.padding(start = 12.dp).weight(1f))
                if (block.time != null) Text(clock(block.time!!, ui.state.zone), style = Type.MonoStrong.copy(fontSize = 17.sp))
                if (isNow) Badge(stringResource(R.string.today_now_badge), Tokens.Now, Tokens.OnNow, Modifier.padding(start = 10.dp))
            }
        }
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
        modifier = Modifier.padding(start = 20.dp)
            .semantics { customActions = listOf(CustomAccessibilityAction(skipLabel) { onSkip(task); true }) },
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
                Modifier.fillMaxSize().clip(RoundedCornerShape(10.dp)).background(color).padding(horizontal = 18.dp),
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

@Composable
private fun TaskCard(
    task: PlannedTask,
    ui: TodayUi,
    dragging: Boolean = false,
    handle: Modifier?,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
) {
    val shape = RoundedCornerShape(10.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Tokens.Card)
            .border(1.dp, if (dragging) Tokens.Selected else Tokens.Border, shape)
            .clickable(onClick = onOpen)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) {
            if (handle != null) Icon(Cupertino.DragDots, null, tint = Tokens.Label, modifier = handle)
            else Icon(Cupertino.Clock, null, tint = Tokens.Label, modifier = Modifier.size(16.dp))
        }
        Box(
            Modifier.padding(start = 6.dp).size(22.dp).clip(RoundedCornerShape(5.dp))
                .background(if (task.isDone) Tokens.CheckboxChecked else Color.Transparent)
                .border(1.5.dp, if (task.isDone) Tokens.CheckboxChecked else Tokens.TextSecondary, RoundedCornerShape(5.dp))
                .toggleable(value = task.isDone, role = Role.Checkbox, onValueChange = { onToggle() })
                .semantics { contentDescription = task.activity.title },
            contentAlignment = Alignment.Center,
        ) { if (task.isDone) Icon(Cupertino.Checkmark, null, tint = Tokens.OnSelected, modifier = Modifier.size(16.dp)) }
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(
                task.activity.title,
                style = Type.TaskTitle.copy(
                    color = if (task.isDone) Tokens.TextSecondary else Tokens.Ink,
                    textDecoration = if (task.isDone) TextDecoration.LineThrough else null,
                ),
            )
            val start = task.start?.let { clock(it, ui.state.zone) } ?: "--:--"
            Text(stringResource(R.string.task_meta, start, task.activity.durationMin, categoryName(task.activity.category)), style = Type.Mono)
        }
    }
}

@Composable
private fun AddAfterRow(prayer: String, onClick: () -> Unit) {
    val dashes = Tokens.PillBorder
    Box(
        Modifier.padding(start = 20.dp).fillMaxWidth().height(40.dp)
            .drawBehind {
                drawRoundRect(
                    color = dashes,
                    cornerRadius = CornerRadius(10.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))),
                )
            }
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(stringResource(R.string.today_add_after, prayer), style = Type.Secondary.copy(fontSize = 14.sp))
    }
}

@Composable
fun CalendarPopup(selected: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    var month by rememberSaveable { mutableStateOf(selected.withDayOfMonth(1).toEpochDay()) }
    val first = LocalDate.ofEpochDay(month)
    val months = stringArrayResource(R.array.months)
    val dayNames = stringArrayResource(R.array.weekdays_min)
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(20.dp)).background(Tokens.Card).padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", style = Type.Big.copy(fontSize = 28.sp), modifier = Modifier.clickable { month = first.minusMonths(1).toEpochDay() }.padding(horizontal = 12.dp))
                Text("${months[first.monthValue - 1]} ${first.year}", style = Type.CardTitle, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text("›", style = Type.Big.copy(fontSize = 28.sp), modifier = Modifier.clickable { month = first.plusMonths(1).toEpochDay() }.padding(horizontal = 12.dp))
            }
            Spacer(Modifier.height(12.dp))
            val weekStart = uz.sakina.ui.LocalWeekStart.current
            val order = uz.sakina.planner.weekOrder(weekStart)
            Row { order.forEach { Text(dayNames[it - 1], style = Type.Secondary, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center) } }
            val lead = uz.sakina.planner.calendarLead(first, weekStart)
            val cells = List(lead) { null } + (1..first.lengthOfMonth()).map { first.withDayOfMonth(it) }
            cells.chunked(7).forEach { week ->
                Row(Modifier.padding(top = 6.dp)) {
                    for (i in 0 until 7) {
                        val d = week.getOrNull(i)
                        Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                            if (d != null) {
                                val isSel = d == selected
                                Box(
                                    Modifier.size(40.dp).clip(CircleShape).background(if (isSel) Tokens.Selected else Color.Transparent)
                                        .clickable { onPick(d) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        "${d.dayOfMonth}",
                                        style = Type.Body.copy(
                                            color = if (isSel) Tokens.OnSelected else Tokens.Ink,
                                            fontWeight = if (d == today) androidx.compose.ui.text.font.FontWeight.Bold else null,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            androidx.compose.material3.HorizontalDivider(Modifier.padding(top = 12.dp), color = Tokens.Hairline)
            Text(
                stringResource(R.string.today_back_to_today),
                style = Type.Body,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth().clickable { onPick(today) }.padding(top = 14.dp, bottom = 4.dp),
            )
        }
    }
}
