@file:UseSerializers(InstantSerializer::class)

package uz.sakina.alarm

import java.time.Duration
import java.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import uz.sakina.util.InstantSerializer

/**
 * RINGING: on the screen, with sound. SNOOZED, PAUSED: quiet until [RingSession.until]; a pause is a hard alarm's rest
 * between rings. WAITING: the tasks are done and "Are you up?" comes at `until`; CHECKING: it is asking. QUEUED: waits
 * for the alarm in front to end.
 */
@Serializable enum class RingPhase { RINGING, SNOOZED, PAUSED, WAITING, CHECKING, QUEUED }

/**
 * One alarm that has gone off and isn't over. It carries its own copy of the alarm and the codes it needs, so an edit,
 * an import or a locked database can't change it. [since] is when the phase began, [rungMs] the ringing before that,
 * [aliveAt] the last moment it was known to be going, and [pending] the tasks left.
 */
@Serializable
data class RingSession(
    val alarm: Alarm,
    val codes: Map<Long, String> = emptyMap(),
    val at: Instant,
    val phase: RingPhase,
    val since: Instant,
    val until: Instant? = null,
    val rungMs: Long = 0,
    val snoozes: Int = 0,
    val pending: List<AlarmTask> = emptyList(),
    val taskOpenedAt: Instant? = null,
    val aliveAt: Instant = since,
    val test: Boolean = false,
)

@Serializable
data class RingState(val sessions: List<RingSession> = emptyList()) {
    /** The one on the screen, if any. */
    val front: RingSession? get() = sessions.firstOrNull { it.phase == RingPhase.RINGING || it.phase == RingPhase.CHECKING }

    /** When something happens next by itself. A check that is due waits for the alarm in front, so it doesn't count then. */
    val nextWake: Instant? get() = sessions
        .filter { it.phase != RingPhase.WAITING || front == null }
        .mapNotNull { it.until }
        .minOrNull()
}

/** The new state, and the alarms nobody answered. */
data class RingOutcome(val state: RingState, val missed: List<RingSession> = emptyList())

/**
 * The rules of ringing (docs/superpowers/specs/2026-11-29-alarm-design.md). Pure: every action and every moment that
 * passes is one function from state to state. A call that doesn't apply returns the state unchanged.
 */
object RingEngine {
    private val ORDINARY_RING: Duration = Duration.ofMinutes(15)
    private val HARD_RING: Duration = Duration.ofMinutes(20)
    private val PAUSE: Duration = Duration.ofMinutes(5)
    private val RING_ALTOGETHER: Duration = Duration.ofMinutes(60)
    private val RESUME_WITHIN: Duration = Duration.ofMinutes(60)
    private val WAY_OUT_AFTER: Duration = Duration.ofMinutes(2)
    /** A clock change smaller than this is the network keeping time, not someone moving it. */
    private val CLOCK_JUMP: Duration = Duration.ofMinutes(2)
    val CHECK_FOR: Duration = Duration.ofSeconds(100)

    // --- What people and alarms do ----------------------------------------------------------------------------

    fun fire(state: RingState, alarm: Alarm, codes: Map<Long, String>, at: Instant, now: Instant, test: Boolean = false): RingState {
        val running = state.sessions.firstOrNull { it.alarm.id == alarm.id }
        if (running != null && (test || !running.test)) return state
        val session = RingSession(
            alarm = alarm, codes = codes, at = at, phase = RingPhase.QUEUED, since = now,
            pending = if (alarm.isHard) alarm.tasks else emptyList(), test = test,
        )
        return RingState(state.sessions.filter { it !== running } + session).promote(now)
    }

    /** Snoozes left on a hard alarm; null when there is no limit. */
    fun snoozesLeft(s: RingSession): Int? = if (s.alarm.isHard) (s.alarm.snoozeLimit - s.snoozes).coerceAtLeast(0) else null

    fun canSnooze(s: RingSession): Boolean = s.alarm.snooze && snoozesLeft(s) != 0

    fun snooze(state: RingState, alarmId: Long, now: Instant): RingState = state.change(alarmId, now) { s ->
        if (s.phase != RingPhase.RINGING || !canSnooze(s)) s
        // Someone is there, so an ordinary alarm's hour starts over; a hard one's doesn't.
        else s.snoozed(now).let { if (s.alarm.isHard) it else it.copy(rungMs = 0) }
    }

    /** Ends a ring with nothing left to do. A hard alarm then waits to ask "Are you up?". */
    fun stop(state: RingState, alarmId: Long, now: Instant): RingState = state.change(alarmId, now) { s ->
        if (s.phase != RingPhase.RINGING || s.pending.isNotEmpty()) s else s.stopped(now)
    }

    /** A task page is on the screen: the way out counts from the first one of a ring. */
    fun openTask(state: RingState, alarmId: Long, now: Instant): RingState = state.change(alarmId, now) { s ->
        if (s.phase != RingPhase.RINGING || s.taskOpenedAt != null || s.pending.isEmpty()) s else s.copy(taskOpenedAt = now)
    }

    /** The current task is done. [left]: how many the page saw, so a task finished twice counts once. */
    fun finishTask(state: RingState, alarmId: Long, now: Instant, left: Int? = null): RingState = state.change(alarmId, now) { s ->
        if (s.phase != RingPhase.RINGING || s.pending.isEmpty() || (left != null && left != s.pending.size)) return@change s
        val rest = s.copy(pending = s.pending.drop(1))
        if (rest.pending.isEmpty()) rest.stopped(now) else rest
    }

    /** [task] can't run here (no camera, no sensor, no code left): the same math as the way out takes its place. */
    fun replaceTask(state: RingState, alarmId: Long, task: AlarmTask, now: Instant): RingState = state.change(alarmId, now) { s ->
        if (s.phase != RingPhase.RINGING || s.pending.firstOrNull() != task) s
        else s.copy(pending = listOf(wayOut(s)) + s.pending.drop(1))
    }

    fun wayOutOpen(s: RingSession, now: Instant): Boolean {
        val task = s.pending.firstOrNull() ?: return false
        val opened = s.taskOpenedAt ?: return false
        val easier = task is AlarmTask.Math && task.level != MathLevel.HARD
        return s.phase == RingPhase.RINGING && !easier && !now.isBefore(opened.plus(WAY_OUT_AFTER))
    }

    fun takeWayOut(state: RingState, alarmId: Long, now: Instant): RingState = state.change(alarmId, now) { s ->
        if (wayOutOpen(s, now)) s.copy(pending = listOf(wayOut(s))) else s
    }

    /** "Start tasks" on a snoozed or paused alarm's notification. */
    fun startEarly(state: RingState, alarmId: Long, now: Instant): RingState {
        if (state.front != null) return state
        return state.change(alarmId, now) { s ->
            if (s.phase == RingPhase.SNOOZED || s.phase == RingPhase.PAUSED) s.ringing(now) else s
        }
    }

    fun confirmUp(state: RingState, alarmId: Long, now: Instant): RingState = state.change(alarmId, now) { s ->
        if (s.phase == RingPhase.CHECKING) null else s
    }

    fun endTest(state: RingState, alarmId: Long, now: Instant): RingState = state.change(alarmId, now) { s -> if (s.test) null else s }

    /** The alarm was switched off, edited or deleted, or its snooze dismissed. A hard one goes on. */
    fun endAlarm(state: RingState, alarmId: Long, now: Instant): RingState =
        state.change(alarmId, now) { s -> if (s.alarm.isHard && !s.test) s else null }

    /** A hard alarm that is ringing, snoozed or waiting can't be switched off, edited or deleted. */
    fun locked(state: RingState, alarmId: Long): Boolean = state.sessions.any { it.alarm.id == alarmId && it.alarm.isHard && !it.test }

    // --- Time passing -----------------------------------------------------------------------------------------

    /**
     * Everything that is due at [now]. A ring that was last alive long before or after [now] is one whose clock was
     * moved (this can run before Android announces it): the jump isn't ringing, so it doesn't use up the hour.
     */
    fun tick(state: RingState, now: Instant): RingOutcome = each(state, now) { s ->
        val due = s.until != null && !now.isBefore(s.until)
        when {
            s.phase == RingPhase.RINGING && s.jumped(now) -> s.rebased(now)
            !due -> s
            s.phase == RingPhase.SNOOZED || s.phase == RingPhase.PAUSED -> s.queued(now)
            s.phase == RingPhase.CHECKING -> s.unanswered(now)
            s.phase == RingPhase.RINGING -> s.leftAlone(now)
            else -> s
        }
    }

    /**
     * A ring whose clock was moved goes on from [now]. Taken before anything else that reads the time: noting that it is
     * alive, or counting how long it rang, would otherwise take the jump for ringing.
     */
    fun noticeJump(state: RingState, now: Instant): RingState =
        RingState(state.sessions.map { if (it.phase == RingPhase.RINGING && it.jumped(now)) it.rebased(now) else it })

    /** Still going: called now and then while something is in front, so a restart knows when it stopped. */
    fun alive(state: RingState, now: Instant): RingState = RingState(
        state.sessions.map { if (it.phase == RingPhase.RINGING || it.phase == RingPhase.CHECKING || it.phase == RingPhase.QUEUED) it.copy(aliveAt = now) else it },
    )

    /** The phone (or the app) is back: what was going carries on if it stopped at most an hour ago. */
    fun resume(state: RingState, now: Instant): RingOutcome = each(state, now) { s ->
        val stopped = when (s.phase) {
            RingPhase.RINGING, RingPhase.QUEUED -> s.aliveAt
            else -> s.until ?: s.aliveAt
        }
        when {
            s.test -> null
            now.isAfter(stopped.plus(RESUME_WITHIN)) -> null
            s.phase == RingPhase.RINGING -> s.copy(rungMs = s.rungMs + between(s.since, s.aliveAt), since = now).queued(now)
            s.phase == RingPhase.CHECKING -> s.copy(pending = s.allTasks()).queued(now)
            s.phase == RingPhase.QUEUED -> s.copy(aliveAt = now)
            (s.phase == RingPhase.SNOOZED || s.phase == RingPhase.PAUSED) && !now.isBefore(s.until) -> s.queued(now)
            else -> s
        }
    }

    /** The clock was moved: a quiet spell never gets longer than it was, and a jump isn't counted as ringing. */
    fun clockChanged(state: RingState, now: Instant): RingState = RingState(
        state.sessions.map { s ->
            when (s.phase) {
                RingPhase.SNOOZED -> s.atMost(now, Duration.ofMinutes(s.alarm.snoozeMin.toLong()))
                RingPhase.PAUSED -> s.atMost(now, PAUSE)
                RingPhase.WAITING -> s.atMost(now, Duration.ofMinutes(s.alarm.checkMin.toLong()))
                RingPhase.CHECKING -> s.atMost(now, CHECK_FOR)
                RingPhase.RINGING -> if (s.jumped(now)) s.rebased(now) else s
                RingPhase.QUEUED -> s.copy(aliveAt = now)
            }
        },
    )

    // --- Steps ------------------------------------------------------------------------------------------------

    private fun wayOut(s: RingSession) = AlarmTask.Math(MathLevel.MEDIUM, s.alarm.wayOut)

    private fun RingSession.allTasks() = if (alarm.isHard) alarm.tasks else emptyList()

    private fun RingSession.ringing(now: Instant): RingSession {
        val limit = if (alarm.isHard) HARD_RING else ORDINARY_RING
        val left = RING_ALTOGETHER.minusMillis(rungMs)
        return copy(phase = RingPhase.RINGING, since = now, until = now.plus(minOf(limit, left)), taskOpenedAt = null, aliveAt = now)
    }

    private fun RingSession.queued(now: Instant) = copy(phase = RingPhase.QUEUED, until = null, aliveAt = now)

    private fun RingSession.snoozed(now: Instant) = copy(
        phase = RingPhase.SNOOZED, rungMs = rungMs + between(since, now), since = now,
        until = now.plus(Duration.ofMinutes(alarm.snoozeMin.toLong())), snoozes = snoozes + 1,
    )

    private fun RingSession.stopped(now: Instant): RingSession? =
        if (!alarm.isHard || alarm.checkMin == 0) null
        else copy(
            phase = RingPhase.WAITING, rungMs = rungMs + between(since, now), since = now,
            until = now.plus(Duration.ofMinutes(alarm.checkMin.toLong())),
        )

    private fun RingSession.unanswered(now: Instant) = copy(pending = allTasks()).ringing(now)

    private fun RingSession.leftAlone(now: Instant): RingSession? {
        val rung = rungMs + between(since, now)
        return when {
            test || rung >= RING_ALTOGETHER.toMillis() -> null
            alarm.isHard -> copy(phase = RingPhase.PAUSED, rungMs = rung, since = now, until = now.plus(PAUSE))
            canSnooze(this) -> snoozed(now)
            else -> null
        }
    }

    private fun RingSession.jumped(now: Instant): Boolean = now.isBefore(aliveAt.minus(CLOCK_JUMP)) || now.isAfter(aliveAt.plus(CLOCK_JUMP))

    /** The same ring on the moved clock: what it rang so far counts, and the way out's two minutes go on. */
    private fun RingSession.rebased(now: Instant): RingSession {
        val opened = taskOpenedAt?.let { now.minus(Duration.between(it, aliveAt)) }
        return copy(rungMs = rungMs + between(since, aliveAt)).ringing(now).copy(taskOpenedAt = opened)
    }

    private fun RingSession.atMost(now: Instant, length: Duration): RingSession {
        val latest = now.plus(length)
        return if (until != null && until.isAfter(latest)) copy(until = latest) else this
    }

    private fun between(from: Instant, to: Instant): Long = Duration.between(from, to).toMillis().coerceAtLeast(0)

    /** Nothing in front: the next one waiting its turn rings, or else a check that is due asks. */
    private fun RingState.promote(now: Instant): RingState {
        if (front != null) return this
        val next = sessions.firstOrNull { it.phase == RingPhase.QUEUED }
            ?: sessions.filter { it.phase == RingPhase.WAITING && !now.isBefore(it.until) }.minByOrNull { it.until!! }
            ?: return this
        val started = if (next.phase == RingPhase.QUEUED) next.ringing(now)
        else next.copy(phase = RingPhase.CHECKING, since = now, until = now.plus(CHECK_FOR), aliveAt = now)
        return RingState(sessions.map { if (it === next) started else it })
    }

    private fun RingState.change(alarmId: Long, now: Instant, step: (RingSession) -> RingSession?): RingState {
        val s = sessions.firstOrNull { it.alarm.id == alarmId } ?: return this
        val changed = step(s)
        if (changed == s) return this
        return RingState(sessions.mapNotNull { if (it === s) changed else it }).promote(now)
    }

    private fun each(state: RingState, now: Instant, step: (RingSession) -> RingSession?): RingOutcome {
        val missed = mutableListOf<RingSession>()
        val left = state.sessions.mapNotNull { s -> step(s).also { if (it == null && !s.test) missed += s } }
        return RingOutcome(RingState(left).promote(now), missed)
    }
}
