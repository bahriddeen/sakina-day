package so.mindful.ui.habits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import so.mindful.data.PlannerRepository
import so.mindful.planner.Activity
import so.mindful.planner.HabitAnalytics
import so.mindful.planner.HabitCell
import so.mindful.planner.HabitStats
import so.mindful.planner.HabitSummary
import so.mindful.planner.OccurrenceStatus
import so.mindful.planner.WeekProgress
import so.mindful.ui.state.DayStateSource

data class HabitDetailUi(
    val activity: Activity,
    val today: LocalDate,
    /** Current/best streak and the 30-day completion %. */
    val summary: HabitSummary,
    /** Up to a year of days, starting on a Monday so the heatmap columns are whole weeks. */
    val year: List<HabitCell>,
    /** Strength 0..1 for the last 90 days. */
    val strength: List<Pair<LocalDate, Double>>,
    /** Success rate per ISO weekday over 90 days; null when that weekday never came up. */
    val weekdays: Map<Int, Double?>,
    val week: WeekProgress,
    val doneDates: Set<LocalDate>,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitDetailViewModel @Inject constructor(
    private val planner: PlannerRepository,
    dayState: DayStateSource,
    private val clock: Clock,
) : ViewModel() {
    private val id = MutableStateFlow<Long?>(null)

    val ui: StateFlow<HabitDetailUi?> = id.filterNotNull().flatMapLatest { activityId ->
        combine(dayState.state.map { it.today }.distinctUntilChanged(), planner.observeActivities(), planner.observeAllDone()) { today, activities, done ->
            val a = activities.firstOrNull { it.id == activityId } ?: return@combine null
            val dates = done.filter { it.activityId == activityId }.map { it.date }.toSet()
            val firstMonday = today.minusDays(364).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val yearDays = (today.toEpochDay() - firstMonday.toEpochDay() + 1).toInt()
            HabitDetailUi(
                activity = a,
                today = today,
                summary = HabitStats.summarize(a, dates, today, 30),
                year = HabitStats.summarize(a, dates, today, yearDays).cells,
                strength = HabitAnalytics.strength(a, dates, maxOf(a.startDate, today.minusDays(400)), today).takeLast(90),
                weekdays = HabitAnalytics.weekdayRates(a, dates, today),
                week = HabitAnalytics.weekProgress(a, dates, today),
                doneDates = dates,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun load(activityId: Long) { id.value = activityId }

    fun toggle(date: LocalDate) {
        viewModelScope.launch {
            val ui = ui.filterNotNull().first()
            // Only days the habit existed and that have happened can be ticked.
            if (date < ui.activity.startDate || date > ui.today) return@launch
            val isDone = date in ui.doneDates
            // Faint cells mean "not scheduled": they can be cleared but not ticked.
            if (!isDone && !ui.activity.occursOn(date)) return@launch
            planner.setStatus(ui.activity.id, date, if (isDone) null else OccurrenceStatus.DONE, clock.instant())
        }
    }
}
