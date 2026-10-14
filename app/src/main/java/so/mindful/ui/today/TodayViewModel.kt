package so.mindful.ui.today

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
import so.mindful.data.PlannerRepository
import so.mindful.planner.DayPlan
import so.mindful.planner.DayPlanner
import so.mindful.planner.OccurrenceStatus
import so.mindful.planner.PlannedTask
import so.mindful.prayer.Prayer
import so.mindful.sound.DoneSound
import so.mindful.ui.state.DayState
import so.mindful.ui.state.DayStateSource
import so.mindful.ui.state.UndoBus
import so.mindful.ui.settings.ZoneSource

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

    fun skip(task: PlannedTask) = setStatus(task, OccurrenceStatus.SKIPPED)

    fun setStatus(task: PlannedTask, status: OccurrenceStatus?) {
        viewModelScope.launch { planner.setStatus(task.activity.id, task.date, status, clock.instant()) }
    }

    /** Persists the order of one prayer block's anchored tasks for the shown day. */
    fun reorder(orderedActivityIds: List<Long>) {
        viewModelScope.launch { planner.reorder(loaded().day, orderedActivityIds) }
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
