package so.mindful.ui.habits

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
import so.mindful.data.PlannerRepository
import so.mindful.planner.HabitAnalytics
import so.mindful.planner.HabitSeries
import so.mindful.planner.HabitStats
import so.mindful.planner.TodayProgress
import so.mindful.planner.WeekProgress
import so.mindful.planner.HabitSummary
import so.mindful.planner.OccurrenceStatus
import so.mindful.ui.state.DayStateSource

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
    /** Habits that have ended, most recent first; their history is kept. */
    val stopped: List<HabitSummary> = emptyList(),
)

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val planner: PlannerRepository,
    dayState: DayStateSource,
    private val clock: Clock,
) : ViewModel() {

    val ui: StateFlow<HabitsUi?> = combine(
        dayState.state.map { it.today to it.settings.weekStart.day }.distinctUntilChanged(),
        planner.observeActivities(),
        planner.observeAllDone(),
        planner.observeAllSkipped(),
    ) { (today, weekStart), activities, done, skips ->
        val doneById = done.groupBy { it.activityId }.mapValues { (_, v) -> v.map { it.date } }
        val skippedById = skips.groupBy { it.activityId }.mapValues { (_, v) -> v.map { it.date } }
        val series = HabitSeries.group(activities, today)
        fun datesOf(s: HabitSeries, by: Map<Long, List<LocalDate>>) = s.members.flatMap { by[it.id].orEmpty() }.toSet()
        val doneDates = series.associate { it.current.id to datesOf(it, doneById) }
        val skipped = series.associate { it.current.id to datesOf(it, skippedById) }
        val habits = series.map { s ->
            val id = s.current.id
            HabitStats.summarize(s.current, doneDates.getValue(id), today, WINDOW_DAYS, skipped.getValue(id), schedule = s)
        }
        HabitsUi(
            today = today,
            habits = habits,
            doneDates = doneDates,
            todayProgress = HabitAnalytics.today(series.map { it.current }, doneDates, today, skipped),
            week = series.associate { s -> s.current.id to HabitAnalytics.weekProgress(s, doneDates.getValue(s.current.id), today, skipped.getValue(s.current.id), weekStart) },
            best = habits.filter { it.streak > 0 }.maxByOrNull { it.streak },
            series = series.associateBy { it.current.id },
            weekStart = weekStart,
            stopped = HabitSeries.stopped(activities, today).map { st ->
                val ids = st.members.map { it.id }.toSet()
                val d = done.filter { it.activityId in ids }.map { it.date }.toSet()
                val sk = skips.filter { it.activityId in ids }.map { it.date }.toSet()
                HabitStats.summarize(st.current, d, today, WINDOW_DAYS, sk, schedule = st)
            },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** [activityId] is the habit's current activity (what the row shows). */
    fun toggle(activityId: Long, date: LocalDate) {
        viewModelScope.launch {
            val ui = ui.filterNotNull().first()
            val series = ui.series[activityId] ?: return@launch
            toggleHabitDay(planner, series, date, ui.today, date in ui.doneDates[activityId].orEmpty(), clock)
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
 * Only days the habit existed and that have happened count; faint (not scheduled) days can be cleared but not ticked.
 */
internal suspend fun toggleHabitDay(planner: PlannerRepository, series: HabitSeries, date: LocalDate, today: LocalDate, isDone: Boolean, clock: Clock) {
    if (date < series.startDate || date > today) return
    if (isDone) {
        val owner = series.members.firstOrNull { planner.statusOf(it.id, date) == OccurrenceStatus.DONE } ?: return
        planner.setStatus(owner.id, date, null, clock.instant())
    } else {
        if (!series.occursOn(date)) return
        planner.setStatus(series.memberFor(date).id, date, OccurrenceStatus.DONE, clock.instant())
    }
}
