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
import so.mindful.planner.HabitStats
import so.mindful.planner.TodayProgress
import so.mindful.planner.WeekProgress
import so.mindful.planner.HabitSummary
import so.mindful.planner.OccurrenceStatus
import so.mindful.ui.state.DayStateSource

data class HabitsUi(
    val today: LocalDate,
    val habits: List<HabitSummary>,
    val doneDates: Map<Long, Set<LocalDate>>,
    val todayProgress: TodayProgress = TodayProgress(0, 0),
    val week: Map<Long, WeekProgress> = emptyMap(),
    /** The habit with the longest running streak (null when nothing is running). */
    val best: HabitSummary? = null,
)

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val planner: PlannerRepository,
    dayState: DayStateSource,
    private val clock: Clock,
) : ViewModel() {

    val ui: StateFlow<HabitsUi?> = combine(dayState.state.map { it.today }.distinctUntilChanged(), planner.observeActivities(), planner.observeAllDone()) { today, activities, done ->
        val doneDates = done.groupBy { it.activityId }.mapValues { (_, v) -> v.map { it.date }.toSet() }
        val routines = activities.filter { it.rule.isRepeating && (it.endDate == null || it.endDate >= today) }
        val habits = routines.map { HabitStats.summarize(it, doneDates[it.id].orEmpty(), today, WINDOW_DAYS) }
        HabitsUi(
            today = today,
            habits = habits,
            doneDates = doneDates,
            todayProgress = HabitAnalytics.today(routines, doneDates, today),
            week = routines.associate { it.id to HabitAnalytics.weekProgress(it, doneDates[it.id].orEmpty(), today) },
            best = habits.filter { it.streak > 0 }.maxByOrNull { it.streak },
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun toggle(activityId: Long, date: LocalDate) {
        viewModelScope.launch {
            val ui = ui.filterNotNull().first()
            val habit = ui.habits.firstOrNull { it.activity.id == activityId }?.activity ?: return@launch
            if (date < habit.startDate || date > ui.today) return@launch
            val isDone = date in ui.doneDates[activityId].orEmpty()
            // Faint cells mean "not scheduled": they can be cleared but not ticked.
            if (!isDone && !habit.occursOn(date)) return@launch
            planner.setStatus(activityId, date, if (isDone) null else OccurrenceStatus.DONE, clock.instant())
        }
    }

    companion object { const val WINDOW_DAYS = 60 }
}
