package so.mindful.qazo.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import so.mindful.qazo.PeriodKind
import so.mindful.qazo.QazoEstimateResult
import so.mindful.qazo.QazoEstimator
import so.mindful.qazo.QazoMath
import so.mindful.qazo.QazoPeriod
import so.mindful.qazo.QazoPrayer
import so.mindful.qazo.QazoProfile
import so.mindful.qazo.data.QazoEntry
import so.mindful.qazo.data.QazoReminder
import so.mindful.qazo.data.QazoRepository
import so.mindful.qazo.data.QazoState
import so.mindful.qazo.data.QazoStats
import so.mindful.qazo.data.Recalc
import so.mindful.qazo.notify.QazoReminders

@Serializable data object QazoRoute
@Serializable data object QazoProfileRoute
@Serializable data object QazoSettingsRoute

data class QazoUi(
    val state: QazoState,
    val today: LocalDate,
    val zone: ZoneId,
    val todayDone: Int,
    /** Made up per day, last 7 days, oldest first. */
    val week: List<Pair<LocalDate, Int>>,
    val monthDone: Int,
    val recent: List<QazoEntry>,
) {
    val finishDate: LocalDate? get() = QazoMath.finishDate(state.totalRemaining, state.profile.dailyGoal, today)
    val progress: Float get() = state.totalMadeUp.let { done -> if (done + state.totalRemaining == 0) 0f else done.toFloat() / (done + state.totalRemaining) }
}

@HiltViewModel
class QazoViewModel @Inject constructor(private val repo: QazoRepository, private val clock: Clock) : ViewModel() {
    private val today = LocalDate.now(clock)
    private val since = minOf(today.minusDays(6), today.withDayOfMonth(1))

    val ui: StateFlow<QazoUi?> = combine(
        repo.observe(), repo.observeLogSince(since, clock.zone), repo.observeRecent(RECENT),
    ) { state, log, recent ->
        val zone = clock.zone
        QazoUi(
            state = state,
            today = today,
            zone = zone,
            todayDone = QazoStats.madeUpOn(log, zone, today),
            week = QazoStats.madeUpPerDay(log, zone, today, 7),
            monthDone = log.filter { it.kind == so.mindful.qazo.data.QazoLogKind.MADE_UP && !it.at.atZone(zone).toLocalDate().isBefore(today.withDayOfMonth(1)) }
                .sumOf { it.count },
            recent = recent,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Id of the last "made up" entry, for the snackbar's Undo. */
    private val _lastMadeUp = MutableStateFlow<Pair<Long, QazoPrayer>?>(null)
    val lastMadeUp: StateFlow<Pair<Long, QazoPrayer>?> = _lastMadeUp.asStateFlow()

    fun madeUp(prayer: QazoPrayer) = viewModelScope.launch {
        repo.madeUp(prayer, clock.instant())?.let { _lastMadeUp.value = it to prayer }
    }

    fun addMissed(prayer: QazoPrayer, count: Int) = viewModelScope.launch { repo.addMissed(prayer, count, clock.instant()) }
    fun setRemaining(prayer: QazoPrayer, remaining: Int) = viewModelScope.launch { repo.setRemaining(prayer, remaining) }
    fun undo(entryId: Long) = viewModelScope.launch {
        repo.undo(entryId)
        if (_lastMadeUp.value?.first == entryId) _lastMadeUp.value = null
    }
    fun consumeLastMadeUp() { _lastMadeUp.value = null }
    fun startManual() = viewModelScope.launch { repo.startManual() }

    private companion object { const val RECENT = 8 }
}

/** Draft of the profile form; the estimate is recomputed on every change so the user sees each line move. */
data class QazoProfileDraft(val profile: QazoProfile, val periods: List<QazoPeriod>) {
    fun estimate(today: LocalDate): QazoEstimateResult = QazoEstimator.estimate(profile, periods, today)
}

@HiltViewModel
class QazoProfileViewModel @Inject constructor(private val repo: QazoRepository, private val clock: Clock) : ViewModel() {
    val today: LocalDate = LocalDate.now(clock)
    private val _draft = MutableStateFlow<QazoProfileDraft?>(null)
    val draft: StateFlow<QazoProfileDraft?> = _draft.asStateFlow()

    /** True when counters already exist, so saving asks how to recalculate. */
    var started: Boolean = false
        private set

    init {
        viewModelScope.launch {
            val s = repo.observe().first()
            started = s.started && s.counts.isNotEmpty()
            // The steppers need a starting point; 15 is the common Hanafi age when no earlier signs appeared (see the hint).
            val puberty = s.profile.pubertyAge ?: 15
            _draft.value = QazoProfileDraft(s.profile.copy(pubertyAge = puberty, startAge = s.profile.startAge ?: puberty), s.periods)
        }
    }

    fun edit(change: (QazoProfile) -> QazoProfile) { _draft.value = _draft.value?.let { it.copy(profile = change(it.profile)) } }

    fun addPeriod(kind: PeriodKind, start: LocalDate, end: LocalDate) {
        val (a, b) = if (end.isBefore(start)) end to start else start to end
        _draft.value = _draft.value?.let { it.copy(periods = (it.periods + QazoPeriod(kind = kind, start = a, end = b)).sortedBy { p -> p.start }) }
    }

    fun removePeriod(period: QazoPeriod) { _draft.value = _draft.value?.let { it.copy(periods = it.periods - period) } }

    suspend fun save(recalc: Recalc): QazoEstimateResult {
        val d = _draft.value ?: return QazoEstimateResult.Invalid(emptySet())
        return repo.saveProfile(d.profile, d.periods, recalc, today)
    }
}

@HiltViewModel
class QazoSettingsViewModel @Inject constructor(
    private val repo: QazoRepository,
    private val reminders: QazoReminders,
) : ViewModel() {
    val state: StateFlow<QazoState?> = repo.observe().stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val reminderList: StateFlow<List<QazoReminder>> = repo.observeReminders().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val goal: StateFlow<Int?> = repo.observe().map { it.profile.dailyGoal }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setGoal(goal: Int) = viewModelScope.launch { repo.setDailyGoal(goal) }
    fun setIncludeWitr(include: Boolean) = viewModelScope.launch {
        val s = repo.observe().first()
        // Only the visible list changes; Witr's own counter is kept if it is switched back on.
        repo.saveProfileFlags(s.profile.copy(includeWitr = include))
    }
    fun addReminder(minuteOfDay: Int) = viewModelScope.launch { repo.addReminder(minuteOfDay); reminders.reschedule() }
    fun setReminderEnabled(id: Long, enabled: Boolean) = viewModelScope.launch { repo.setReminderEnabled(id, enabled); reminders.reschedule() }
    fun deleteReminder(id: Long) = viewModelScope.launch { repo.deleteReminder(id); reminders.reschedule() }
    fun reset() = viewModelScope.launch { repo.reset(); reminders.reschedule() }
}
