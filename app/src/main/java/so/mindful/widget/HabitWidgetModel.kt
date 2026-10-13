package so.mindful.widget

import java.time.LocalDate
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.HabitStats
import so.mindful.prayer.Prayer

data class WidgetHabit(val id: Long, val title: String, val done: Boolean, val streak: Int)

data class WidgetData(val day: LocalDate, val done: Int, val total: Int, val habits: List<WidgetHabit>)

/** What the home-screen widget shows: today's routines, open ones first in the order of the day. */
object HabitWidgetModel {

    /** Rough minute of day for ordering without prayer times (works with no location too). */
    private fun roughMinute(anchor: Anchor): Int = when (anchor) {
        is Anchor.Fixed -> anchor.minuteOfDay
        is Anchor.AfterPrayer -> when (anchor.prayer) {
            Prayer.FAJR, Prayer.SUNRISE -> 5 * 60
            Prayer.DHUHR -> 12 * 60
            Prayer.ASR -> 16 * 60
            Prayer.MAGHRIB -> 18 * 60
            Prayer.ISHA -> 20 * 60
        }
    }

    /** [notToday]: routines whose occurrence today was skipped or moved to another day. */
    fun build(
        today: LocalDate,
        activities: List<Activity>,
        doneDates: Map<Long, Set<LocalDate>>,
        notToday: Set<Long> = emptySet(),
    ): WidgetData {
        val due = activities
            .filter { it.rule.isRepeating && it.occursOn(today) && it.id !in notToday }
            .sortedWith(compareBy({ roughMinute(it.anchor) }, { it.sortOrder }, { it.id }))
            .map { a ->
                val dates = doneDates[a.id].orEmpty()
                WidgetHabit(a.id, a.title, today in dates, HabitStats.streak(a, dates, today))
            }
        val ordered = due.filterNot { it.done } + due.filter { it.done }
        return WidgetData(today, done = due.count { it.done }, total = due.size, habits = ordered)
    }
}
