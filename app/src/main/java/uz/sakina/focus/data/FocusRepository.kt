package uz.sakina.focus.data

import androidx.room.withTransaction
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import uz.sakina.data.db.MindfulDatabase
import uz.sakina.focus.FinishedSession
import uz.sakina.focus.FocusMode
import uz.sakina.focus.FocusSettings
import uz.sakina.focus.FocusTimer
import uz.sakina.focus.Transition

data class FocusSession(val id: Long, val session: FinishedSession) {
    val completed: Boolean get() = session.completed
    val label: String? get() = session.label
}

/** Pomodoro storage: settings, the live timer and finished sessions. All changes to the timer go through [update]. */
@Singleton
class FocusRepository @Inject constructor(private val db: MindfulDatabase) {
    private val dao = db.focusDao()

    val settings: Flow<FocusSettings> = dao.observeSettings().map { it?.toDomain() ?: FocusSettings() }
    val timer: Flow<FocusTimer> = dao.observeState().map { it.toTimer() }
    val recentLabels: Flow<List<String>> = dao.observeRecentLabels(6)

    fun sessionsSince(from: Instant): Flow<List<FocusSession>> =
        dao.observeSessionsSince(from).map { list -> list.map { it.toDomain() } }

    suspend fun currentSettings(): FocusSettings = dao.getSettings()?.toDomain() ?: FocusSettings()

    suspend fun currentTimer(): FocusTimer = dao.getState().toTimer()

    /** Applies one engine step atomically (the UI, notification buttons and the deadline alarm may race). */
    suspend fun update(step: (FocusTimer, FocusSettings) -> Transition): Transition = db.withTransaction {
        val t = step(currentTimer(), currentSettings())
        dao.upsertState(t.timer.toEntity())
        t.record?.let { dao.insertSession(it.toEntity()) }
        t
    }

    suspend fun saveSettings(settings: FocusSettings) = dao.upsertSettings(settings.sanitized().toEntity())
}

private val DEFAULT_TIMER = FocusTimer.Idle(FocusMode.FOCUS, 0)

private fun FocusStateEntity?.toTimer(): FocusTimer {
    if (this == null) return DEFAULT_TIMER
    return when (status) {
        FocusStatus.IDLE -> FocusTimer.Idle(mode, round)
        FocusStatus.RUNNING ->
            if (startedAt != null && endsAt != null && plannedMs != null) FocusTimer.Running(mode, round, startedAt, endsAt, plannedMs, label)
            else FocusTimer.Idle(mode, round)
        FocusStatus.PAUSED ->
            if (startedAt != null && remainingMs != null && plannedMs != null) FocusTimer.Paused(mode, round, startedAt, remainingMs, plannedMs, label)
            else FocusTimer.Idle(mode, round)
    }
}

private fun FocusTimer.toEntity(): FocusStateEntity = when (this) {
    is FocusTimer.Idle -> FocusStateEntity(1, FocusStatus.IDLE, mode, round, null, null, null, null, null)
    is FocusTimer.Running -> FocusStateEntity(1, FocusStatus.RUNNING, mode, round, startedAt, endsAt, null, plannedMs, label)
    is FocusTimer.Paused -> FocusStateEntity(1, FocusStatus.PAUSED, mode, round, startedAt, null, remainingMs, plannedMs, label)
}

/** Sanitized as on every save, for values only a backup file could bring. */
internal fun FocusSettingsEntity.toDomain() = FocusSettings(
    focusMin, shortBreakMin, longBreakMin, roundsUntilLongBreak, dailyGoal, autoStartBreaks, autoStartFocus, sound, vibrate, keepScreenOn,
).sanitized()

internal fun FocusSettings.toEntity() = FocusSettingsEntity(
    1, focusMin, shortBreakMin, longBreakMin, roundsUntilLongBreak, dailyGoal, autoStartBreaks, autoStartFocus, sound, vibrate, keepScreenOn,
)

private fun FinishedSession.toEntity() = FocusSessionEntity(0, mode, startedAt, endedAt, plannedMs, focusedMs, completed, label)

private fun FocusSessionEntity.toDomain() =
    FocusSession(id, FinishedSession(mode, startedAt, endedAt, plannedMs, focusedMs, completed, label))
