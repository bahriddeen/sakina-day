package uz.sakina.qazo.data

import androidx.room.withTransaction
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import uz.sakina.data.db.MindfulDatabase
import uz.sakina.qazo.QazoEstimateResult
import uz.sakina.qazo.QazoEstimator
import uz.sakina.qazo.QazoMath
import uz.sakina.qazo.QazoPeriod
import uz.sakina.qazo.QazoPrayer
import uz.sakina.qazo.QazoProfile

data class QazoCount(val prayer: QazoPrayer, val remaining: Int, val madeUp: Int)

data class QazoState(
    /** False until a profile was saved or counts were entered by hand. */
    val started: Boolean,
    val profile: QazoProfile,
    /** Only the prayers being tracked (Witr can be left out), in prayer order. */
    val counts: List<QazoCount>,
    val periods: List<QazoPeriod>,
) {
    val totalRemaining: Int get() = counts.sumOf { it.remaining }
    val totalMadeUp: Int get() = counts.sumOf { it.madeUp }
}

data class QazoEntry(val id: Long, val prayer: QazoPrayer, val kind: QazoLogKind, val count: Int, val at: Instant)

data class QazoReminder(val id: Long, val minuteOfDay: Int, val enabled: Boolean)

/** What to do with the counters when the profile changes (the reference app offers the same three choices). */
enum class Recalc {
    /** Keep the counters as they are. */
    KEEP_COUNTS,
    /** New estimate, minus what has already been made up. */
    KEEP_PROGRESS,
    /** New estimate, and the history starts over. */
    FULL,
}

@Singleton
class QazoRepository @Inject constructor(private val db: MindfulDatabase) {
    private val dao = db.qazoDao()

    fun observe(): Flow<QazoState> = combine(
        dao.observeProfile(),
        dao.observeCounters(),
        dao.observeTotals(),
        dao.observePeriods(),
    ) { profileRow, counters, totals, periods ->
        val profile = profileRow?.toDomain() ?: QazoProfile()
        val baseline = counters.associate { it.prayer to it.baseline }
        fun total(p: QazoPrayer, kind: QazoLogKind) = totals.filter { it.prayer == p && it.kind == kind }.sumOf { it.total }
        QazoState(
            started = profileRow != null,
            profile = profile,
            counts = if (profileRow == null) emptyList() else profile.prayers.map { p ->
                val madeUp = total(p, QazoLogKind.MADE_UP)
                QazoCount(p, QazoMath.remaining(baseline[p] ?: 0, total(p, QazoLogKind.ADDED), madeUp), madeUp)
            },
            periods = periods.map { it.toDomain() },
        )
    }

    /** Log entries from the start of [from] (local day) onwards. */
    fun observeLogSince(from: LocalDate, zone: ZoneId): Flow<List<QazoEntry>> =
        dao.observeLogSince(from.atStartOfDay(zone).toInstant()).map { list -> list.map { it.toDomain() } }

    fun observeRecent(limit: Int): Flow<List<QazoEntry>> = dao.observeRecent(limit).map { list -> list.map { it.toDomain() } }

    fun observeReminders(): Flow<List<QazoReminder>> = dao.observeReminders().map { list -> list.map { QazoReminder(it.id, it.minuteOfDay, it.enabled) } }

    suspend fun reminders(): List<QazoReminder> = dao.getReminders().map { QazoReminder(it.id, it.minuteOfDay, it.enabled) }

    /**
     * Saves the profile and its periods. The counters are filled from the estimate the first time, and afterwards
     * as [recalc] says. An invalid profile changes nothing and returns its issues.
     */
    suspend fun saveProfile(profile: QazoProfile, periods: List<QazoPeriod>, recalc: Recalc, today: LocalDate): QazoEstimateResult {
        val result = QazoEstimator.estimate(profile, periods, today)
        if (result !is QazoEstimateResult.Ok) return result
        val estimate = result.estimate
        db.withTransaction {
            val firstTime = dao.getCounters().isEmpty()
            dao.upsertProfile(profile.copy(dailyGoal = profile.dailyGoal.coerceIn(QazoProfile.GOAL_RANGE)).toEntity())
            dao.deletePeriods()
            dao.insertPeriods(periods.map { QazoPeriodEntity(0, it.kind, it.start, it.end) })
            if (firstTime || recalc != Recalc.KEEP_COUNTS) {
                if (recalc == Recalc.FULL) dao.deleteLogs()
                dao.upsertCounters(QazoPrayer.entries.map { QazoCounterEntity(it, if (it in estimate.prayers) estimate.perPrayer else 0) })
            }
        }
        return result
    }

    /** Saves options that don't change the counters, such as showing Witr. Does nothing before the tracker starts. */
    suspend fun saveProfileFlags(profile: QazoProfile) = db.withTransaction {
        if (dao.getProfile() == null) return@withTransaction
        dao.upsertProfile(profile.copy(dailyGoal = profile.dailyGoal.coerceIn(QazoProfile.GOAL_RANGE)).toEntity())
    }

    /** Starts tracking without a profile: every counter at 0, to be set by hand. */
    suspend fun startManual() = db.withTransaction {
        if (dao.getProfile() == null) dao.upsertProfile(QazoProfile().toEntity())
        if (dao.getCounters().isEmpty()) dao.upsertCounters(QazoPrayer.entries.map { QazoCounterEntity(it, 0) })
    }

    /** One prayer made up. Returns the entry's id (for undo), or null when that prayer has nothing left. */
    suspend fun madeUp(prayer: QazoPrayer, at: Instant): Long? = db.withTransaction {
        if (remainingOf(prayer) <= 0) null else dao.insertLog(QazoLogEntity(0, prayer, QazoLogKind.MADE_UP, 1, at))
    }

    suspend fun addMissed(prayer: QazoPrayer, count: Int, at: Instant): Long? {
        if (count <= 0) return null
        return dao.insertLog(QazoLogEntity(0, prayer, QazoLogKind.ADDED, count, at))
    }

    /** Sets what is left for [prayer] exactly; history stays. */
    suspend fun setRemaining(prayer: QazoPrayer, remaining: Int) = db.withTransaction {
        val totals = dao.getTotals().filter { it.prayer == prayer }
        val added = totals.filter { it.kind == QazoLogKind.ADDED }.sumOf { it.total }
        val madeUp = totals.filter { it.kind == QazoLogKind.MADE_UP }.sumOf { it.total }
        dao.upsertCounters(listOf(QazoCounterEntity(prayer, QazoMath.baselineFor(remaining.coerceAtLeast(0), added, madeUp))))
    }

    suspend fun undo(entryId: Long) = dao.deleteLog(entryId)

    suspend fun setDailyGoal(goal: Int) = db.withTransaction {
        val current = dao.getProfile() ?: return@withTransaction
        dao.upsertProfile(current.copy(dailyGoal = goal.coerceIn(QazoProfile.GOAL_RANGE)))
    }

    suspend fun addReminder(minuteOfDay: Int): Long = dao.upsertReminder(QazoReminderEntity(0, minuteOfDay.coerceIn(0, 24 * 60 - 1), true))

    suspend fun setReminderEnabled(id: Long, enabled: Boolean) {
        val r = dao.getReminders().firstOrNull { it.id == id } ?: return
        dao.upsertReminder(r.copy(enabled = enabled))
    }

    suspend fun deleteReminder(id: Long) = dao.deleteReminder(id)

    /** Removes everything the tracker stores. */
    suspend fun reset() = db.withTransaction {
        dao.deleteLogs(); dao.deleteCounters(); dao.deletePeriods(); dao.deleteReminders(); dao.deleteProfile()
    }

    private suspend fun remainingOf(prayer: QazoPrayer): Int {
        val baseline = dao.getCounters().firstOrNull { it.prayer == prayer }?.baseline ?: 0
        val totals = dao.getTotals().filter { it.prayer == prayer }
        return QazoMath.remaining(
            baseline,
            totals.filter { it.kind == QazoLogKind.ADDED }.sumOf { it.total },
            totals.filter { it.kind == QazoLogKind.MADE_UP }.sumOf { it.total },
        )
    }
}

/** Day-by-day progress, for the week chart and the reminders. */
object QazoStats {
    /** Prayers made up on each of the last [days] local days, oldest first, ending with [today]. */
    fun madeUpPerDay(entries: List<QazoEntry>, zone: ZoneId, today: LocalDate, days: Int): List<Pair<LocalDate, Int>> {
        val byDay = entries.filter { it.kind == QazoLogKind.MADE_UP }
            .groupBy { it.at.atZone(zone).toLocalDate() }
            .mapValues { (_, v) -> v.sumOf { it.count } }
        return (days - 1 downTo 0).map { back -> today.minusDays(back.toLong()).let { it to (byDay[it] ?: 0) } }
    }

    fun madeUpOn(entries: List<QazoEntry>, zone: ZoneId, day: LocalDate): Int =
        entries.filter { it.kind == QazoLogKind.MADE_UP && it.at.atZone(zone).toLocalDate() == day }.sumOf { it.count }
}

/** The goal is clamped as on every save, for a value only a backup file could bring. */
internal fun QazoProfileEntity.toDomain() =
    QazoProfile(birthDate, gender, pubertyAge, startAge, avgHayzDays, includeWitr, dailyGoal.coerceIn(QazoProfile.GOAL_RANGE))

internal fun QazoProfile.toEntity() =
    QazoProfileEntity(1, birthDate, gender, pubertyAge, startAge, avgHayzDays, includeWitr, dailyGoal)

private fun QazoPeriodEntity.toDomain() = QazoPeriod(id, kind, startDate, endDate)

private fun QazoLogEntity.toDomain() = QazoEntry(id, prayer, kind, count, at)

