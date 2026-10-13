package so.mindful.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import so.mindful.data.PlannerRepository
import so.mindful.planner.Activity
import so.mindful.planner.Category
import so.mindful.planner.DoneOccurrence
import so.mindful.planner.StatsCalculator
import so.mindful.planner.StatsSummary
import so.mindful.planner.StatsWindow
import so.mindful.ui.state.DayStateSource

data class StatsUi(
    val today: LocalDate,
    val summary: StatsSummary,
    val selected: Category?,
    /** Activities of [selected] ranked by minutes in the current window. */
    val top: List<Pair<Activity, Int>>,
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    planner: PlannerRepository,
    dayState: DayStateSource,
) : ViewModel() {
    private val window = MutableStateFlow(StatsWindow.MONTH)
    private val selected = MutableStateFlow<Category?>(null)

    val ui: StateFlow<StatsUi?> = combine(
        dayState.state, planner.observeActivities(), planner.observeAllDone(), window, selected,
    ) { s, activities, done, w, sel ->
        val byId = activities.associateBy { it.id }
        val occurrences = done.map { DoneOccurrence(it.activityId, it.date, it.doneMinutes) }
        val summary = StatsCalculator.compute(w, s.today, byId, occurrences)
        val from = s.today.minusDays(w.days - 1L)
        val top = if (sel == null) emptyList() else occurrences
            .filter { it.date in from..s.today }
            .mapNotNull { o -> byId[o.activityId]?.let { a -> a to (o.minutes ?: a.durationMin) } }
            .filter { it.first.category == sel }
            .groupBy { it.first.id }
            .map { (_, list) -> list.first().first to list.sumOf { it.second } }
            .sortedByDescending { it.second }
        StatsUi(s.today, summary, sel, top)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setWindow(w: StatsWindow) { window.value = w }

    fun selectCategory(c: Category?) { selected.value = if (selected.value == c) null else c }
}
