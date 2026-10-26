package uz.sakina.ui.upcoming

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.sakina.data.PlannerRepository
import uz.sakina.planner.DayPlanner
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.PlannedTask
import uz.sakina.planner.RecurrenceRule
import uz.sakina.sound.UiSound
import uz.sakina.sound.UiSounds
import uz.sakina.ui.state.DayState
import uz.sakina.ui.state.DayStateSource

/** One day of Upcoming: its tasks in time order, and its habits (shown folded into one line). */
data class UpcomingDay(val date: LocalDate, val tasks: List<PlannedTask>, val habits: List<PlannedTask>)

data class UpcomingUi(
    val today: LocalDate,
    val zone: ZoneId,
    val weekStart: DayOfWeek,
    /** From today on, one entry per day (empty days too), as far as has been loaded. */
    val days: List<UpcomingDay>,
) {
    /** Days with a task on them, for the dots under the calendar (habits are on every day, so they don't count). */
    val busy: Set<LocalDate> by lazy { days.filter { it.tasks.isNotEmpty() }.mapTo(HashSet()) { it.date } }
}

/**
 * Upcoming: every day from today on, each with its tasks in time order and its habits folded into one line. Days load
 * [STEP] at a time as the list scrolls (or a far day is picked), up to [MAX_DAYS].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class UpcomingViewModel @Inject constructor(
    private val planner: PlannerRepository,
    dayState: DayStateSource,
    private val clock: Clock,
    private val sounds: UiSounds = UiSounds.None,
) : ViewModel() {

    private val horizon = MutableStateFlow(FIRST_DAYS)

    // The state ticks every minute; the plans only change with the day or the settings.
    private val state = dayState.state.distinctUntilChangedBy { it.today to it.settings }

    val ui: StateFlow<UpcomingUi?> = combine(state, horizon) { s, n -> s to n }.flatMapLatest { (s, n) ->
        val last = s.today.plusDays(n - 1L)
        // Overrides a week either side: a task moved from a nearby day lands on the right one.
        combine(planner.observeActivities(), planner.observeOverrides(s.today.minusDays(7), last.plusDays(7))) { activities, overrides ->
            UpcomingUi(
                today = s.today,
                zone = s.zone,
                weekStart = s.settings.weekStart.day,
                days = (0 until n).map { i -> day(s, s.today.plusDays(i.toLong()), activities, overrides) },
            )
        }
    }.flowOn(Dispatchers.Default) // a year of day plans is too much work for the main thread
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private fun day(s: DayState, date: LocalDate, activities: List<uz.sakina.planner.Activity>, overrides: List<uz.sakina.planner.OccurrenceOverride>): UpcomingDay {
        val plan = DayPlanner.plan(date, s.schedule(date), s.zone, activities, overrides)
        val all = (plan.looseTasks + plan.blocks.flatMap { it.tasks })
            .sortedWith(compareBy<PlannedTask, java.time.Instant?>(nullsLast()) { it.start }.thenBy { it.activity.sortOrder })
        val (habits, tasks) = all.partition { isHabit(it) }
        return UpcomingDay(date, tasks, habits)
    }

    /** Loads days up to [date] (and a little past it), so the list can scroll there. */
    fun showUntil(date: LocalDate) {
        val today = ui.value?.today ?: return
        val needed = java.time.temporal.ChronoUnit.DAYS.between(today, date).toInt() + 1 + STEP
        if (needed > horizon.value) horizon.value = needed.coerceAtMost(MAX_DAYS)
    }

    /** More days at the end of the list. */
    fun loadMore() {
        if (horizon.value < MAX_DAYS) horizon.value = (horizon.value + STEP).coerceAtMost(MAX_DAYS)
    }

    /** Only today's can be ticked: a day that hasn't come can't be done yet. */
    fun toggleDone(task: PlannedTask) {
        if (task.date != ui.value?.today) return
        if (!task.isDone) sounds.play(UiSound.DONE)
        viewModelScope.launch { planner.setStatus(task.activity.id, task.date, if (task.isDone) null else OccurrenceStatus.DONE, clock.instant()) }
    }

    companion object {
        const val FIRST_DAYS = 35
        const val STEP = 28
        /** Covers everything the calendar can show: 59 weeks, or to the end of the month 13 months on. */
        const val MAX_DAYS = 450

        /** A tracked repeating task: one of the Habits tab's (a one-time task is never a habit). */
        fun isHabit(task: PlannedTask): Boolean = task.activity.trackHabit && task.activity.rule !is RecurrenceRule.Once
    }
}
