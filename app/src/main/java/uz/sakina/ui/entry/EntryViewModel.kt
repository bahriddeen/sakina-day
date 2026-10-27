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
import uz.sakina.planner.HabitKind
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

/** What a save would change about a repeating task's schedule, named in the "Change only this day?" question. */
enum class ScheduleChange { NAME, TIME, LENGTH, REPEAT, AREA }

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
    /** The area guessed from the title while none is picked; saved as the area if the user leaves it. */
    val guess: Category? = null,
    /** Opened from the Habits tab (or on a habit): the screen says "New habit" / "Edit habit". */
    val asHabit: Boolean = false,
    // "Track as a habit" and the habit's look; only kept for repeating tasks.
    val trackHabit: Boolean = false,
    val kind: HabitKind = HabitKind.BUILD,
    val iconKey: String? = null,
    val colorKey: String? = null,
    val description: String = "",
    val streakGoal: Int? = null,
    /** The real today ([day] is the day being edited, which can be another), for "today" / "tomorrow". */
    val today: LocalDate = day,
) {
    /**
     * An existing quit habit stays a tracked quit habit: untracked it would turn into a daily task on Today, and its
     * history (slips) can't be read as done days.
     */
    val keepsQuit: Boolean get() = editing?.let { it.kind == HabitKind.QUIT && it.trackHabit && it.rule.isRepeating } == true
    val tracked: Boolean get() = trackHabit || keepsQuit

    /** A tracked quit habit has no time, length or repeat of its own: it's every day, marked only on slips. */
    val isQuit: Boolean get() = tracked && kind == HabitKind.QUIT
    val area: Category? get() = category ?: guess

    /** What saving would change about the schedule of the repeating task being edited (look-only edits change none). */
    fun scheduleChanges(): List<ScheduleChange> {
        val e = editing ?: return emptyList()
        return buildList {
            if (title.trim() != e.title) add(ScheduleChange.NAME)
            if (!isQuit && anchorValue() != e.anchor) add(ScheduleChange.TIME)
            if (!isQuit && durationMin != e.durationMin) add(ScheduleChange.LENGTH)
            if (rule() != e.rule) add(ScheduleChange.REPEAT)
            if (area != null && area != e.category) add(ScheduleChange.AREA)
        }
    }

    val durationMin: Int? get() = duration.toIntOrNull()?.takeIf { it in 1..1440 }
    val isRepeatingEdit: Boolean get() = editing?.rule?.isRepeating == true

    /** A running habit can be stopped (ended, history kept) instead of deleted. */
    val canStop: Boolean get() = isRepeatingEdit && editing?.endDate == null

    fun rule(): RecurrenceRule? = if (isQuit) RecurrenceRule.Daily else when (repeat) {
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

    val canSave: Boolean get() = loaded && title.isNotBlank() && (isQuit || durationMin != null) && rule() != null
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

    private var loadedFor: List<Any?>? = null

    /**
     * [asHabit]: opened from the Habits tab's +, so a new one starts tracked as a daily habit. Asked again for the
     * same task (the screen is composed again after a rotation or a dark-mode switch), it keeps what is being edited.
     */
    fun load(activityId: Long, date: String?, prefillText: String?, asHabit: Boolean = false) =
        viewModelScope.launch {
            val key = listOf(activityId, date, prefillText, asHabit)
            if (key == loadedFor) return@launch
            loadedFor = key
            val ds = dayState.state.first()
            val day = date?.let(LocalDate::parse) ?: ds.today
            val existing = if (activityId > 0) planner.getActivity(activityId) else null
            var s = EntryState(loaded = true, day = day, today = ds.today, date = day, prayer = ds.next?.first ?: Prayer.FAJR, weeklyDays = setOf(day.dayOfWeek.value))
            if (existing != null) {
                s = fromActivity(s, existing)
            } else if (asHabit) {
                s = s.copy(asHabit = true, trackHabit = true, repeat = RepeatKind.DAILY)
            } else if (!prefillText.isNullOrBlank()) {
                val parse = SmartAddParser({ ds.settings.weekStart.day }) { day }.parse(prefillText)
                val draft = QuickAddResolver(classifier).resolve(parse, QuickAddContext(day, s.prayer, { null }, { null }))
                if (draft != null) {
                    s = fromActivity(s, Activity(0, draft.title, draft.category, draft.anchor, draft.durationMin, draft.rule, draft.startDate, draft.endDate, 0, clock.instant(), trackHabit = false))
                        .copy(editing = null, category = parse.category ?: draft.category)
                } else {
                    s = s.copy(title = parse.title)
                }
            }
            _state.value = withPreview(s)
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
            trackHabit = r.isRepeating && a.trackHabit,
            asHabit = a.id > 0 && r.isRepeating && a.trackHabit,
            kind = a.kind,
            iconKey = a.iconKey,
            colorKey = a.colorKey,
            description = a.description.orEmpty(),
            streakGoal = a.streakGoal,
        )
    }

    fun update(transform: (EntryState) -> EntryState) {
        _state.value = withPreview(transform(_state.value))
    }

    private fun startDate(s: EntryState): LocalDate =
        if (s.repeat == RepeatKind.ONCE) s.date else s.date

    private fun withPreview(state: EntryState): EntryState {
        val s = state.copy(guess = if (state.category == null) classifier.classify(state.title.trim()) else null)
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
     * The task as the form describes it, habit look included. [keep]: the activity being edited, whose series and place
     * in the Habits list carry over.
     */
    private fun build(s: EntryState, id: Long, start: LocalDate, sortOrder: Int, endDate: LocalDate? = null, keep: Activity? = null): Activity {
        val title = s.title.trim()
        val rule = s.rule()!!
        val tracked = s.tracked && rule.isRepeating
        val fresh = Activity(
            id = id,
            title = title,
            category = s.area ?: Category.SPIRITUAL,
            anchor = s.anchorValue(),
            durationMin = if (s.isQuit) 1 else s.durationMin!!,
            rule = rule,
            startDate = start,
            endDate = endDate,
            sortOrder = sortOrder,
            createdAt = clock.instant(),
            trackHabit = tracked,
            kind = if (tracked) s.kind else HabitKind.BUILD,
            iconKey = s.iconKey,
            colorKey = s.colorKey,
            description = s.description.trim().takeIf { it.isNotEmpty() },
            // Kept while untracked, so turning tracking back on finds the goal again.
            streakGoal = s.streakGoal,
        )
        return keep?.let { fresh.copy(seriesId = it.seriesId, habitOrder = it.habitOrder) } ?: fresh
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
                // That day alone: a plain one-time task, never a habit (editing = null so a quit habit doesn't carry over).
                build(s.copy(repeat = RepeatKind.ONCE, date = s.day, trackHabit = false, editing = null), 0, s.day, editing.sortOrder),
                clock.instant(),
            )
            // Title, duration or category only: edit in place so history and streaks stay with the routine.
            editing.startDate >= s.day || (s.anchorValue() == editing.anchor && s.rule() == editing.rule) -> planner.saveActivity(
                build(s, editing.id, editing.startDate, editing.sortOrder, keep = editing).copy(createdAt = editing.createdAt, endDate = editing.endDate),
            )
            else -> planner.splitActivity(editing, s.day, build(s, 0, s.day, editing.sortOrder, endDate = editing.endDate, keep = editing))
        }
        // The look and tracking belong to the whole habit, every part of it, not just the part edited. "Only this day"
        // keeps the series' name, area and kind (those were changed for that day) but still takes the new look.
        if (editing != null && editing.rule.isRepeating) {
            val look = build(s.copy(repeat = if (s.repeat == RepeatKind.ONCE) RepeatKind.DAILY else s.repeat), editing.id, editing.startDate, editing.sortOrder)
            planner.updateHabitLook(editing.id) {
                if (scope == EditScope.ALL_FUTURE) {
                    it.copy(
                        title = look.title, category = look.category, trackHabit = look.trackHabit, kind = look.kind,
                        iconKey = look.iconKey, colorKey = look.colorKey, description = look.description, streakGoal = look.streakGoal,
                    )
                } else {
                    it.copy(trackHabit = look.trackHabit, iconKey = look.iconKey, colorKey = look.colorKey, description = look.description, streakGoal = look.streakGoal)
                }
            }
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
