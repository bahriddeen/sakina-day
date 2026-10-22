package uz.sakina.widget

import java.time.Instant
import java.time.ZoneId
import uz.sakina.focus.FinishedSession
import uz.sakina.focus.FocusMode
import uz.sakina.focus.FocusSettings
import uz.sakina.focus.FocusTimer

enum class FocusStatus { IDLE, RUNNING, PAUSED }

/** What the Pomodoro widget shows. */
data class FocusWidgetData(
    val status: FocusStatus,
    val mode: FocusMode,
    val remainingMs: Long,
    val plannedMs: Long,
    /** When a running session ends; null while idle or paused. */
    val endsAt: Instant?,
    val label: String?,
    /** The focus round this session is (or, in a break, the one after it), 1-based, of [rounds]. */
    val round: Int,
    val rounds: Int,
    /** Dots to fill: focus rounds done in this cycle, plus the current one while it runs or is paused. */
    val filledRounds: Int,
    val doneToday: Int,
    val goal: Int,
    val focusedTodayMs: Long,
    val zone: ZoneId,
) {
    /** Share of the session still to go: the ring, full before it starts. */
    val left: Float get() = if (plannedMs <= 0) 1f else (remainingMs.toFloat() / plannedMs).coerceIn(0f, 1f)
    val isBreak: Boolean get() = mode != FocusMode.FOCUS
}

object FocusWidgetModel {

    /** [today]: sessions finished since the app's midnight. */
    fun build(timer: FocusTimer, settings: FocusSettings, today: List<FinishedSession>, now: Instant, zone: ZoneId): FocusWidgetData {
        val planned = settings.durationOf(timer.mode).toMillis()
        val (status, remaining, plannedMs) = when (timer) {
            is FocusTimer.Idle -> Triple(FocusStatus.IDLE, planned, planned)
            is FocusTimer.Running -> Triple(FocusStatus.RUNNING, timer.remainingAt(now).toMillis(), timer.plannedMs)
            is FocusTimer.Paused -> Triple(FocusStatus.PAUSED, timer.remainingMs, timer.plannedMs)
        }
        val rounds = settings.roundsUntilLongBreak
        val focus = today.filter { it.mode == FocusMode.FOCUS }
        return FocusWidgetData(
            status = status,
            mode = timer.mode,
            remainingMs = remaining,
            plannedMs = plannedMs,
            endsAt = (timer as? FocusTimer.Running)?.endsAt,
            label = when (timer) {
                is FocusTimer.Running -> timer.label
                is FocusTimer.Paused -> timer.label
                is FocusTimer.Idle -> null
            },
            round = when (timer.mode) {
                FocusMode.FOCUS, FocusMode.SHORT_BREAK -> timer.round + 1
                FocusMode.LONG_BREAK -> 1
            }.coerceIn(1, rounds),
            rounds = rounds,
            filledRounds = (timer.round + if (timer.mode == FocusMode.FOCUS && status != FocusStatus.IDLE) 1 else 0).coerceAtMost(rounds),
            doneToday = focus.count { it.completed },
            goal = settings.dailyGoal,
            focusedTodayMs = focus.sumOf { it.focusedMs },
            zone = zone,
        )
    }
}
