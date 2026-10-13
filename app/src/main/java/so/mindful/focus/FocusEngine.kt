package so.mindful.focus

import java.time.Duration
import java.time.Instant

enum class FocusMode { FOCUS, SHORT_BREAK, LONG_BREAK }

/** Pomodoro preferences. Defaults are the classic technique (and the reference app's): 25/5/15, long break every 4. */
data class FocusSettings(
    val focusMin: Int = 25,
    val shortBreakMin: Int = 5,
    val longBreakMin: Int = 15,
    val roundsUntilLongBreak: Int = 4,
    val dailyGoal: Int = 8,
    val autoStartBreaks: Boolean = false,
    val autoStartFocus: Boolean = false,
    val sound: Boolean = true,
    val vibrate: Boolean = true,
    val keepScreenOn: Boolean = true,
) {
    fun durationOf(mode: FocusMode): Duration = Duration.ofMinutes(
        when (mode) {
            FocusMode.FOCUS -> focusMin
            FocusMode.SHORT_BREAK -> shortBreakMin
            FocusMode.LONG_BREAK -> longBreakMin
        }.toLong(),
    )

    fun sanitized() = copy(
        focusMin = focusMin.coerceIn(1, MAX_MINUTES),
        shortBreakMin = shortBreakMin.coerceIn(1, MAX_MINUTES),
        longBreakMin = longBreakMin.coerceIn(1, MAX_MINUTES),
        roundsUntilLongBreak = roundsUntilLongBreak.coerceIn(1, MAX_ROUNDS),
        dailyGoal = dailyGoal.coerceIn(1, MAX_GOAL),
    )

    companion object {
        const val MAX_MINUTES = 180
        const val MAX_ROUNDS = 12
        const val MAX_GOAL = 24
    }
}

/** The timer. [round] = focus sessions finished in the current cycle (resets after a long break). */
sealed interface FocusTimer {
    val mode: FocusMode
    val round: Int

    data class Idle(override val mode: FocusMode, override val round: Int) : FocusTimer

    /** Remaining time is always `endsAt − now`: nothing ticks, so sleep, backgrounding or a killed process can't drift it. */
    data class Running(
        override val mode: FocusMode,
        override val round: Int,
        val startedAt: Instant,
        val endsAt: Instant,
        val plannedMs: Long,
        val label: String?,
    ) : FocusTimer {
        fun remainingAt(now: Instant): Duration = Duration.between(now, endsAt).coerceAtLeast(Duration.ZERO)
    }

    data class Paused(
        override val mode: FocusMode,
        override val round: Int,
        val startedAt: Instant,
        val remainingMs: Long,
        val plannedMs: Long,
        val label: String?,
    ) : FocusTimer
}

/** A session that ended, for history and statistics. Only [completed] focus sessions count towards the goal. */
data class FinishedSession(
    val mode: FocusMode,
    val startedAt: Instant,
    val endedAt: Instant,
    val plannedMs: Long,
    val focusedMs: Long,
    val completed: Boolean,
    val label: String?,
)

/** [ended]: a session ran to its end, so the user should be alerted. */
data class Transition(val timer: FocusTimer, val record: FinishedSession? = null, val ended: Boolean = false)

/**
 * Pure Pomodoro state machine, modelled on the reference app's `decide(state, event, settings, now)`:
 * every action takes the current instant, so the UI, the deadline alarm and the notification buttons
 * all run exactly the same logic. Actions that don't apply return the timer unchanged.
 */
object FocusEngine {
    /** Shorter stops are treated as a mis-tap and leave no history. */
    private val MIN_RECORDED: Duration = Duration.ofMinutes(1)

    fun start(timer: FocusTimer, settings: FocusSettings, now: Instant, label: String? = null): Transition {
        if (timer !is FocusTimer.Idle) return Transition(timer)
        return Transition(run(timer.mode, timer.round, settings, now, label.takeIf { timer.mode == FocusMode.FOCUS }))
    }

    fun pause(timer: FocusTimer, now: Instant, settings: FocusSettings = FocusSettings()): Transition {
        if (timer !is FocusTimer.Running) return Transition(timer)
        if (now >= timer.endsAt) return finish(timer, settings, now)
        return Transition(
            FocusTimer.Paused(timer.mode, timer.round, timer.startedAt, timer.remainingAt(now).toMillis(), timer.plannedMs, timer.label),
        )
    }

    fun resume(timer: FocusTimer, now: Instant): Transition {
        if (timer !is FocusTimer.Paused) return Transition(timer)
        return Transition(
            FocusTimer.Running(timer.mode, timer.round, timer.startedAt, now.plusMillis(timer.remainingMs), timer.plannedMs, timer.label),
        )
    }

    /** Stops the session and stays on the same mode. Time spent is kept as an unfinished session. */
    fun reset(timer: FocusTimer, now: Instant): Transition = when (timer) {
        is FocusTimer.Idle -> Transition(timer)
        is FocusTimer.Running, is FocusTimer.Paused -> Transition(FocusTimer.Idle(timer.mode, timer.round), stopped(timer, now))
    }

    /** Moves on to the next phase now, without counting the current one as done. */
    fun skip(timer: FocusTimer, settings: FocusSettings, now: Instant): Transition {
        val (mode, round) = next(timer.mode, timer.round, settings)
        return Transition(FocusTimer.Idle(mode, round), stopped(timer, now))
    }

    /** The deadline passed: record the session as completed at its deadline and set up (or auto-start) the next phase. */
    fun finish(timer: FocusTimer, settings: FocusSettings, now: Instant): Transition {
        if (timer !is FocusTimer.Running) return Transition(timer)
        val record = FinishedSession(timer.mode, timer.startedAt, timer.endsAt, timer.plannedMs, timer.plannedMs, completed = true, label = timer.label)
        val (mode, round) = next(timer.mode, timer.round, settings)
        val auto = if (mode == FocusMode.FOCUS) settings.autoStartFocus else settings.autoStartBreaks
        // A late finish (phone asleep, alarm delayed) starts the next phase now, not in the past.
        val label = timer.label.takeIf { mode == FocusMode.FOCUS }
        val nextTimer = if (auto) run(mode, round, settings, maxOf(now, timer.endsAt), label) else FocusTimer.Idle(mode, round)
        return Transition(nextTimer, record, ended = true)
    }

    /** Catches up after the app was closed or killed: finishes a timer whose deadline has passed. */
    fun reconcile(timer: FocusTimer, settings: FocusSettings, now: Instant): Transition =
        if (timer is FocusTimer.Running && now >= timer.endsAt) finish(timer, settings, now) else Transition(timer)

    fun select(timer: FocusTimer, mode: FocusMode): FocusTimer =
        if (timer is FocusTimer.Idle) timer.copy(mode = mode) else timer

    /** Focus → short break (or a long break every [FocusSettings.roundsUntilLongBreak]); breaks → focus. */
    fun next(mode: FocusMode, round: Int, settings: FocusSettings): Pair<FocusMode, Int> = when (mode) {
        FocusMode.FOCUS -> {
            val done = round + 1
            if (done >= settings.roundsUntilLongBreak) FocusMode.LONG_BREAK to done else FocusMode.SHORT_BREAK to done
        }
        FocusMode.SHORT_BREAK -> FocusMode.FOCUS to round
        FocusMode.LONG_BREAK -> FocusMode.FOCUS to 0
    }

    private fun run(mode: FocusMode, round: Int, settings: FocusSettings, now: Instant, label: String?): FocusTimer.Running {
        val planned = settings.durationOf(mode)
        return FocusTimer.Running(mode, round, now, now.plus(planned), planned.toMillis(), label?.trim()?.takeIf { it.isNotEmpty() })
    }

    private fun stopped(timer: FocusTimer, now: Instant): FinishedSession? {
        val (startedAt, planned, remaining, label) = when (timer) {
            is FocusTimer.Running -> Quad(timer.startedAt, timer.plannedMs, timer.remainingAt(now).toMillis(), timer.label)
            is FocusTimer.Paused -> Quad(timer.startedAt, timer.plannedMs, timer.remainingMs, timer.label)
            is FocusTimer.Idle -> return null
        }
        val spent = (planned - remaining).coerceAtLeast(0)
        if (spent < MIN_RECORDED.toMillis()) return null
        return FinishedSession(timer.mode, startedAt, now, planned, spent, completed = false, label = label)
    }

    private data class Quad(val startedAt: Instant, val planned: Long, val remaining: Long, val label: String?)
}
