package so.mindful.qazo

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/** The five daily prayers plus Witr, which the Hanafi school makes up as well (wajib). */
enum class QazoPrayer { FAJR, DHUHR, ASR, MAGHRIB, ISHA, WITR }

enum class Gender { MALE, FEMALE }

/** PRAYED: days that were prayed. HAYZ / NIFAS: dated menstruation or post-natal bleeding, when prayer is not owed. */
enum class PeriodKind { PRAYED, HAYZ, NIFAS }

/** [start]..[end], both inclusive. */
data class QazoPeriod(val id: Long = 0, val kind: PeriodKind, val start: LocalDate, val end: LocalDate) {
    val days: Int get() = (ChronoUnit.DAYS.between(start, end) + 1).toInt().coerceAtLeast(0)
}

data class QazoProfile(
    val birthDate: LocalDate? = null,
    val gender: Gender? = null,
    val pubertyAge: Int? = null,
    /** Age at which the five prayers became regular. */
    val startAge: Int? = null,
    /** Usual hayz length in days (women only). */
    val avgHayzDays: Int? = null,
    val includeWitr: Boolean = true,
    /** Qada prayers planned per day. */
    val dailyGoal: Int = DEFAULT_GOAL,
) {
    val prayers: List<QazoPrayer> get() = if (includeWitr) QazoPrayer.entries else QazoPrayer.entries - QazoPrayer.WITR

    companion object {
        const val DEFAULT_GOAL = 5
        val GOAL_RANGE = 1..50
        val PUBERTY_RANGE = 9..18
        val HAYZ_RANGE = 3..10
        const val NIFAS_MAX = 40
    }
}

/** Things that stop an estimate: the profile is incomplete or contradicts itself. */
enum class QazoIssue { MISSING_BIRTH_DATE, MISSING_GENDER, MISSING_AGES, BIRTH_DATE_IN_FUTURE, PUBERTY_AGE_OUT_OF_RANGE, START_BEFORE_PUBERTY }

/** Adjustments made on the way, shown under the estimate so nothing is hidden. */
enum class QazoNote {
    COUNTED_UNTIL_TODAY,
    HAYZ_AVERAGE_NOT_SET,
    HAYZ_AVERAGE_CLAMPED,
    HAYZ_PERIOD_TOO_SHORT,
    HAYZ_PERIOD_CLAMPED,
    NIFAS_CLAMPED,
}

/** Every line of the calculation, so the screen can show how the number was reached. */
data class QazoEstimate(
    val from: LocalDate,
    /** Exclusive. */
    val until: LocalDate,
    val days: Int,
    val prayedDays: Int,
    val datedHayzNifasDays: Int,
    val averageHayzDays: Int,
    val prayers: List<QazoPrayer>,
    val notes: Set<QazoNote>,
) {
    val perPrayer: Int get() = (days - prayedDays - datedHayzNifasDays - averageHayzDays).coerceAtLeast(0)
    val total: Int get() = perPrayer * prayers.size
}

sealed interface QazoEstimateResult {
    data class Ok(val estimate: QazoEstimate) : QazoEstimateResult
    data class Invalid(val issues: Set<QazoIssue>) : QazoEstimateResult
}

/**
 * An *estimate* of missed prayers, independently designed (the reference app's formula is in code that wasn't
 * available). Limits follow the reference app's own rules, which match mainstream Hanafi fiqh: hayz 3–10 days
 * (outside that is istihada, and prayer is owed), nifas at most 40 days, and nothing is owed for hayz or nifas.
 *
 * ```
 * days      = from (birth + puberty age) until (birth + start age), or until today
 * dated     = prayed / hayz / nifas periods inside that window, each day counted once
 * average   = (days − dated) × usual hayz days ÷ 30        (women)
 * per prayer = days − dated − average
 * ```
 */
object QazoEstimator {

    fun validate(p: QazoProfile, today: LocalDate): Set<QazoIssue> = buildSet {
        if (p.birthDate == null) add(QazoIssue.MISSING_BIRTH_DATE) else if (p.birthDate > today) add(QazoIssue.BIRTH_DATE_IN_FUTURE)
        if (p.gender == null) add(QazoIssue.MISSING_GENDER)
        if (p.pubertyAge == null || p.startAge == null) add(QazoIssue.MISSING_AGES)
        if (p.pubertyAge != null && p.pubertyAge !in QazoProfile.PUBERTY_RANGE) add(QazoIssue.PUBERTY_AGE_OUT_OF_RANGE)
        if (p.pubertyAge != null && p.startAge != null && p.startAge < p.pubertyAge) add(QazoIssue.START_BEFORE_PUBERTY)
    }

    fun estimate(p: QazoProfile, periods: List<QazoPeriod>, today: LocalDate): QazoEstimateResult {
        val issues = validate(p, today)
        if (issues.isNotEmpty()) return QazoEstimateResult.Invalid(issues)
        val notes = mutableSetOf<QazoNote>()
        val birth = p.birthDate!!
        val from = birth.plusYears(p.pubertyAge!!.toLong())
        val regular = birth.plusYears(p.startAge!!.toLong())
        val until = if (regular > today) today.also { notes += QazoNote.COUNTED_UNTIL_TODAY } else regular
        val days = ChronoUnit.DAYS.between(from, until).toInt().coerceAtLeast(0)

        // Mark each day of the window once: prayed first, then dated hayz / nifas.
        val mark = ByteArray(days)
        fun paint(start: LocalDate, endInclusive: LocalDate, value: Byte) {
            val a = ChronoUnit.DAYS.between(from, start).coerceAtLeast(0)
            val b = ChronoUnit.DAYS.between(from, endInclusive).coerceAtMost(days - 1L)
            for (i in a..b) if (mark[i.toInt()] == NONE) mark[i.toInt()] = value
        }
        periods.filter { it.kind == PeriodKind.PRAYED }.forEach { paint(it.start, it.end, PRAYED) }
        val woman = p.gender == Gender.FEMALE
        if (woman) {
            for (period in periods) when (period.kind) {
                PeriodKind.PRAYED -> Unit
                PeriodKind.HAYZ -> when {
                    period.days < QazoProfile.HAYZ_RANGE.first -> notes += QazoNote.HAYZ_PERIOD_TOO_SHORT
                    period.days > QazoProfile.HAYZ_RANGE.last -> {
                        notes += QazoNote.HAYZ_PERIOD_CLAMPED
                        paint(period.start, period.start.plusDays(QazoProfile.HAYZ_RANGE.last - 1L), DATED)
                    }
                    else -> paint(period.start, period.end, DATED)
                }
                PeriodKind.NIFAS -> if (period.days > QazoProfile.NIFAS_MAX) {
                    notes += QazoNote.NIFAS_CLAMPED
                    paint(period.start, period.start.plusDays(QazoProfile.NIFAS_MAX - 1L), DATED)
                } else {
                    paint(period.start, period.end, DATED)
                }
            }
        }
        val prayed = mark.count { it == PRAYED }
        val dated = mark.count { it == DATED }

        val average = if (!woman) 0 else {
            val usual = p.avgHayzDays
            if (usual == null) {
                notes += QazoNote.HAYZ_AVERAGE_NOT_SET
                0
            } else {
                if (usual !in QazoProfile.HAYZ_RANGE) notes += QazoNote.HAYZ_AVERAGE_CLAMPED
                val clamped = usual.coerceIn(QazoProfile.HAYZ_RANGE)
                ((days - prayed - dated) * clamped / 30.0).roundToInt()
            }
        }
        return QazoEstimateResult.Ok(QazoEstimate(from, until, days, prayed, dated, average, p.prayers, notes))
    }

    private const val NONE: Byte = 0
    private const val PRAYED: Byte = 1
    private const val DATED: Byte = 2
}

/** Arithmetic shared by the repository and the screens. */
object QazoMath {
    fun remaining(baseline: Int, added: Int, madeUp: Int): Int = (baseline + added - madeUp).coerceAtLeast(0)

    /** The baseline that makes [remaining] come out exactly, given what has been logged. */
    fun baselineFor(remaining: Int, added: Int, madeUp: Int): Int = remaining - added + madeUp

    /** The day the last prayer is made up at [dailyGoal] a day, counting today as day one; null when nothing is left. */
    fun finishDate(totalRemaining: Int, dailyGoal: Int, today: LocalDate): LocalDate? {
        if (totalRemaining <= 0) return null
        val goal = dailyGoal.coerceAtLeast(1)
        return today.plusDays(((totalRemaining + goal - 1) / goal - 1).toLong())
    }
}
