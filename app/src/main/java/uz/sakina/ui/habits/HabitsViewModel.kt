package uz.sakina.ui.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.sakina.data.PlannerRepository
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.RecurrenceRule
import uz.sakina.planner.HabitAnalytics
import uz.sakina.planner.HabitDays
import uz.sakina.planner.HabitKind
import uz.sakina.planner.HabitSeries
import uz.sakina.planner.HabitStats
import uz.sakina.planner.TodayProgress
import uz.sakina.planner.WeekProgress
import uz.sakina.planner.HabitSummary
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.sound.UiSound
import uz.sakina.sound.UiSounds
import uz.sakina.ui.state.DayStateSource

data class HabitsUi(
    val today: LocalDate,
    /** One summary per habit; a habit whose schedule changed is still one row (see [HabitSeries]). */
    val habits: List<HabitSummary>,
    /** Done days per habit, keyed by the habit's current activity id. */
    val doneDates: Map<Long, Set<LocalDate>>,
    val todayProgress: TodayProgress = TodayProgress(0, 0),
    val week: Map<Long, WeekProgress> = emptyMap(),
    /** The habit with the longest running streak (null when nothing is running). */
    val best: HabitSummary? = null,
    val series: Map<Long, HabitSeries> = emptyMap(),
    val weekStart: java.time.DayOfWeek = java.time.DayOfWeek.MONDAY,
    /** Slip days of quit habits, by current activity id. */
    val slips: Map<Long, Set<LocalDate>> = emptyMap(),
    /** Habits that have ended, most recent first; their history is kept. */
    val stopped: List<HabitSummary> = emptyList(),
)

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val planner: PlannerRepository,
    dayState: DayStateSource,
    private val clock: Clock,
    private val sounds: UiSounds = UiSounds.None,
) : ViewModel() {

    val ui: StateFlow<HabitsUi?> = combine(
        dayState.state.map { it.today to it.settings.weekStart.day }.distinctUntilChanged(),
        planner.observeActivities(),
        planner.observeAllDone(),
        planner.observeAllSkipped(),
        planner.observeAllSlipped(),
    ) { (today, weekStart), activities, done, skips, slipList ->
        val doneById = done.groupBy { it.activityId }.mapValues { (_, v) -> v.map { it.date } }
        val skippedById = skips.groupBy { it.activityId }.mapValues { (_, v) -> v.map { it.date } }
        val slipsById = slipList.groupBy { it.activityId }.mapValues { (_, v) -> v.map { it.date } }
        val series = HabitSeries.group(activities, today)
        fun datesOf(s: HabitSeries, by: Map<Long, List<LocalDate>>) = s.members.flatMap { by[it.id].orEmpty() }.toSet()
        val skipped = series.associate { it.current.id to datesOf(it, skippedById) }
        val slips = series.associate { it.current.id to datesOf(it, slipsById) }
        // For quit habits the "done" days are the clean ones.
        val doneDates = series.associate { s ->
            val id = s.current.id
            id to HabitDays.good(s, s.current.kind, datesOf(s, doneById), slips.getValue(id), skipped.getValue(id), today)
        }
        val habits = series.map { s ->
            val id = s.current.id
            HabitStats.summarize(s.current, doneDates.getValue(id), today, WINDOW_DAYS, skipped.getValue(id), schedule = s)
        }
        HabitsUi(
            today = today,
            habits = habits,
            doneDates = doneDates,
            todayProgress = series.associateBy { it.current.id }.let { byId ->
                HabitAnalytics.today(series.map { it.current }.filter { it.kind == HabitKind.BUILD }, doneDates, today, skipped) { byId.getValue(it.id) }
            },
            week = series.associate { s -> s.current.id to HabitAnalytics.weekProgress(s, doneDates.getValue(s.current.id), today, skipped.getValue(s.current.id), weekStart) },
            best = habits.filter { it.streak > 0 }.maxByOrNull { it.streak },
            series = series.associateBy { it.current.id },
            slips = slips,
            weekStart = weekStart,
            stopped = HabitSeries.stopped(activities, today).map { st ->
                val sk = datesOf(st, skippedById)
                val d = HabitDays.good(st, st.current.kind, datesOf(st, doneById), datesOf(st, slipsById), sk, today)
                HabitStats.summarize(st.current, d, today, WINDOW_DAYS, sk, schedule = st)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** [activityId] is the habit's current activity (what the row shows). */
    fun toggle(activityId: Long, date: LocalDate) {
        viewModelScope.launch {
            val ui = ui.filterNotNull().first()
            val series = ui.series[activityId] ?: return@launch
            val ticked = toggleHabitDay(planner, series, date, ui.today, date in ui.doneDates[activityId].orEmpty(), clock, date in ui.slips[activityId].orEmpty())
            if (ticked) sounds.play(UiSound.DONE)
        }
    }

    /** Adds [s] as a habit from today, named and described in the app's language ([title], [description]). */
    fun addSuggestion(s: HabitSuggestion, title: String, description: String) {
        viewModelScope.launch {
            planner.saveActivity(
                Activity(
                    id = 0,
                    title = title,
                    category = s.category,
                    anchor = Anchor.AfterPrayer(s.prayer),
                    durationMin = s.durationMin,
                    rule = RecurrenceRule.Daily,
                    startDate = ui.filterNotNull().first().today,
                    endDate = null,
                    sortOrder = planner.nextSortOrder(),
                    createdAt = clock.instant(),
                    kind = s.kind,
                    iconKey = s.iconKey,
                    colorKey = s.colorKey,
                    description = description,
                ),
            )
        }
    }

    /** [currentIds]: the habits' current activity ids in the new order. */
    fun reorder(currentIds: List<Long>) {
        viewModelScope.launch { planner.reorderHabits(currentIds) }
    }

    companion object { const val WINDOW_DAYS = 60 }
}

/**
 * Ticks or clears one day of a habit, on whichever part of the habit owns that day.
 * Only days the habit existed and that have happened count. A day off (a dot) can be ticked too, for doing it anyway;
 * it fills in but never counts toward the streak or the rate, which follow the schedule.
 * Returns true when the day was ticked done.
 */
internal suspend fun toggleHabitDay(
    planner: PlannerRepository,
    series: HabitSeries,
    date: LocalDate,
    today: LocalDate,
    isDone: Boolean,
    clock: Clock,
    isSlipped: Boolean = false,
): Boolean {
    if (date < series.startDate || date > today) return false
    if (series.current.kind == HabitKind.QUIT) {
        // Quit habits: a tap marks (or clears) a slip on that day.
        if (isSlipped) {
            val owner = series.members.firstOrNull { planner.statusOf(it.id, date) == OccurrenceStatus.SLIPPED } ?: return false
            planner.setStatus(owner.id, date, null, clock.instant())
        } else if (series.occursOn(date)) {
            planner.setStatus(series.memberFor(date).id, date, OccurrenceStatus.SLIPPED, clock.instant())
        }
        return false
    }
    if (isDone) {
        val owner = series.members.firstOrNull { planner.statusOf(it.id, date) == OccurrenceStatus.DONE } ?: return false
        planner.setStatus(owner.id, date, null, clock.instant())
        return false
    }
    // A day off belongs to the part whose dates cover it; a gap while the habit was stopped belongs to none.
    val owner = series.members.firstOrNull { it.occursOn(date) }
        ?: series.members.firstOrNull { !it.archived && date >= it.startDate && (it.endDate == null || date <= it.endDate) }
        ?: return false
    planner.setStatus(owner.id, date, OccurrenceStatus.DONE, clock.instant())
    return true
}
