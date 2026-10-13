package so.mindful.planner

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

enum class StatsWindow(val days: Int) { WEEK(7), MONTH(30), QUARTER(90) }

/** A completed occurrence; [minutes] is the duration it had when it was done (null = use the activity's current one). */
data class DoneOccurrence(val activityId: Long, val date: LocalDate, val minutes: Int? = null)

data class CategoryStats(
    val category: Category,
    val minutes: Int,
    val previousMinutes: Int,
    val score: Double,
    val previousScore: Double,
    /** Percent change against the previous window; null means "new" (previous was zero). */
    val changePercent: Int?,
    val daily: List<Int>,
)

data class StatsSummary(
    val window: StatsWindow,
    val sessions: Int,
    val minutes: Int,
    val dailyAverage: Int,
    val categories: List<CategoryStats>,
    val shifts: List<CategoryStats>,
)

object StatsCalculator {

    fun compute(
        window: StatsWindow,
        today: LocalDate,
        activities: Map<Long, Activity>,
        done: List<DoneOccurrence>,
    ): StatsSummary {
        val n = window.days
        val currentStart = today.minusDays(n - 1L)
        val previousStart = today.minusDays(2L * n - 1)
        val previousEnd = today.minusDays(n.toLong())

        fun minutesOf(o: DoneOccurrence, a: Activity) = o.minutes ?: a.durationMin
        val current = done.filter { it.date in currentStart..today }.mapNotNull { o -> activities[o.activityId]?.let { o to it } }
        val previous = done.filter { it.date in previousStart..previousEnd }.mapNotNull { o -> activities[o.activityId]?.let { o to it } }

        val curMinutes = Category.entries.associateWith { c -> current.filter { it.second.category == c }.sumOf { (o, a) -> minutesOf(o, a) } }
        val prevMinutes = Category.entries.associateWith { c -> previous.filter { it.second.category == c }.sumOf { (o, a) -> minutesOf(o, a) } }
        val max = (curMinutes.values + prevMinutes.values).maxOrNull() ?: 0

        fun score(minutes: Int) = if (max == 0) 0.0 else (minutes * 100.0 / max).roundToInt() / 10.0

        val categories = Category.entries.map { c ->
            val cur = curMinutes.getValue(c)
            val prev = prevMinutes.getValue(c)
            val daily = IntArray(n)
            current.filter { it.second.category == c }.forEach { (o, a) ->
                daily[ChronoUnit.DAYS.between(currentStart, o.date).toInt()] += minutesOf(o, a)
            }
            CategoryStats(
                category = c,
                minutes = cur,
                previousMinutes = prev,
                score = score(cur),
                previousScore = score(prev),
                changePercent = when {
                    prev == 0 && cur > 0 -> null
                    prev == 0 -> 0
                    else -> ((cur - prev) * 100.0 / prev).roundToInt()
                },
                daily = daily.toList(),
            )
        }

        val shifts = categories.sortedWith(
            compareBy<CategoryStats> { if (it.changePercent == null) 0 else 1 }
                .thenByDescending { abs(it.changePercent ?: 0) },
        )

        val minutes = curMinutes.values.sum()
        // Average over the days you've actually been tracking (since the first activity started),
        // so a new app or new habits aren't diluted.
        val trackingSince = activities.values.minOfOrNull { it.startDate } ?: currentStart
        val activeDays = (ChronoUnit.DAYS.between(maxOf(currentStart, trackingSince), today) + 1).toInt().coerceIn(1, n)
        return StatsSummary(window, current.size, minutes, minutes / activeDays, categories, shifts)
    }
}
