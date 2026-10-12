package so.mindful.planner

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import so.mindful.util.LocalDateSerializer
import so.mindful.util.MindfulJson

@Serializable
enum class IntervalUnit { DAYS, WEEKS }

@Serializable
sealed interface RecurrenceRule {

    /** Rule-specific match, ignoring the start/end bounds. */
    fun matches(date: LocalDate, start: LocalDate): Boolean

    fun occursOn(date: LocalDate, start: LocalDate, end: LocalDate?): Boolean {
        if (date < start) return false
        if (end != null && date > end) return false
        return matches(date, start)
    }

    val isRepeating: Boolean get() = this !is Once

    @Serializable @SerialName("once")
    data class Once(@Serializable(with = LocalDateSerializer::class) val date: LocalDate) : RecurrenceRule {
        override fun matches(date: LocalDate, start: LocalDate) = date == this.date
    }

    @Serializable @SerialName("daily")
    data object Daily : RecurrenceRule {
        override fun matches(date: LocalDate, start: LocalDate) = true
    }

    /** Monday to Friday. */
    @Serializable @SerialName("weekdays")
    data object Weekdays : RecurrenceRule {
        override fun matches(date: LocalDate, start: LocalDate) =
            date.dayOfWeek != DayOfWeek.SATURDAY && date.dayOfWeek != DayOfWeek.SUNDAY
    }

    /** [days] are ISO day-of-week numbers, 1 = Monday … 7 = Sunday. */
    @Serializable @SerialName("weekly")
    data class Weekly(val days: Set<Int>) : RecurrenceRule {
        init { require(days.isNotEmpty() && days.all { it in 1..7 }) }
        override fun matches(date: LocalDate, start: LocalDate) = date.dayOfWeek.value in days
    }

    /** Same date each month; months that are too short use their last day. */
    @Serializable @SerialName("monthly_date")
    data class MonthlyDate(val dayOfMonth: Int) : RecurrenceRule {
        init { require(dayOfMonth in 1..31) }
        override fun matches(date: LocalDate, start: LocalDate) =
            date.dayOfMonth == minOf(dayOfMonth, date.lengthOfMonth())
    }

    @Serializable @SerialName("monthly_first_weekday")
    data class MonthlyFirstWeekday(val weekday: Int) : RecurrenceRule {
        init { require(weekday in 1..7) }
        override fun matches(date: LocalDate, start: LocalDate) =
            date.dayOfWeek.value == weekday && date.dayOfMonth <= 7
    }

    @Serializable @SerialName("monthly_last_day")
    data object MonthlyLastDay : RecurrenceRule {
        override fun matches(date: LocalDate, start: LocalDate) = date.dayOfMonth == date.lengthOfMonth()
    }

    /** Every [n] days or weeks, counted from the activity's start date. */
    @Serializable @SerialName("every_n")
    data class EveryN(val n: Int, val unit: IntervalUnit) : RecurrenceRule {
        init { require(n >= 1) }
        override fun matches(date: LocalDate, start: LocalDate): Boolean {
            val days = ChronoUnit.DAYS.between(start, date)
            val period = if (unit == IntervalUnit.DAYS) n.toLong() else 7L * n
            return days >= 0 && days % period == 0L
        }
    }
}

fun RecurrenceRule.nextOccurrence(
    onOrAfter: LocalDate,
    start: LocalDate,
    end: LocalDate?,
    horizonDays: Long = 400,
): LocalDate? {
    var date = maxOf(onOrAfter, start)
    val last = onOrAfter.plusDays(horizonDays)
    while (date <= last) {
        if (end != null && date > end) return null
        if (occursOn(date, start, end)) return date
        date = date.plusDays(1)
    }
    return null
}

fun RecurrenceRule.countIn(from: LocalDate, to: LocalDate, start: LocalDate, end: LocalDate?): Int {
    var count = 0
    var date = from
    while (date <= to) {
        if (occursOn(date, start, end)) count++
        date = date.plusDays(1)
    }
    return count
}

object RuleJson {
    fun encode(rule: RecurrenceRule): String = MindfulJson.encodeToString(RecurrenceRule.serializer(), rule)
    fun decode(json: String): RecurrenceRule = MindfulJson.decodeFromString(RecurrenceRule.serializer(), json)
}
