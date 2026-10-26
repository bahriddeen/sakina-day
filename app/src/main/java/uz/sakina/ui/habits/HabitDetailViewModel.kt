package uz.sakina.ui.habits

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
import uz.sakina.data.PlannerRepository
import uz.sakina.planner.Activity
import uz.sakina.planner.HabitAnalytics
import uz.sakina.planner.HabitCell
import uz.sakina.planner.HabitDays
import uz.sakina.data.DayNote
import uz.sakina.data.NoteRepository
import uz.sakina.data.db.NoteOwner
import kotlinx.coroutines.flow.flowOf
import uz.sakina.planner.HabitSeries
import uz.sakina.planner.HabitStats
import uz.sakina.planner.HabitSummary
import uz.sakina.planner.WeekProgress
import uz.sakina.sound.UiSound
import uz.sakina.sound.UiSounds
import uz.sakina.ui.state.DayStateSource

data class HabitDetailUi(
    val activity: Activity,
    val today: LocalDate,
    /** Current/best streak and the 30-day completion %. */
    val summary: HabitSummary,
    /** Up to a year of days, starting on the first day of the week so the heatmap columns are whole weeks. */
    val year: List<HabitCell>,
    /** Strength 0..1 for the last 90 days. */
    val strength: List<Pair<LocalDate, Double>>,
    /** Success rate per ISO weekday over 90 days; null when that weekday never came up. */
    val weekdays: Map<Int, Double?>,
    val week: WeekProgress,
    val doneDates: Set<LocalDate>,
    /** Ended; the page offers Restart instead of Stop. */
    val stopped: Boolean = false,
    /** Last day of the habit when one is set (stopped, stopping tonight, or an "until" date). */
    val endsOn: LocalDate? = null,
    val weekStart: DayOfWeek = DayOfWeek.MONDAY,
    /** Quit habits: days marked as slips. */
    val slips: Set<LocalDate> = emptySet(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HabitDetailViewModel @Inject constructor(
    private val planner: PlannerRepository,
    dayState: DayStateSource,
    private val clock: Clock,
    private val noteRepo: NoteRepository,
    private val sounds: UiSounds = UiSounds.None,
) : ViewModel() {
    private val id = MutableStateFlow<Long?>(null)

    /** Null while loading; [Loaded.ui] is null when the habit no longer exists. */
    private data class Loaded(val ui: HabitDetailUi?, val series: HabitSeries? = null)

    private val loaded: StateFlow<Loaded?> = id.filterNotNull().flatMapLatest { activityId ->
        combine(
            dayState.state.map { it.today to it.settings.weekStart.day }.distinctUntilChanged(),
            planner.observeActivities(),
            planner.observeAllDone(),
            planner.observeAllSkipped(),
            planner.observeAllSlipped(),
        ) { (today, weekStart), activities, done, skips, slipList ->
            val opened = activities.firstOrNull { it.id == activityId } ?: return@combine Loaded(null)
            // The whole habit, including parts from before a "from this day on" schedule change.
            val series = HabitSeries(activities.filter { it.seriesKey == opened.seriesKey })
            val ids = series.members.map { it.id }.toSet()
            val skipped = skips.filter { it.activityId in ids }.map { it.date }.toSet()
            val slips = slipList.filter { it.activityId in ids }.map { it.date }.toSet()
            val a = series.current
            // For quit habits the "done" days are the clean ones.
            val dates = HabitDays.good(series, a.kind, done.filter { it.activityId in ids }.map { it.date }.toSet(), slips, skipped, today)
            // Whole weeks, so the heatmap's columns start on the user's first day of the week.
            val firstDay = today.minusDays(364).with(TemporalAdjusters.previousOrSame(weekStart))
            val yearDays = (today.toEpochDay() - firstDay.toEpochDay() + 1).toInt()
            Loaded(
                HabitDetailUi(
                    activity = a,
                    today = today,
                    summary = HabitStats.summarize(a, dates, today, 30, skipped, schedule = series),
                    year = HabitStats.summarize(a, dates, today, yearDays, skipped, schedule = series).cells,
                    strength = HabitAnalytics.strength(series, dates, maxOf(series.startDate, today.minusDays(400)), today, skipped).takeLast(90),
                    weekdays = HabitAnalytics.weekdayRates(series, dates, today, skipped = skipped),
                    week = HabitAnalytics.weekProgress(series, dates, today, skipped, weekStart),
                    doneDates = dates,
                    stopped = series.isStopped(today),
                    endsOn = series.current.endDate,
                    weekStart = weekStart,
                    slips = slips,
                ),
                series,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** This habit's day notes, newest first (kept with the whole habit, across schedule changes). */
    val notes: StateFlow<List<DayNote>> = loaded.map { it?.series?.current?.seriesKey }.distinctUntilChanged()
        .flatMapLatest { key -> if (key == null) flowOf(emptyList()) else noteRepo.observe(NoteOwner.HABIT, key) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val ui: StateFlow<HabitDetailUi?> = loaded.map { it?.ui }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** True once the opened habit has been deleted (or never existed): the screen closes itself. */
    val missing: StateFlow<Boolean> = loaded.map { it != null && it.ui == null }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun load(activityId: Long) { id.value = activityId }

    fun saveNote(date: LocalDate, text: String) {
        viewModelScope.launch {
            val series = loaded.filterNotNull().first().series ?: return@launch
            noteRepo.save(NoteOwner.HABIT, series.current.seriesKey, date, text, clock.instant())
        }
    }

    /** Days in a row to aim for; null clears the goal. */
    fun setGoal(days: Int?) {
        viewModelScope.launch {
            val ui = loaded.filterNotNull().first().ui ?: return@launch
            planner.updateHabitLook(ui.activity.id) { it.copy(streakGoal = days) }
        }
    }

    fun stop() {
        viewModelScope.launch {
            val l = loaded.filterNotNull().first()
            val ui = l.ui ?: return@launch
            planner.stopHabit(ui.activity.id, ui.today)
        }
    }

    fun keepGoing() {
        viewModelScope.launch {
            val ui = loaded.filterNotNull().first().ui ?: return@launch
            planner.keepHabitGoing(ui.activity.id, ui.today)
        }
    }

    fun restart() {
        viewModelScope.launch {
            val l = loaded.filterNotNull().first()
            val ui = l.ui ?: return@launch
            planner.restartHabit(ui.activity.id, ui.today)
        }
    }

    fun toggle(date: LocalDate) {
        viewModelScope.launch {
            val l = loaded.filterNotNull().first()
            val ui = l.ui ?: return@launch
            if (toggleHabitDay(planner, l.series!!, date, ui.today, date in ui.doneDates, clock, date in ui.slips)) sounds.play(UiSound.DONE)
        }
    }
}
