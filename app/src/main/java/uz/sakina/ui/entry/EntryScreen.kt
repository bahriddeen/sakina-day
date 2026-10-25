package uz.sakina.ui.entry

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate
import kotlinx.coroutines.launch
import uz.sakina.R
import uz.sakina.planner.Category
import uz.sakina.planner.HabitKind
import uz.sakina.planner.IntervalUnit
import uz.sakina.prayer.Prayer
import uz.sakina.ui.categoryName
import uz.sakina.ui.clock
import uz.sakina.ui.components.mindfulSwitchColors
import uz.sakina.ui.durationText
import uz.sakina.ui.habits.STREAK_GOALS
import uz.sakina.ui.icons.Cupertino
import uz.sakina.ui.icons.HabitPalette
import uz.sakina.ui.icons.IconTile
import uz.sakina.ui.prayerName
import uz.sakina.ui.theme.Tokens
import uz.sakina.ui.theme.Type
import uz.sakina.ui.theme.color
import uz.sakina.ui.today.CalendarPopup

@Composable
fun EntryScreen(
    activityId: Long,
    date: String?,
    prefillText: String?,
    onClose: () -> Unit,
    asHabit: Boolean = false,
    onDeleted: () -> Unit = onClose,
    vm: EntryViewModel = hiltViewModel(),
) {
    LaunchedEffect(activityId, date, prefillText, asHabit) { vm.load(activityId, date, prefillText, asHabit) }
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    EntryContent(
        state = state,
        onChange = vm::update,
        onSave = { s -> scope.launch { if (vm.save(s)) onClose() } },
        onDelete = { scope.launch { vm.delete(); onDeleted() } },
        onStop = { scope.launch { vm.stop(); onClose() } },
        onCancel = onClose,
    )
}

/** Lengths the − / + buttons step through; a length typed elsewhere (Quick add) steps to its nearest neighbour. */
private val LENGTHS = listOf(5, 10, 15, 20, 25, 30, 40, 45, 60, 75, 90, 105, 120, 150, 180, 240, 300, 360, 480)

/**
 * The one editor for tasks and habits: name; when (after a prayer, or a set time) and how long; how it repeats, with
 * when it next happens; its area; and, for a repeating task, "Track as a habit" with the habit's kind, look and goal.
 * Editing a repeating task asks whether a change is for that day only, unless only the habit's look changed.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EntryContent(
    state: EntryState,
    onChange: ((EntryState) -> EntryState) -> Unit,
    onSave: (EditScope) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
    onStop: () -> Unit = {},
) {
    var askScope by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var pickLook by remember { mutableStateOf(false) }
    val editing = state.editing != null
    val repeating = state.repeat != RepeatKind.ONCE

    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        EditorHeader(
            title = stringResource(
                when {
                    state.asHabit && editing -> R.string.habit_edit_title
                    state.asHabit -> R.string.habit_new_title
                    editing -> R.string.entry_edit_title
                    else -> R.string.entry_new_title
                },
            ),
            canSave = state.canSave,
            onClose = onCancel,
            onSave = { if (state.scheduleChanges().isNotEmpty() && state.isRepeatingEdit) askScope = true else onSave(EditScope.ALL_FUTURE) },
        )
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding()
                .padding(horizontal = 16.dp).padding(top = 8.dp, bottom = 24.dp),
        ) {
            Label(stringResource(R.string.habit_name))
            NameField(state.title) { t -> onChange { it.copy(title = t.take(80)) } }

            if (!state.isQuit) {
                Label(stringResource(R.string.entry_when))
                EditorCard {
                    FlowRow(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (p in Prayer.DAY_ORDER) {
                            Chip(prayerName(p), selected = state.anchor == AnchorKind.PRAYER && state.prayer == p) { onChange { it.copy(anchor = AnchorKind.PRAYER, prayer = p) } }
                        }
                        Chip(stringResource(R.string.entry_fixed), selected = state.anchor == AnchorKind.FIXED, icon = Cupertino.Clock) { onChange { it.copy(anchor = AnchorKind.FIXED) } }
                    }
                    if (state.anchor == AnchorKind.FIXED) {
                        HorizontalDivider(color = Tokens.Hairline)
                        ValueRow(stringResource(R.string.entry_start_time), clock(state.fixedMinute)) { pickTime = true }
                    }
                    HorizontalDivider(color = Tokens.Hairline)
                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.habit_duration), style = Type.Body, modifier = Modifier.weight(1f))
                        val minutes = state.durationMin ?: 30
                        Stepper(
                            value = durationText(minutes),
                            onLess = LENGTHS.lastOrNull { it < minutes }?.let { v -> { onChange { it.copy(duration = v.toString()) } } },
                            onMore = LENGTHS.firstOrNull { it > minutes }?.let { v -> { onChange { it.copy(duration = v.toString()) } } },
                        )
                    }
                }

                Label(stringResource(R.string.entry_repeat))
                EditorCard {
                    FlowRow(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val kinds = listOf(
                            RepeatKind.ONCE to R.string.entry_once, RepeatKind.DAILY to R.string.entry_daily,
                            RepeatKind.WEEKDAYS to R.string.entry_weekdays, RepeatKind.WEEKLY to R.string.entry_weekly,
                            RepeatKind.MONTHLY to R.string.entry_monthly, RepeatKind.CUSTOM to R.string.entry_custom,
                        )
                        for ((k, label) in kinds) Chip(stringResource(label), selected = state.repeat == k) { onChange { it.copy(repeat = k) } }
                    }
                    when (state.repeat) {
                        RepeatKind.ONCE -> {
                            HorizontalDivider(color = Tokens.Hairline)
                            ValueRow(stringResource(R.string.entry_date), dayLabel(state.date)) { pickDate = true }
                        }
                        RepeatKind.WEEKLY -> WeekdayToggles(state.weeklyDays) { d -> onChange { s -> s.copy(weeklyDays = if (d in s.weeklyDays) s.weeklyDays - d else s.weeklyDays + d) } }
                        RepeatKind.MONTHLY -> FlowRow(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip(stringResource(R.string.entry_monthly_same), state.monthly == MonthlyMode.SAME_DAY) { onChange { it.copy(monthly = MonthlyMode.SAME_DAY) } }
                            Chip(
                                if (state.monthlyWeekday == 5) stringResource(R.string.entry_monthly_first_friday)
                                else stringResource(R.string.entry_monthly_first_weekday, stringArrayResource(R.array.weekdays_short)[state.monthlyWeekday - 1]),
                                state.monthly == MonthlyMode.FIRST_FRIDAY,
                            ) { onChange { it.copy(monthly = MonthlyMode.FIRST_FRIDAY) } }
                            Chip(stringResource(R.string.entry_monthly_last), state.monthly == MonthlyMode.LAST_DAY) { onChange { it.copy(monthly = MonthlyMode.LAST_DAY) } }
                        }
                        RepeatKind.CUSTOM -> Row(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.entry_every), style = Type.Body, modifier = Modifier.padding(end = 10.dp))
                            val n = state.customN.toIntOrNull() ?: 2
                            Stepper(
                                value = "$n",
                                onLess = if (n > 1) ({ onChange { it.copy(customN = (n - 1).toString()) } }) else null,
                                onMore = if (n < 365) ({ onChange { it.copy(customN = (n + 1).toString()) } }) else null,
                            )
                            Spacer(Modifier.width(10.dp))
                            Chip(stringResource(R.string.entry_days), state.customUnit == IntervalUnit.DAYS) { onChange { it.copy(customUnit = IntervalUnit.DAYS) } }
                            Spacer(Modifier.width(8.dp))
                            Chip(stringResource(R.string.entry_weeks), state.customUnit == IntervalUnit.WEEKS) { onChange { it.copy(customUnit = IntervalUnit.WEEKS) } }
                        }
                        else -> Unit
                    }
                    HorizontalDivider(color = Tokens.Hairline)
                    NextLine(state)
                }
            }

            Label(stringResource(R.string.entry_area))
            EditorCard {
                FlowRow(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (c in Category.entries) AreaChip(c, selected = state.area == c) { onChange { it.copy(category = c) } }
                }
            }

            Spacer(Modifier.height(18.dp))
            HabitCard(state, repeating, onChange, onPickLook = { pickLook = true })

            if (editing) {
                Spacer(Modifier.height(18.dp))
                EditorCard {
                    if (state.canStop) {
                        ActionRow(Cupertino.PauseCircle, stringResource(R.string.entry_stop), stringResource(R.string.entry_stop_sub), Tokens.Ink, onStop)
                        HorizontalDivider(color = Tokens.Hairline)
                    }
                    ActionRow(Cupertino.Trash, stringResource(if (state.asHabit) R.string.entry_delete_habit else R.string.entry_delete), null, Tokens.Danger, onDelete)
                }
            }
        }
    }

    if (askScope) {
        ScopeDialog(
            state = state,
            onThisDay = { askScope = false; onSave(EditScope.THIS_DAY) },
            onFuture = { askScope = false; onSave(EditScope.ALL_FUTURE) },
            onKeepEditing = { askScope = false },
        )
    }
    if (pickTime) {
        val t = rememberTimePickerState(state.fixedMinute / 60, state.fixedMinute % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            text = { TimePicker(t) },
            confirmButton = { TextButton(onClick = { pickTime = false; onChange { it.copy(fixedMinute = t.hour * 60 + t.minute) } }) { Text(stringResource(R.string.done), color = Tokens.Ink) } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.cancel), color = Tokens.Ink) } },
            containerColor = Tokens.Card,
        )
    }
    if (pickDate) {
        CalendarPopup(selected = state.date, today = state.today, onPick = { d -> pickDate = false; onChange { it.copy(date = d) } }, onDismiss = { pickDate = false })
    }
    if (pickLook) {
        IconColourSheet(
            title = state.title,
            iconKey = state.iconKey,
            colorKey = state.colorKey,
            category = state.area,
            onDone = { icon, colour -> pickLook = false; onChange { it.copy(iconKey = icon, colorKey = colour) } },
            onDismiss = { pickLook = false },
        )
    }
}

@Composable
private fun EditorHeader(title: String, canSave: Boolean, onClose: () -> Unit, onSave: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Tokens.Card).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClose),
                contentAlignment = Alignment.Center,
            ) { Icon(Cupertino.Xmark, stringResource(R.string.cancel), tint = Tokens.Ink, modifier = Modifier.size(20.dp)) }
            Text(title, style = Type.ScreenTitle.copy(fontSize = 22.sp), modifier = Modifier.weight(1f).semantics { heading() })
            Box(
                Modifier.heightIn(min = 44.dp).clip(CircleShape).background(if (canSave) Tokens.Selected else Tokens.Disabled)
                    .clickable(enabled = canSave, role = Role.Button, onClick = onSave).padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.save), style = Type.Body.copy(fontWeight = FontWeight.SemiBold, color = if (canSave) Tokens.OnSelected else Tokens.Card))
            }
        }
        HorizontalDivider(color = Tokens.Hairline)
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = Type.Secondary.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(start = 4.dp, top = 18.dp, bottom = 8.dp))
}

@Composable
private fun EditorCard(content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(Tokens.Card).border(1.dp, Tokens.Border, shape).animateContentSize(), content = content)
}

@Composable
private fun NameField(value: String, onValue: (String) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    BasicTextField(
        value = value,
        onValueChange = onValue,
        singleLine = true,
        textStyle = Type.Body.copy(fontSize = 18.sp),
        cursorBrush = SolidColor(Tokens.Ink),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().clip(shape).background(Tokens.Card).border(1.dp, Tokens.Border, shape).padding(horizontal = 16.dp, vertical = 16.dp)) {
                if (value.isEmpty()) Text(stringResource(R.string.habit_name_hint), style = Type.Body.copy(fontSize = 18.sp, color = Tokens.Label))
                inner()
            }
        },
    )
}

/** A choice in a row of choices: filled when picked, outlined otherwise. */
@Composable
private fun Chip(text: String, selected: Boolean, icon: ImageVector? = null, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 44.dp).clip(CircleShape)
            .background(if (selected) Tokens.Selected else Tokens.Card)
            .border(1.dp, if (selected) Tokens.Selected else Tokens.PillBorder, CircleShape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val ink = if (selected) Tokens.OnSelected else Tokens.Ink
        if (icon != null) Icon(icon, null, tint = ink, modifier = Modifier.padding(end = 6.dp).size(16.dp))
        Text(text, style = Type.Body.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = ink), maxLines = 1, softWrap = false)
    }
}

/** An area: its dot, then its name; picked, the dot gets a ring so it still reads on the filled chip. */
@Composable
private fun AreaChip(c: Category, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 44.dp).clip(CircleShape)
            .background(if (selected) Tokens.Selected else Tokens.Card)
            .border(1.dp, if (selected) Tokens.Selected else Tokens.PillBorder, CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(11.dp).clip(CircleShape).background(c.color)
                .then(if (selected) Modifier.border(2.dp, Tokens.OnSelected, CircleShape) else Modifier),
        )
        Text(
            categoryName(c),
            style = Type.Body.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Tokens.OnSelected else Tokens.Ink),
            modifier = Modifier.padding(start = 7.dp),
        )
    }
}

/** "Starts at    08:00 ›": a value that opens a picker. */
@Composable
private fun ValueRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = Type.Body, modifier = Modifier.weight(1f))
        Text(value, style = Type.Body.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
        Icon(Cupertino.ChevronForward, null, tint = Tokens.TextSecondary, modifier = Modifier.padding(start = 8.dp).size(16.dp))
    }
}

/** ( − )  20 min  ( + ); a button that can't go further is greyed out. */
@Composable
private fun Stepper(value: String, onLess: (() -> Unit)?, onMore: (() -> Unit)?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton(Cupertino.Minus, stringResource(R.string.cd_less), onLess)
        Text(
            value,
            style = Type.Body.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.width(72.dp),
        )
        StepButton(Cupertino.Plus, stringResource(R.string.cd_more), onMore)
    }
}

@Composable
private fun StepButton(icon: ImageVector, label: String, onClick: (() -> Unit)?) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).border(1.dp, Tokens.PillBorder, CircleShape)
            .clickable(enabled = onClick != null, role = Role.Button) { onClick?.invoke() }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = if (onClick != null) Tokens.Ink else Tokens.Disabled, modifier = Modifier.size(18.dp)) }
}

/** The week's days, in the user's order, as square toggles. */
@Composable
private fun WeekdayToggles(selected: Set<Int>, onToggle: (Int) -> Unit) {
    val names = stringArrayResource(R.array.weekdays_min)
    Row(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (d in uz.sakina.planner.weekOrder(uz.sakina.ui.LocalWeekStart.current)) {
            val on = d in selected
            val shape = RoundedCornerShape(10.dp)
            Box(
                Modifier.weight(1f).height(48.dp).clip(shape)
                    .background(if (on) Tokens.Selected else Tokens.Card)
                    .border(1.dp, if (on) Tokens.Selected else Tokens.PillBorder, shape)
                    .toggleable(value = on, role = Role.Checkbox) { onToggle(d) },
                contentAlignment = Alignment.Center,
            ) { Text(names[d - 1], style = Type.Body.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = if (on) Tokens.OnSelected else Tokens.Ink)) }
        }
    }
}

/** "→ Next: tomorrow after Fajr · 16 more this month". */
@Composable
private fun NextLine(state: EntryState) {
    val p = state.preview
    val next = p?.next
    val text = if (next == null) stringResource(R.string.entry_no_next) else {
        val day = when (next) {
            state.today -> stringResource(R.string.entry_day_today)
            state.today.plusDays(1) -> stringResource(R.string.entry_day_tomorrow)
            else -> dayLabel(next)
        }
        val whenText = if (state.anchor == AnchorKind.FIXED) stringResource(R.string.entry_when_at, day, clock(state.fixedMinute))
        else stringResource(R.string.entry_when_after, day, prayerName(state.prayer))
        val more = (p.thisMonth - 1).coerceAtLeast(0)
        if (more > 0 && state.repeat != RepeatKind.ONCE) stringResource(R.string.entry_next_more, whenText, more) else stringResource(R.string.entry_next, whenText)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.Top) {
        Icon(Cupertino.ArrowRight, null, tint = Tokens.TextSecondary, modifier = Modifier.padding(top = 2.dp).size(14.dp))
        Text(text, style = Type.Secondary.copy(fontSize = 13.5.sp), modifier = Modifier.padding(start = 8.dp))
    }
}

/**
 * "Track as a habit". Off for a one-time task (only a repeat can be a habit). On, it opens up the habit: do it or quit
 * it, its icon and colour, a streak goal and an optional note.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HabitCard(state: EntryState, repeating: Boolean, onChange: ((EntryState) -> EntryState) -> Unit, onPickLook: () -> Unit) {
    val on = state.tracked && repeating
    val lockedKind = state.editing?.trackHabit == true && state.editing.rule.isRepeating
    // An existing quit habit can't be untracked (see EntryState.keepsQuit).
    val canToggle = repeating && !state.keepsQuit
    EditorCard {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp)
                .toggleable(value = on, enabled = canToggle, role = Role.Switch) { onChange { it.copy(trackHabit = !it.trackHabit) } }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.entry_track_habit), style = Type.Body.copy(color = if (repeating) Tokens.Ink else Tokens.TextSecondary))
                Text(
                    stringResource(if (repeating) R.string.entry_track_habit_sub else R.string.entry_track_habit_once),
                    style = Type.Secondary.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 2.dp),
                )
            }
            Switch(checked = on, onCheckedChange = null, enabled = canToggle, colors = mindfulSwitchColors())
        }
        if (on) {
            HorizontalDivider(color = Tokens.Hairline)
            Column(Modifier.padding(14.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // A habit keeps its kind: its history means "done days" or "slips", and can't be read the other way.
                    Chip(stringResource(R.string.habit_type_build), state.kind == HabitKind.BUILD, enabled = !lockedKind) { onChange { it.copy(kind = HabitKind.BUILD) } }
                    Chip(stringResource(R.string.habit_type_quit), state.kind == HabitKind.QUIT, enabled = !lockedKind) { onChange { it.copy(kind = HabitKind.QUIT) } }
                }
                Text(
                    stringResource(if (state.kind == HabitKind.BUILD) R.string.habit_type_build_hint else R.string.habit_type_quit_hint),
                    style = Type.Secondary.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 8.dp),
                )
            }
            HorizontalDivider(color = Tokens.Hairline)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onPickLook).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.entry_icon_colour), style = Type.Body, modifier = Modifier.weight(1f))
                IconTile(state.iconKey, state.colorKey, state.area, size = 36.dp)
                Box(Modifier.padding(start = 10.dp).size(14.dp).clip(CircleShape).background(HabitPalette.color(state.colorKey)))
                Icon(Cupertino.ChevronForward, null, tint = Tokens.TextSecondary, modifier = Modifier.padding(start = 8.dp).size(16.dp))
            }
            HorizontalDivider(color = Tokens.Hairline)
            Column(Modifier.padding(14.dp)) {
                Text(stringResource(R.string.habit_streak_goal), style = Type.Secondary.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(bottom = 10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(stringResource(R.string.habit_goal_none), state.streakGoal == null) { onChange { it.copy(streakGoal = null) } }
                    for (g in STREAK_GOALS) Chip(stringResource(R.string.habit_goal_days, g), state.streakGoal == g) { onChange { it.copy(streakGoal = g) } }
                }
            }
            HorizontalDivider(color = Tokens.Hairline)
            Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 16.dp)) {
                if (state.description.isEmpty()) Text(stringResource(R.string.habit_description_hint), style = Type.Body.copy(color = Tokens.Label))
                BasicTextField(
                    state.description, { v -> onChange { it.copy(description = v.take(140)) } },
                    textStyle = Type.Body, cursorBrush = SolidColor(Tokens.Ink),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun ActionRow(icon: ImageVector, title: String, subtitle: String?, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        Column(Modifier.padding(start = 14.dp)) {
            Text(title, style = Type.Body.copy(color = color, fontWeight = if (subtitle == null) FontWeight.SemiBold else null))
            if (subtitle != null) Text(subtitle, style = Type.Secondary.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 2.dp))
        }
    }
}

/** "Change only this day?": what changed, then this day only, this and all future days, or keep editing. */
@Composable
private fun ScopeDialog(state: EntryState, onThisDay: () -> Unit, onFuture: () -> Unit, onKeepEditing: () -> Unit) {
    val names = state.scheduleChanges().map {
        stringResource(
            when (it) {
                ScheduleChange.NAME -> R.string.entry_change_name
                ScheduleChange.TIME -> R.string.entry_change_time
                ScheduleChange.LENGTH -> R.string.entry_change_length
                ScheduleChange.REPEAT -> R.string.entry_change_repeat
                ScheduleChange.AREA -> R.string.entry_change_area
            },
        )
    }
    Dialog(onDismissRequest = onKeepEditing) {
        Column(Modifier.clip(RoundedCornerShape(28.dp)).background(Tokens.Card).padding(start = 24.dp, end = 16.dp, top = 24.dp, bottom = 12.dp)) {
            Text(stringResource(R.string.entry_scope_title), style = Type.CardTitle.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.padding(end = 8.dp))
            Text(
                stringResource(R.string.entry_scope_body, state.editing?.title ?: state.title, names.joinToString(", ")),
                style = Type.Secondary.copy(fontSize = 15.sp), modifier = Modifier.padding(top = 10.dp, bottom = 12.dp, end = 8.dp),
            )
            DialogAction(stringResource(R.string.entry_scope_this_day, dayLabel(state.day)), strong = true, onThisDay)
            DialogAction(stringResource(R.string.entry_scope_future), strong = true, onFuture)
            DialogAction(stringResource(R.string.entry_keep_editing), strong = false, onKeepEditing)
        }
    }
}

@Composable
private fun DialogAction(text: String, strong: Boolean, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(
            text,
            style = Type.Body.copy(fontWeight = if (strong) FontWeight.SemiBold else null, color = if (strong) Tokens.Ink else Tokens.TextSecondary),
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 12.dp),
        )
    }
}

/** "Thu 15 Oct". */
@Composable
private fun dayLabel(d: LocalDate): String =
    "${stringArrayResource(R.array.weekdays_short)[d.dayOfWeek.value - 1]} ${d.dayOfMonth} ${stringArrayResource(R.array.months)[d.monthValue - 1].take(3)}"
