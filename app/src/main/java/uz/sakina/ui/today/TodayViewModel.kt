package uz.sakina.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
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
import uz.sakina.planner.Anchor
import uz.sakina.planner.DayPlan
import uz.sakina.planner.DayPlanner
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.PlannedTask
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.Prayer
import uz.sakina.qazo.data.QazoRepository
import uz.sakina.sound.DoneSound
import uz.sakina.ui.state.DayState
import uz.sakina.ui.state.DayStateSource
import uz.sakina.ui.state.UndoBus
import uz.sakina.ui.settings.ZoneSource

data class TodayUi(
    val state: DayState,
    val day: LocalDate,
    val isToday: Boolean,
    val plan: DayPlan,
    val prayed: Set<Prayer>,
    /** The phone's timezone id when it differs from the saved location's (e.g. while travelling), else null. */
    val phoneZoneDiffers: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodayViewModel @Inject constructor(
    private val planner: PlannerRepository,
    dayStateSource: DayStateSource,
    private val clock: Clock,
    private val undo: UndoBus,
    private val phoneZone: ZoneSource,
    qazo: QazoRepository,
    private val doneSound: DoneSound = DoneSound.None,
) : ViewModel() {

    private val selected = MutableStateFlow<LocalDate?>(null)
    private var inFlightDelete: Deferred<PlannerRepository.ActivitySnapshot?>? = null

    /** A deleted activity that can still be restored (shown as "Task deleted · Undo"). */
    val pendingUndo: StateFlow<PlannerRepository.ActivitySnapshot?> = undo.pending

    private val state = dayStateSource.state
    private val day = combine(state.map { it.today }.distinctUntilChanged(), selected) { today, sel -> sel ?: today }
        .distinctUntilChanged()

    val ui: StateFlow<TodayUi?> = day.flatMapLatest { d ->
        combine(
            state,
            planner.observeActivities(),
            planner.observeOverrides(d.minusDays(7), d.plusDays(7)),
            planner.observePrayerLog(d, d),
        ) { s, activities, overrides, log ->
            TodayUi(
                state = s,
                day = d,
                isToday = d == s.today,
                plan = DayPlanner.plan(d, s.schedule(d), s.zone, activities, overrides),
                prayed = log.map { it.prayer }.toSet(),
                phoneZoneDiffers = phoneZone.current().id.takeIf { s.hasLocation && it != s.settings.timezone },
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Qazo prayers still to make up, for the dial's shortcut; null until Qazo is set up. */
    val qazoLeft: StateFlow<Int?> = qazo.observe().map { if (it.started) it.totalRemaining else null }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectDate(date: LocalDate?) {
        selected.value = date
    }

    /** The loaded state; actions wait for it instead of being dropped before the first emission. */
    private suspend fun loaded(): TodayUi = ui.filterNotNull().first()

    fun togglePrayer(prayer: Prayer) {
        viewModelScope.launch {
            val ui = loaded()
            val prayed = prayer !in ui.prayed
            if (prayed) doneSound.play()
            planner.setPrayed(ui.day, prayer, prayed, clock.instant())
        }
    }

    fun setDone(task: PlannedTask, done: Boolean) {
        if (done) doneSound.play()
        setStatus(task, if (done) OccurrenceStatus.DONE else null)
    }

    /** Adds [s] as a one-time task on the shown day, named [title] in the app's language. */
    fun addSuggestion(s: TodaySuggestion, title: String) {
        viewModelScope.launch {
            val day = loaded().day
            planner.saveActivity(
                Activity(
                    id = 0, title = title, category = s.category, anchor = Anchor.AfterPrayer(s.prayer), durationMin = s.durationMin,
                    rule = RecurrenceRule.Once(day), startDate = day, endDate = null, sortOrder = planner.nextSortOrder(), createdAt = clock.instant(),
                    trackHabit = false,
                ),
            )
        }
    }

    fun skip(task: PlannedTask) = setStatus(task, OccurrenceStatus.SKIPPED)

    fun setStatus(task: PlannedTask, status: OccurrenceStatus?) {
        viewModelScope.launch { planner.setStatus(task.activity.id, task.date, status, clock.instant()) }
    }

    fun delete(activityId: Long) {
        inFlightDelete = viewModelScope.async { planner.deleteWithSnapshot(activityId)?.also(undo::post) }
    }

    /** Waits for a delete still being written, so an instant Undo is never lost. */
    fun undoDelete(): Job {
        val inFlight = inFlightDelete
        inFlightDelete = null
        return viewModelScope.launch {
            inFlight?.await()
            undo.take()?.let { planner.restoreActivity(it) }
        }
    }

    fun dismissUndo() = undo.dismiss()
}
