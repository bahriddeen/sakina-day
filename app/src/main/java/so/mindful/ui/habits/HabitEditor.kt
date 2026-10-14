package so.mindful.ui.habits

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import so.mindful.R
import so.mindful.data.PlannerRepository
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.HabitKind
import so.mindful.planner.RecurrenceRule
import so.mindful.planner.weekOrder
import so.mindful.prayer.Prayer
import so.mindful.ui.LocalWeekStart
import so.mindful.ui.categoryName
import so.mindful.ui.components.Pill
import so.mindful.ui.components.PrimaryButton
import so.mindful.ui.components.ScreenHeader
import so.mindful.ui.components.SectionLabel
import so.mindful.ui.components.SettingsRow
import so.mindful.ui.components.SettingsSection
import so.mindful.ui.components.Stepper
import so.mindful.ui.icons.ColorGrid
import so.mindful.ui.icons.IconPicker
import so.mindful.ui.icons.IconTile
import so.mindful.ui.prayerName
import so.mindful.ui.state.DayStateSource
import so.mindful.ui.theme.Tokens
import so.mindful.ui.theme.Type

/** [activityId] 0 = a new habit. */
@Serializable data class HabitEditorRoute(val activityId: Long = 0)

data class HabitDraft(
    val editingId: Long = 0,
    val title: String = "",
    val description: String = "",
    val iconKey: String? = null,
    val colorKey: String? = null,
    val kind: HabitKind = HabitKind.BUILD,
    /** ISO days it repeats on; all 7 = every day. */
    val days: Set<Int> = (1..7).toSet(),
    val prayer: Prayer = Prayer.FAJR,
    val durationMin: Int = 15,
    val category: Category = Category.SPIRITUAL,
    val streakGoal: Int? = null,
) {
    val canSave: Boolean get() = title.isNotBlank() && days.isNotEmpty()

    fun rule(): RecurrenceRule = when (days) {
        (1..7).toSet() -> RecurrenceRule.Daily
        (1..5).toSet() -> RecurrenceRule.Weekdays
        else -> RecurrenceRule.Weekly(days)
    }
}

@HiltViewModel
class HabitEditorViewModel @Inject constructor(
    private val planner: PlannerRepository,
    private val dayState: DayStateSource,
    private val clock: Clock,
) : ViewModel() {
    private val _draft = MutableStateFlow<HabitDraft?>(null)
    val draft: StateFlow<HabitDraft?> = _draft.asStateFlow()

    fun load(activityId: Long) {
        viewModelScope.launch {
            val a = if (activityId > 0) planner.getActivity(activityId) else null
            _draft.value = if (a == null) HabitDraft() else HabitDraft(
                editingId = a.id, title = a.title, description = a.description.orEmpty(), iconKey = a.iconKey, colorKey = a.colorKey,
                kind = a.kind, category = a.category, streakGoal = a.streakGoal, durationMin = a.durationMin,
            )
        }
    }

    fun update(change: (HabitDraft) -> HabitDraft) { _draft.value = _draft.value?.let(change) }

    /** Saves; false (nothing saved) when the name is blank. */
    suspend fun save(): Boolean {
        val d = _draft.value ?: return false
        if (!d.canSave) return false
        val description = d.description.trim().takeIf { it.isNotEmpty() }
        if (d.editingId > 0) {
            // The look applies to the whole habit; schedule changes go through the task editor (this day / all future).
            planner.updateHabitLook(d.editingId) {
                it.copy(title = d.title.trim(), description = description, iconKey = d.iconKey, colorKey = d.colorKey, category = d.category, streakGoal = d.streakGoal)
            }
            return true
        }
        val quit = d.kind == HabitKind.QUIT
        planner.saveActivity(
            Activity(
                id = 0,
                title = d.title.trim(),
                category = d.category,
                anchor = Anchor.AfterPrayer(d.prayer),
                durationMin = if (quit) 1 else d.durationMin,
                rule = if (quit) RecurrenceRule.Daily else d.rule(),
                startDate = dayState.state.first().today,
                endDate = null,
                sortOrder = planner.nextSortOrder(),
                createdAt = clock.instant(),
                kind = d.kind,
                iconKey = d.iconKey,
                colorKey = d.colorKey,
                description = description,
                streakGoal = d.streakGoal,
            ),
        )
        return true
    }
}

@Composable
fun HabitEditorScreen(activityId: Long, onClose: () -> Unit, onEditSchedule: (Long) -> Unit, vm: HabitEditorViewModel = hiltViewModel()) {
    androidx.compose.runtime.LaunchedEffect(activityId) { vm.load(activityId) }
    val draft by vm.draft.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    HabitEditorContent(
        draft = draft ?: return,
        onChange = vm::update,
        onSave = { scope.launch { if (vm.save()) onClose() } },
        onClose = onClose,
        onEditSchedule = { onEditSchedule(activityId) },
    )
}

val STREAK_GOALS = listOf(7, 21, 30, 40, 66, 100)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HabitEditorContent(
    draft: HabitDraft,
    onChange: ((HabitDraft) -> HabitDraft) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    onEditSchedule: () -> Unit = {},
) {
    var picking by remember { mutableStateOf(false) }
    var advanced by remember { mutableStateOf(false) }
    val editing = draft.editingId > 0
    Column(Modifier.fillMaxSize().background(Tokens.Page)) {
        ScreenHeader(stringResource(if (editing) R.string.habit_edit_title else R.string.habit_new_title), null) {
            Icon(
                Icons.Outlined.Close, stringResource(R.string.cancel), tint = Tokens.Ink,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onClose).padding(6.dp),
            )
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            // Big icon: tap to choose.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                IconTile(draft.iconKey, draft.colorKey, draft.category, size = 88.dp, modifier = Modifier.clip(RoundedCornerShape(26.dp)).clickable { picking = true })
                Text(stringResource(R.string.habit_pick_icon), style = Type.Secondary.copy(fontSize = 13.sp), modifier = Modifier.padding(top = 8.dp))
            }
            Field(stringResource(R.string.habit_name), draft.title, { v -> onChange { it.copy(title = v.take(60)) } }, stringResource(R.string.habit_name_hint))
            Field(stringResource(R.string.habit_description), draft.description, { v -> onChange { it.copy(description = v.take(140)) } }, stringResource(R.string.habit_description_hint))
            Column {
                SectionLabel(stringResource(R.string.habit_color), Modifier.padding(start = 4.dp, bottom = 8.dp))
                ColorGrid(draft.colorKey, { key -> onChange { it.copy(colorKey = key.takeIf { k -> k != "ink" }) } })
            }
            Column {
                SectionLabel(stringResource(R.string.habit_type), Modifier.padding(start = 4.dp, bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(stringResource(R.string.habit_type_build), draft.kind == HabitKind.BUILD, { if (!editing) onChange { it.copy(kind = HabitKind.BUILD) } })
                    Pill(stringResource(R.string.habit_type_quit), draft.kind == HabitKind.QUIT, { if (!editing) onChange { it.copy(kind = HabitKind.QUIT) } })
                }
                Text(
                    stringResource(if (draft.kind == HabitKind.BUILD) R.string.habit_type_build_hint else R.string.habit_type_quit_hint),
                    style = Type.Secondary.copy(fontSize = 13.sp), modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                )
            }
            // Advanced: schedule, time, length, category, streak goal.
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { advanced = !advanced }.padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.habit_advanced), style = Type.Secondary)
                Icon(if (advanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null, tint = Tokens.TextSecondary, modifier = Modifier.size(18.dp))
            }
            AnimatedVisibility(advanced) {
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    if (editing) {
                        SettingsSection(null) {
                            SettingsRow(stringResource(R.string.habit_edit_schedule), supporting = stringResource(R.string.habit_edit_schedule_hint), onClick = onEditSchedule)
                        }
                    } else if (draft.kind == HabitKind.BUILD) {
                        Column {
                            SectionLabel(stringResource(R.string.habit_days), Modifier.padding(start = 4.dp, bottom = 8.dp))
                            DayToggles(draft.days) { d -> onChange { it.copy(days = if (d in it.days) it.days - d else it.days + d) } }
                        }
                        Column {
                            SectionLabel(stringResource(R.string.habit_when), Modifier.padding(start = 4.dp, bottom = 8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (p in listOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)) {
                                    Pill(stringResource(R.string.habit_after_prayer, prayerName(p)), draft.prayer == p, { onChange { it.copy(prayer = p) } })
                                }
                            }
                        }
                        val unit = stringResource(R.string.unit_min)
                        SettingsSection(null) {
                            SettingsRow(
                                stringResource(R.string.habit_duration),
                                trailing = { Stepper(draft.durationMin, 1..240, { v -> onChange { it.copy(durationMin = v) } }, format = { "$it $unit" }) },
                            )
                        }
                    }
                    Column {
                        SectionLabel(stringResource(R.string.habit_category), Modifier.padding(start = 4.dp, bottom = 8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (c in Category.entries) Pill(categoryName(c), draft.category == c, { onChange { it.copy(category = c) } })
                        }
                    }
                    Column {
                        SectionLabel(stringResource(R.string.habit_streak_goal), Modifier.padding(start = 4.dp, bottom = 8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Pill(stringResource(R.string.habit_goal_none), draft.streakGoal == null, { onChange { it.copy(streakGoal = null) } })
                            for (g in STREAK_GOALS) Pill(stringResource(R.string.habit_goal_days, g), draft.streakGoal == g, { onChange { it.copy(streakGoal = g) } })
                        }
                    }
                }
            }
        }
        Column(Modifier.background(Tokens.Card).navigationBarsPadding().imePadding().padding(16.dp)) {
            PrimaryButton(stringResource(R.string.save), onClick = onSave, enabled = draft.canSave, modifier = Modifier.fillMaxWidth())
        }
    }
    if (picking) {
        Dialog(onDismissRequest = { picking = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(Modifier.fillMaxSize().background(Tokens.Page)) {
                ScreenHeader(stringResource(R.string.habit_pick_icon), null) {
                    Icon(
                        Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.cd_back), tint = Tokens.Ink,
                        modifier = Modifier.clip(CircleShape).clickable { picking = false }.padding(6.dp),
                    )
                }
                IconPicker(draft.iconKey, draft.colorKey, { key -> onChange { it.copy(iconKey = key) }; picking = false })
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String, onValue: (String) -> Unit, hint: String) {
    Column {
        SectionLabel(label, Modifier.padding(start = 4.dp, bottom = 8.dp))
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Tokens.Card).padding(horizontal = 14.dp, vertical = 14.dp)) {
            if (value.isEmpty()) Text(hint, style = Type.Body.copy(color = Tokens.TextSecondary))
            BasicTextField(value, onValue, textStyle = Type.Body, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun DayToggles(selected: Set<Int>, onToggle: (Int) -> Unit) {
    val names = stringArrayResource(R.array.weekdays_short)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (d in weekOrder(LocalWeekStart.current)) {
            val on = d in selected
            Box(
                Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (on) Tokens.Selected else Tokens.Card)
                    .clickable { onToggle(d) },
                contentAlignment = Alignment.Center,
            ) { Text(names[d - 1], style = Type.Body.copy(fontSize = 14.sp, color = if (on) Tokens.OnSelected else Tokens.Ink)) }
        }
    }
}
