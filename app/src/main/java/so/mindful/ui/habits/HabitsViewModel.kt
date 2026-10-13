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
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import so.mindful.data.PlannerRepository
import so.mindful.planner.HabitStats
import so.mindful.planner.HabitSummary
import so.mindful.planner.OccurrenceStatus
import so.mindful.ui.state.DayStateSource

data class HabitsUi(val today: LocalDate, val habits: List<HabitSummary>, val doneDates: Map<Long, Set<LocalDate>>)

@HiltViewModel
class HabitsViewModel @Inject constructor(
    private val planner: PlannerRepository,
    dayState: DayStateSource,
    private val clock: Clock,
) : ViewModel() {

    val ui: StateFlow<HabitsUi?> = combine(dayState.state, planner.observeActivities(), planner.observeAllDone()) { s, activities, done ->
        val doneDates = done.groupBy { it.activityId }.mapValues { (_, v) -> v.map { it.date }.toSet() }
        val habits = activities
            .filter { it.rule.isRepeating && (it.endDate == null || it.endDate >= s.today) }
            .map { HabitStats.summarize(it, doneDates[it.id].orEmpty(), s.today, WINDOW_DAYS) }
        HabitsUi(s.today, habits, doneDates)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun toggle(activityId: Long, date: LocalDate) {
        viewModelScope.launch {
            val ui = ui.filterNotNull().first()
            val isDone = date in ui.doneDates[activityId].orEmpty()
            planner.setStatus(activityId, date, if (isDone) null else OccurrenceStatus.DONE, clock.instant())
        }
    }

    companion object { const val WINDOW_DAYS = 60 }
}
