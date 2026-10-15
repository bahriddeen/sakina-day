package uz.sakina.ui.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uz.sakina.data.PlannerRepository
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.CategoryClassifier
import uz.sakina.planner.IntervalUnit
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.RecurrenceRule
import uz.sakina.planner.countIn
import uz.sakina.planner.nextOccurrence
import uz.sakina.planner.parse.QuickAddContext
import uz.sakina.planner.parse.QuickAddResolver
import uz.sakina.planner.parse.SmartAddParser
import uz.sakina.prayer.Prayer
import uz.sakina.ui.state.DayStateSource
import uz.sakina.ui.state.UndoBus

enum class AnchorKind { PRAYER, FIXED }
enum class RepeatKind { ONCE, DAILY, WEEKDAYS, WEEKLY, MONTHLY, CUSTOM }
enum class MonthlyMode { SAME_DAY, FIRST_FRIDAY, LAST_DAY }
enum class EditScope { THIS_DAY, ALL_FUTURE }

data class EntryPreview(val next: LocalDate?, val thisMonth: Int, val durationMin: Int?)

data class EntryState(
    val loaded: Boolean = false,
    val editing: Activity? = null,
    val day: LocalDate = LocalDate.now(),
    val title: String = "",
    val anchor: AnchorKind = AnchorKind.PRAYER,
    val prayer: Prayer = Prayer.FAJR,
    val fixedMinute: Int = 8 * 60,
    val duration: String = "30",
    val repeat: RepeatKind = RepeatKind.ONCE,
    val date: LocalDate = LocalDate.now(),
    val weeklyDays: Set<Int> = emptySet(),
    val monthly: MonthlyMode = MonthlyMode.SAME_DAY,
    /** Kept from the loaded rule so editing other fields never moves a monthly task; null = follow [date]. */
    val monthlyDay: Int? = null,
    val monthlyWeekday: Int = 5,
    val customN: String = "2",
    val customUnit: IntervalUnit = IntervalUnit.DAYS,
    val category: Category? = null,
    /** Last day of a repeat; kept from the loaded activity or the Quick add text. */
    val endDate: LocalDate? = null,
    val preview: EntryPreview? = null,
) {
    val durationMin: Int? get() = duration.toIntOrNull()?.takeIf { it in 1..1440 }
    val isRepeatingEdit: Boolean get() = editing?.rule?.isRepeating == true

    /** A running habit can be stopped (ended, history kept) instead of deleted. */
    val canStop: Boolean get() = isRepeatingEdit && editing?.endDate == null

    fun rule(): RecurrenceRule? = when (repeat) {
        RepeatKind.ONCE -> RecurrenceRule.Once(date)
        RepeatKind.DAILY -> RecurrenceRule.Daily
        RepeatKind.WEEKDAYS -> RecurrenceRule.Weekdays
        RepeatKind.WEEKLY -> weeklyDays.takeIf { it.isNotEmpty() }?.let { RecurrenceRule.Weekly(it) }
        RepeatKind.MONTHLY -> when (monthly) {
            MonthlyMode.SAME_DAY -> RecurrenceRule.MonthlyDate(monthlyDay ?: date.dayOfMonth)
            MonthlyMode.FIRST_FRIDAY -> RecurrenceRule.MonthlyFirstWeekday(monthlyWeekday)
            MonthlyMode.LAST_DAY -> RecurrenceRule.MonthlyLastDay
        }
        RepeatKind.CUSTOM -> customN.toIntOrNull()?.takeIf { it in 1..365 }?.let { RecurrenceRule.EveryN(it, customUnit) }
    }

    fun anchorValue(): Anchor = if (anchor == AnchorKind.FIXED) Anchor.Fixed(fixedMinute) else Anchor.AfterPrayer(prayer)

    val canSave: Boolean get() = loaded && title.isNotBlank() && durationMin != null && rule() != null
}

@HiltViewModel
class EntryViewModel @Inject constructor(
    private val planner: PlannerRepository,
    private val dayState: DayStateSource,
    private val classifier: CategoryClassifier,
    private val clock: Clock,
    private val undo: UndoBus,
) : ViewModel() {
    private val _state = MutableStateFlow(EntryState())
    val state: StateFlow<EntryState> = _state.asStateFlow()

    fun load(activityId: Long, date: String?, prefillText: String?) {
        viewModelScope.launch {
            val ds = dayState.state.first()
            val day = date?.let(LocalDate::parse) ?: ds.today
            val existing = if (activityId > 0) planner.getActivity(activityId) else null
            var s = EntryState(loaded = true, day = day, date = day, prayer = ds.next?.first ?: Prayer.FAJR, weeklyDays = setOf(day.dayOfWeek.value))
            if (existing != null) {
                s = fromActivity(s, existing)
            } else if (!prefillText.isNullOrBlank()) {
                val parse = SmartAddParser({ ds.settings.weekStart.day }) { day }.parse(prefillText)
                val draft = QuickAddResolver(classifier).resolve(parse, QuickAddContext(day, s.prayer, { null }, { null }))
                if (draft != null) {
                    s = fromActivity(s, Activity(0, draft.title, draft.category, draft.anchor, draft.durationMin, draft.rule, draft.startDate, draft.endDate, 0, clock.instant()))
                        .copy(editing = null, category = parse.category ?: draft.category)
                } else {
                    s = s.copy(title = parse.title)
                }
            }
            _state.value = withPreview(s)
        }
    }

    private fun fromActivity(base: EntryState, a: Activity): EntryState {
        val r = a.rule
        return base.copy(
            editing = a.takeIf { it.id > 0 },
            title = a.title,
            anchor = if (a.anchor is Anchor.Fixed) AnchorKind.FIXED else AnchorKind.PRAYER,
            prayer = (a.anchor as? Anchor.AfterPrayer)?.prayer ?: base.prayer,
            fixedMinute = (a.anchor as? Anchor.Fixed)?.minuteOfDay ?: base.fixedMinute,
            duration = a.durationMin.toString(),
            category = a.category,
            endDate = a.endDate,
            date = if (r is RecurrenceRule.Once) r.date else if (a.id > 0) base.day else a.startDate,
            repeat = when (r) {
                is RecurrenceRule.Once -> RepeatKind.ONCE
                RecurrenceRule.Daily -> RepeatKind.DAILY
                RecurrenceRule.Weekdays -> RepeatKind.WEEKDAYS
                is RecurrenceRule.Weekly -> RepeatKind.WEEKLY
                is RecurrenceRule.MonthlyDate, is RecurrenceRule.MonthlyFirstWeekday, RecurrenceRule.MonthlyLastDay -> RepeatKind.MONTHLY
                is RecurrenceRule.EveryN -> RepeatKind.CUSTOM
            },
            weeklyDays = (r as? RecurrenceRule.Weekly)?.days ?: base.weeklyDays,
            monthly = when (r) {
                is RecurrenceRule.MonthlyFirstWeekday -> MonthlyMode.FIRST_FRIDAY
                RecurrenceRule.MonthlyLastDay -> MonthlyMode.LAST_DAY
                else -> MonthlyMode.SAME_DAY
            },
            monthlyDay = (r as? RecurrenceRule.MonthlyDate)?.dayOfMonth,
            monthlyWeekday = (r as? RecurrenceRule.MonthlyFirstWeekday)?.weekday ?: base.monthlyWeekday,
            customN = (r as? RecurrenceRule.EveryN)?.n?.toString() ?: base.customN,
            customUnit = (r as? RecurrenceRule.EveryN)?.unit ?: base.customUnit,
        )
    }

    fun update(transform: (EntryState) -> EntryState) {
        _state.value = withPreview(transform(_state.value))
    }

    private fun startDate(s: EntryState): LocalDate =
        if (s.repeat == RepeatKind.ONCE) s.date else s.date

    private fun withPreview(s: EntryState): EntryState {
        val rule = s.rule() ?: return s.copy(preview = EntryPreview(null, 0, s.durationMin))
        val start = startDate(s)
        val from = maxOf(s.day, start)
        val monthEnd = from.withDayOfMonth(from.lengthOfMonth())
        return s.copy(
            preview = EntryPreview(
                next = rule.nextOccurrence(from, start, null),
                thisMonth = rule.countIn(from, monthEnd, start, null),
                durationMin = s.durationMin,
            ),
        )
    }

    /**
     * [keep]: the activity being edited. The form only covers title, time, length, repeat and category, so everything
     * else (its habit, look, kind, place in the Habits list) is carried over rather than reset.
     */
    private fun build(s: EntryState, id: Long, start: LocalDate, sortOrder: Int, endDate: LocalDate? = null, keep: Activity? = null): Activity {
        val title = s.title.trim()
        val fresh = Activity(
            id = id,
            title = title,
            category = s.category ?: classifier.classify(title) ?: Category.SPIRITUAL,
            anchor = s.anchorValue(),
            durationMin = s.durationMin!!,
            rule = s.rule()!!,
            startDate = start,
            endDate = endDate,
            sortOrder = sortOrder,
            createdAt = clock.instant(),
        )
        return keep?.let {
            fresh.copy(
                seriesId = it.seriesId, habitOrder = it.habitOrder, kind = it.kind, iconKey = it.iconKey,
                colorKey = it.colorKey, description = it.description, streakGoal = it.streakGoal,
            )
        } ?: fresh
    }

    /** Saves the form. For an existing repeating activity, [scope] decides what changes. */
    suspend fun save(scope: EditScope): Boolean {
        val s = _state.value
        if (!s.canSave) return false
        val editing = s.editing
        when {
            editing == null -> planner.saveActivity(build(s, 0, startDate(s), planner.nextSortOrder(), endDate = s.endDate.takeIf { s.repeat != RepeatKind.ONCE }))
            !editing.rule.isRepeating -> planner.saveActivity(
                build(s, editing.id, startDate(s), editing.sortOrder, keep = editing).copy(createdAt = editing.createdAt),
            )
            scope == EditScope.THIS_DAY -> planner.replaceOccurrence(
                editing.id, s.day,
                build(s.copy(repeat = RepeatKind.ONCE, date = s.day), 0, s.day, editing.sortOrder),
                clock.instant(),
            )
            // Title, duration or category only: edit in place so history and streaks stay with the routine.
            editing.startDate >= s.day || (s.anchorValue() == editing.anchor && s.rule() == editing.rule) -> planner.saveActivity(
                build(s, editing.id, editing.startDate, editing.sortOrder, keep = editing).copy(createdAt = editing.createdAt, endDate = editing.endDate),
            )
            else -> planner.splitActivity(editing, s.day, build(s, 0, s.day, editing.sortOrder, keep = editing))
        }
        return true
    }

    /** Ends the habit as of today; its history stays in Habits (under Stopped) and Statistics. */
    suspend fun stop() {
        val id = _state.value.editing?.id ?: return
        planner.stopHabit(id, dayState.state.first().today)
    }

    /** Deletes and hands the snapshot to Today, which shows "Task deleted · Undo". */
    suspend fun delete() {
        val id = _state.value.editing?.id ?: return
        planner.deleteWithSnapshot(id)?.let(undo::post)
    }
}
