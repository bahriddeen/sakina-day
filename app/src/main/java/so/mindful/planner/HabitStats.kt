package so.mindful.planner

import java.time.LocalDate
import kotlin.math.roundToInt

data class HabitCell(val date: LocalDate, val scheduled: Boolean, val done: Boolean)

data class HabitSummary(
    val activity: Activity,
    val cells: List<HabitCell>,
    val percent: Int,
    val streak: Int,
    val best: Int,
)

object HabitStats {

    /** [skipped] days are rest days: they neither count nor break a streak. */
    fun summarize(
        activity: Activity,
        doneDates: Set<LocalDate>,
        today: LocalDate,
        windowDays: Int = 60,
        skipped: Set<LocalDate> = emptySet(),
        schedule: Schedulable = activity,
    ): HabitSummary {
        fun scheduled(d: LocalDate) = schedule.occursOn(d) && d !in skipped
        val cells = (windowDays - 1 downTo 0).map { back ->
            val date = today.minusDays(back.toLong())
            HabitCell(date, scheduled(date), date in doneDates)
        }

        // Today counts only once it is done, so an unfinished today never lowers the numbers.
        val counted = cells.filter { it.scheduled && (it.date != today || it.done) }
        val percent = if (counted.isEmpty()) 0 else (counted.count { it.done } * 100.0 / counted.size).roundToInt()

        val streak = streak(schedule, doneDates, today, skipped)

        var best = 0
        var run = 0
        var date = schedule.startDate
        while (date <= today) {
            if (scheduled(date)) {
                when {
                    date in doneDates -> { run++; best = maxOf(best, run) }
                    date != today -> run = 0
                }
            }
            date = date.plusDays(1)
        }

        return HabitSummary(activity, cells, percent, streak, best)
    }

    /** Consecutive done occurrences ending today (an unfinished today doesn't break it). */
    fun streak(activity: Schedulable, doneDates: Set<LocalDate>, today: LocalDate, skipped: Set<LocalDate> = emptySet()): Int {
        var streak = 0
        var date = today
        while (date >= activity.startDate) {
            if (activity.occursOn(date) && date !in skipped) {
                when {
                    date in doneDates -> streak++
                    date != today -> break
                }
            }
            date = date.minusDays(1)
        }
        return streak
    }
}

/** What counts as a "good" day for a habit's stats and charts. */
object HabitDays {
    /**
     * BUILD habits: the days marked done. QUIT habits: every scheduled day from the start up to today that wasn't
     * marked as a slip (today counts as clean until you mark it), so streaks become "clean days".
     */
    fun good(schedule: Schedulable, kind: HabitKind, done: Set<LocalDate>, slips: Set<LocalDate>, skipped: Set<LocalDate>, today: LocalDate): Set<LocalDate> {
        if (kind == HabitKind.BUILD) return done
        val clean = mutableSetOf<LocalDate>()
        var d = schedule.startDate
        while (d <= today) {
            if (schedule.occursOn(d) && d !in slips && d !in skipped) clean += d
            d = d.plusDays(1)
        }
        return clean
    }
}
