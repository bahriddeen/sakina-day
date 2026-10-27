package uz.sakina.planner

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlin.math.pow

data class WeekProgress(val done: Int, val scheduled: Int)

data class TodayProgress(val done: Int, val scheduled: Int)

/** Charts for the Habits tab and the habit detail screen. Today only counts once it is done. */
object HabitAnalytics {
    /** Each scheduled day moves the score 1/14 of the way to done (1) or missed (0): a half-life of 14 occurrences. */
    private val KEEP = 0.5.pow(1.0 / 14)

    /** Habit strength 0..1 for every day from [from] to [to]; unscheduled days hold the score still. */
    fun strength(
        activity: Schedulable,
        doneDates: Set<LocalDate>,
        from: LocalDate,
        to: LocalDate,
        skipped: Set<LocalDate> = emptySet(),
    ): List<Pair<LocalDate, Double>> {
        var score = 0.0
        val out = ArrayList<Pair<LocalDate, Double>>()
        var d = from
        while (d <= to) {
            if (activity.occursOn(d) && d !in skipped) {
                val done = d in doneDates
                if (done || d != to) score = score * KEEP + (if (done) 1 - KEEP else 0.0)
            }
            out += d to score
            d = d.plusDays(1)
        }
        return out
    }

    /** Success rate per ISO weekday (1 = Monday) over the last [windowDays]; null when that weekday never came up. */
    fun weekdayRates(
        activity: Schedulable,
        doneDates: Set<LocalDate>,
        today: LocalDate,
        windowDays: Int = 90,
        skipped: Set<LocalDate> = emptySet(),
    ): Map<Int, Double?> {
        val scheduled = IntArray(8)
        val done = IntArray(8)
        for (back in 0 until windowDays) {
            val d = today.minusDays(back.toLong())
            if (!activity.occursOn(d) || d in skipped) continue
            val isDone = d in doneDates
            if (d == today && !isDone) continue
            scheduled[d.dayOfWeek.value]++
            if (isDone) done[d.dayOfWeek.value]++
        }
        return (1..7).associateWith { w -> if (scheduled[w] == 0) null else done[w].toDouble() / scheduled[w] }
    }

    /** Monday-to-Sunday progress for the week containing [today]. */
    fun weekProgress(
        activity: Schedulable,
        doneDates: Set<LocalDate>,
        today: LocalDate,
        skipped: Set<LocalDate> = emptySet(),
        weekStart: DayOfWeek = DayOfWeek.MONDAY,
    ): WeekProgress {
        val first = today.startOfWeek(weekStart)
        val days = (0L..6L).map { first.plusDays(it) }.filter { activity.occursOn(it) && it !in skipped }
        return WeekProgress(done = days.count { it in doneDates }, scheduled = days.size)
    }

    /** How many of the habits scheduled today are done. [schedule]: a habit's days, all its parts for a series. */
    fun today(
        habits: List<Activity>,
        doneDates: Map<Long, Set<LocalDate>>,
        today: LocalDate,
        skipped: Map<Long, Set<LocalDate>> = emptyMap(),
        schedule: (Activity) -> Schedulable = { it },
    ): TodayProgress {
        val due = habits.filter { schedule(it).occursOn(today) && today !in skipped[it.id].orEmpty() }
        return TodayProgress(done = due.count { today in doneDates[it.id].orEmpty() }, scheduled = due.size)
    }
}
