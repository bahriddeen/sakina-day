package uz.sakina.focus.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import uz.sakina.focus.FocusMode
import uz.sakina.focus.FocusSettings
import uz.sakina.focus.FocusTimer
import uz.sakina.focus.data.FocusRepository
import uz.sakina.focus.data.FocusSession
import uz.sakina.focus.platform.FocusController
import uz.sakina.sound.UiSound
import uz.sakina.sound.UiSounds

@Serializable data object FocusRoute
@Serializable data object FocusSettingsRoute

data class FocusUi(
    val timer: FocusTimer,
    val settings: FocusSettings,
    val now: Instant,
    val zone: ZoneId,
    val today: LocalDate,
    /** Today's sessions, newest first. */
    val todaySessions: List<FocusSession>,
    /** Focus minutes per day for the last 7 days, oldest first. */
    val week: List<Pair<LocalDate, Int>>,
    val recentLabels: List<String>,
) {
    val remaining: Duration get() = when (val t = timer) {
        // Never more than the session's length: a tick from just before Start would otherwise read 25:01.
        is FocusTimer.Running -> minOf(t.remainingAt(now), Duration.ofMillis(t.plannedMs))
        is FocusTimer.Paused -> Duration.ofMillis(t.remainingMs)
        is FocusTimer.Idle -> settings.durationOf(t.mode)
    }

    /** 0..1 of the current session still to go (1 when idle). */
    val fractionLeft: Float get() = when (val t = timer) {
        is FocusTimer.Running -> (remaining.toMillis().toFloat() / t.plannedMs).coerceIn(0f, 1f)
        is FocusTimer.Paused -> (t.remainingMs.toFloat() / t.plannedMs).coerceIn(0f, 1f)
        is FocusTimer.Idle -> 1f
    }

    val completedToday: Int get() = todaySessions.count { it.completed && it.session.mode == FocusMode.FOCUS }
    val focusMinutesToday: Int get() = (todaySessions.filter { it.session.mode == FocusMode.FOCUS }.sumOf { it.session.focusedMs } / 60_000).toInt()
}

@HiltViewModel
class FocusViewModel @Inject constructor(
    private val repo: FocusRepository,
    private val controller: FocusController,
    private val dayState: uz.sakina.ui.state.DayStateSource,
    private val clock: Clock,
    private val sounds: UiSounds = UiSounds.None,
) : ViewModel() {
    private val _label = MutableStateFlow("")
    val label: StateFlow<String> = _label.asStateFlow()

    /**
     * Ticks whenever the time shown changes: on the running timer's own seconds (so 25:00 turns to 24:59 exactly one
     * second after Start), otherwise on the clock's seconds. The time shown is always derived from timestamps.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val ticks: Flow<Instant> = repo.timer.flatMapLatest { timer ->
        flow {
            while (true) {
                val now = clock.instant()
                emit(now)
                delay(
                    if (timer is FocusTimer.Running) msUntilShownSecondChanges(Duration.between(now, timer.endsAt).toMillis().coerceAtLeast(0))
                    else 1000 - now.toEpochMilli() % 1000,
                )
            }
        }
    }

    // The app's day and timezone; the 7-day window moves on at the app's midnight while the screen is open.
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val ui: StateFlow<FocusUi?> = dayState.day.flatMapLatest { day ->
        combine(
            repo.timer, repo.settings, ticks, repo.sessionsSince(day.today.minusDays(6).atStartOfDay(day.zone).toInstant()), repo.recentLabels,
        ) { timer, settings, tick, sessions, labels ->
        // The clock right now, not the last tick: when Start or Resume changes the timer mid-second, the time
        // shown is worked out from the moment it changed.
        val now = maxOf(tick, clock.instant())
        val zone = day.zone
        val today = now.atZone(zone).toLocalDate()
        val byDay = sessions.filter { it.session.mode == FocusMode.FOCUS }
            .groupBy { it.session.startedAt.atZone(zone).toLocalDate() }
            .mapValues { (_, v) -> (v.sumOf { it.session.focusedMs } / 60_000).toInt() }
        FocusUi(
            timer = timer,
            settings = settings,
            now = now,
            zone = zone,
            today = today,
            todaySessions = sessions.filter { it.session.startedAt.atZone(zone).toLocalDate() == today }.sortedByDescending { it.session.startedAt },
            week = (6 downTo 0).map { today.minusDays(it.toLong()).let { d -> d to (byDay[d] ?: 0) } },
            recentLabels = labels,
        )
        }
    }.onEach { u ->
        // Runs only while the screen collects: if the deadline passes on screen (alarm late or not yet delivered),
        // finish now instead of showing 00:00.
        val t = u.timer
        if (t is FocusTimer.Running && u.now >= t.endsAt && reconciledFor != t.endsAt) {
            reconciledFor = t.endsAt
            viewModelScope.launch { controller.onDeadline() }
        }
        if (t is FocusTimer.Running && _label.value.isEmpty() && t.label != null) _label.value = t.label
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var reconciledFor: Instant? = null

    init {
        // Catch up right away if the deadline passed while the app was closed.
        viewModelScope.launch { controller.onDeadline() }
    }

    fun setLabel(text: String) { _label.value = text.take(MAX_LABEL) }

    fun primary() = viewModelScope.launch {
        when (repo.currentTimer()) {
            is FocusTimer.Idle -> { sounds.play(UiSound.SESSION_START); controller.start(_label.value) }
            is FocusTimer.Running -> controller.pause()
            is FocusTimer.Paused -> { sounds.play(UiSound.SESSION_START); controller.resume() }
        }
    }

    // Ending a session by hand has its own sound; a session that runs out alerts through its notification instead.
    fun reset() = viewModelScope.launch {
        if (repo.currentTimer() !is FocusTimer.Idle) sounds.play(UiSound.SESSION_END)
        controller.reset()
    }
    fun skip() = viewModelScope.launch {
        if (repo.currentTimer() !is FocusTimer.Idle) sounds.play(UiSound.SESSION_END)
        controller.skip()
    }
    fun select(mode: FocusMode) = viewModelScope.launch { controller.select(mode) }

    companion object { const val MAX_LABEL = 60 }
}

@HiltViewModel
class FocusSettingsViewModel @Inject constructor(
    repo: FocusRepository,
    private val controller: FocusController,
) : ViewModel() {
    val settings: StateFlow<FocusSettings?> = repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun update(change: (FocusSettings) -> FocusSettings) = viewModelScope.launch {
        val current = settings.value ?: return@launch
        controller.saveSettings(change(current))
    }
}

/** A few milliseconds past the change, so the redraw lands on the new second rather than just before it. */
const val TICK_SLACK_MS = 2L

/** How long until a countdown showing [remainingMs] (rounded up to the second) shows the next second down. */
fun msUntilShownSecondChanges(remainingMs: Long): Long = (remainingMs % 1000).let { if (it == 0L) 1000 else it } + TICK_SLACK_MS
