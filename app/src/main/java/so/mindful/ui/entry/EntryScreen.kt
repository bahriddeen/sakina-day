package so.mindful.ui.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.launch
import so.mindful.R
import so.mindful.planner.Category
import so.mindful.planner.IntervalUnit
import so.mindful.prayer.Prayer
import so.mindful.ui.categoryName
import so.mindful.ui.clock
import so.mindful.ui.components.CategoryDot
import so.mindful.ui.components.DangerButton
import so.mindful.ui.components.MCard
import so.mindful.ui.components.OutlineButton
import so.mindful.ui.components.Pill
import so.mindful.ui.components.PrimaryButton
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SectionLabel
import so.mindful.ui.prayerName
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

@Composable
fun EntryScreen(
    activityId: Long,
    date: String?,
    prefillText: String?,
    onClose: () -> Unit,
    vm: EntryViewModel = hiltViewModel(),
) {
    LaunchedEffect(activityId, date, prefillText) { vm.load(activityId, date, prefillText) }
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    EntryContent(
        state = state,
        onChange = vm::update,
        onSave = { s -> scope.launch { if (vm.save(s)) onClose() } },
        onDelete = { scope.launch { vm.delete(); onClose() } },
        onCancel = onClose,
    )
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EntryContent(
    state: EntryState,
    onChange: ((EntryState) -> EntryState) -> Unit,
    onSave: (EditScope) -> Unit,
    onDelete: () -> Unit,
    onCancel: () -> Unit,
) {
    var askScope by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var categoryOpen by remember { mutableStateOf(false) }
    val editing = state.editing != null

    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(
            title = stringResource(if (editing) R.string.entry_edit_title else R.string.entry_new_title),
            subtitle = stringResource(if (editing) R.string.entry_edit_subtitle else R.string.entry_new_subtitle),
        ) {
            OutlineButton(stringResource(R.string.cancel), onClick = onCancel)
            PrimaryButton(
                stringResource(R.string.save),
                enabled = state.canSave,
                onClick = { if (state.isRepeatingEdit) askScope = true else onSave(EditScope.ALL_FUTURE) },
            )
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            MCard {
                BasicTextField(
                    value = state.title,
                    onValueChange = { t -> onChange { it.copy(title = t) } },
                    textStyle = Type.Body.copy(fontSize = 24.sp),
                    cursorBrush = SolidColor(Tokens.Ink),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    decorationBox = { inner ->
                        Column {
                            Box {
                                if (state.title.isEmpty()) Text(stringResource(R.string.entry_title_placeholder), style = Type.Body.copy(fontSize = 24.sp, color = Tokens.Label))
                                inner()
                            }
                            HorizontalDivider(Modifier.padding(top = 10.dp), color = Tokens.PillBorder)
                        }
                    },
                )
            }

            MCard {
                CardTitle(stringResource(R.string.entry_when), stringResource(R.string.entry_when_sub))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (p in Prayer.DAY_ORDER) {
                        Pill(prayerName(p), selected = state.anchor == AnchorKind.PRAYER && state.prayer == p, onClick = { onChange { it.copy(anchor = AnchorKind.PRAYER, prayer = p) } })
                    }
                    Pill(stringResource(R.string.entry_fixed), selected = state.anchor == AnchorKind.FIXED, onClick = { onChange { it.copy(anchor = AnchorKind.FIXED) } })
                }
                if (state.anchor == AnchorKind.FIXED) {
                    SectionLabel(stringResource(R.string.entry_start_time), Modifier.padding(top = 14.dp, bottom = 6.dp))
                    Pill(clock(state.fixedMinute), selected = false, mono = true, onClick = { pickTime = true }, shape = RoundedCornerShape(8.dp))
                }
                SectionLabel(stringResource(R.string.entry_duration), Modifier.padding(top = 14.dp, bottom = 6.dp))
                NumberField(state.duration, { v -> onChange { it.copy(duration = v) } }, Modifier.width(120.dp))
            }

            MCard {
                CardTitle(stringResource(R.string.entry_repeat), stringResource(R.string.entry_repeat_sub))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val kinds = listOf(
                        RepeatKind.ONCE to R.string.entry_once, RepeatKind.DAILY to R.string.entry_daily,
                        RepeatKind.WEEKDAYS to R.string.entry_weekdays, RepeatKind.WEEKLY to R.string.entry_weekly,
                        RepeatKind.MONTHLY to R.string.entry_monthly, RepeatKind.CUSTOM to R.string.entry_custom,
                    )
                    for ((k, label) in kinds) Pill(stringResource(label), selected = state.repeat == k, onClick = { onChange { it.copy(repeat = k) } })
                }
                when (state.repeat) {
                    RepeatKind.ONCE -> {
                        SectionLabel(stringResource(R.string.entry_date), Modifier.padding(top = 14.dp, bottom = 6.dp))
                        Pill(state.date.toString(), selected = false, mono = true, onClick = { pickDate = true }, shape = RoundedCornerShape(8.dp))
                    }
                    RepeatKind.WEEKLY -> WeekdayPicker(state.weeklyDays) { d -> onChange { s -> s.copy(weeklyDays = if (d in s.weeklyDays) s.weeklyDays - d else s.weeklyDays + d) } }
                    RepeatKind.MONTHLY -> Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill(stringResource(R.string.entry_monthly_same), state.monthly == MonthlyMode.SAME_DAY, { onChange { it.copy(monthly = MonthlyMode.SAME_DAY) } })
                        Pill(if (state.monthlyWeekday == 5) stringResource(R.string.entry_monthly_first_friday) else "1st " + stringArrayResource(R.array.weekdays_short)[state.monthlyWeekday - 1], state.monthly == MonthlyMode.FIRST_FRIDAY, { onChange { it.copy(monthly = MonthlyMode.FIRST_FRIDAY) } })
                        Pill(stringResource(R.string.entry_monthly_last), state.monthly == MonthlyMode.LAST_DAY, { onChange { it.copy(monthly = MonthlyMode.LAST_DAY) } })
                    }
                    RepeatKind.CUSTOM -> Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.entry_every), style = Type.Body)
                        NumberField(state.customN, { v -> onChange { it.copy(customN = v) } }, Modifier.width(72.dp))
                        Pill(stringResource(R.string.entry_days), state.customUnit == IntervalUnit.DAYS, { onChange { it.copy(customUnit = IntervalUnit.DAYS) } })
                        Pill(stringResource(R.string.entry_weeks), state.customUnit == IntervalUnit.WEEKS, { onChange { it.copy(customUnit = IntervalUnit.WEEKS) } })
                    }
                    else -> Unit
                }
            }

            MCard {
                CardTitle(stringResource(R.string.entry_preview), stringResource(R.string.entry_preview_sub))
                val p = state.preview
                val names = stringArrayResource(R.array.weekdays_short)
                PreviewRow(stringResource(R.string.entry_next_occurrence), p?.next?.let { "${names[it.dayOfWeek.value - 1]} · $it" } ?: stringResource(R.string.entry_none))
                PreviewRow(stringResource(R.string.entry_this_month), "${p?.thisMonth ?: 0}")
                PreviewRow(stringResource(R.string.entry_duration_label), p?.durationMin?.let { stringResource(R.string.duration_min, it) } ?: stringResource(R.string.entry_none))
            }

            MCard {
                Text(stringResource(R.string.entry_category), style = Type.CardTitle, modifier = Modifier.padding(bottom = 12.dp))
                val shape = RoundedCornerShape(8.dp)
                Row(
                    Modifier.fillMaxWidth().clip(shape).border(1.dp, Tokens.PillBorder, shape).clickable { categoryOpen = !categoryOpen }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val c = state.category
                    if (c != null) {
                        CategoryDot(c)
                        Text(categoryName(c), style = Type.Body, modifier = Modifier.padding(start = 10.dp).weight(1f))
                    } else {
                        Text("—", style = Type.Body.copy(color = Tokens.Label), modifier = Modifier.weight(1f))
                    }
                    Icon(Icons.Outlined.KeyboardArrowDown, null, tint = Tokens.TextSecondary)
                }
                if (categoryOpen) {
                    Column(Modifier.padding(top = 6.dp).clip(shape).border(1.dp, Tokens.Border, shape)) {
                        Category.entries.forEachIndexed { i, c ->
                            if (i > 0) HorizontalDivider(color = Tokens.Border)
                            Row(
                                Modifier.fillMaxWidth().clickable { onChange { it.copy(category = c) }; categoryOpen = false }.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CategoryDot(c)
                                Text(categoryName(c), style = Type.Body, modifier = Modifier.padding(start = 10.dp))
                            }
                        }
                    }
                }
            }

            if (editing) {
                DangerButton(
                    stringResource(R.string.delete),
                    onClick = { askDelete = true },
                    leading = { Icon(Icons.Outlined.DeleteOutline, null, tint = Tokens.Card) },
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (askScope) {
        AlertDialog(
            onDismissRequest = { askScope = false },
            title = { Text(stringResource(R.string.entry_scope_title)) },
            confirmButton = { TextButton(onClick = { askScope = false; onSave(EditScope.ALL_FUTURE) }) { Text(stringResource(R.string.entry_scope_future), color = Tokens.Ink) } },
            dismissButton = { TextButton(onClick = { askScope = false; onSave(EditScope.THIS_DAY) }) { Text(stringResource(R.string.entry_scope_this_day), color = Tokens.Ink) } },
            containerColor = Tokens.Card,
        )
    }
    if (askDelete) {
        AlertDialog(
            onDismissRequest = { askDelete = false },
            text = { Text(stringResource(R.string.entry_delete_confirm)) },
            confirmButton = { TextButton(onClick = { askDelete = false; onDelete() }) { Text(stringResource(R.string.delete), color = Tokens.Danger) } },
            dismissButton = { TextButton(onClick = { askDelete = false }) { Text(stringResource(R.string.cancel), color = Tokens.Ink) } },
            containerColor = Tokens.Card,
        )
    }
    if (pickTime) {
        val t = rememberTimePickerState(state.fixedMinute / 60, state.fixedMinute % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            text = { TimePicker(t) },
            confirmButton = { TextButton(onClick = { pickTime = false; onChange { it.copy(fixedMinute = t.hour * 60 + t.minute) } }) { Text(stringResource(R.string.confirm), color = Tokens.Ink) } },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text(stringResource(R.string.cancel), color = Tokens.Ink) } },
            containerColor = Tokens.Card,
        )
    }
    if (pickDate) {
        val d = rememberDatePickerState(initialSelectedDateMillis = state.date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickDate = false
                    d.selectedDateMillis?.let { ms -> onChange { it.copy(date = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate()) } }
                }) { Text(stringResource(R.string.confirm), color = Tokens.Ink) }
            },
        ) { DatePicker(d) }
    }
}

@Composable
private fun CardTitle(title: String, subtitle: String) {
    Text(title, style = Type.CardTitle)
    Text(subtitle, style = Type.Secondary, modifier = Modifier.padding(bottom = 14.dp))
}

@Composable
private fun PreviewRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, style = Type.Secondary.copy(fontSize = 16.sp), modifier = Modifier.weight(1f))
        Text(value, style = Type.MonoStrong)
    }
}

@Composable
private fun NumberField(value: String, onValue: (String) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(8.dp)
    BasicTextField(
        value = value,
        onValueChange = { v -> onValue(v.filter(Char::isDigit).take(4)) },
        textStyle = Type.Body.copy(fontSize = 18.sp),
        singleLine = true,
        cursorBrush = SolidColor(Tokens.Ink),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = modifier.clip(shape).border(1.dp, Tokens.PillBorder, shape).padding(14.dp),
    )
}

/** Saturday-first day toggles; the Islamic week starts at Friday's Maghrib. */
@Composable
private fun WeekdayPicker(selected: Set<Int>, onToggle: (Int) -> Unit) {
    val names = stringArrayResource(R.array.weekdays_short)
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Tokens.Inset).padding(12.dp)) {
        SectionLabel(stringResource(R.string.entry_weekly_hint), Modifier.padding(bottom = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (d in listOf(6, 7, 1, 2, 3, 4, 5)) {
                val on = d in selected
                val shape = RoundedCornerShape(6.dp)
                Box(
                    Modifier.weight(1f).height(48.dp).clip(shape)
                        .background(if (on) Tokens.Selected else Tokens.Card)
                        .border(1.dp, if (on) Tokens.Selected else Tokens.PillBorder, shape)
                        .clickable { onToggle(d) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(names[d - 1], style = Type.MonoStrong.copy(fontSize = 13.sp, color = if (on) Tokens.Card else Tokens.Ink))
                }
            }
        }
    }
}
