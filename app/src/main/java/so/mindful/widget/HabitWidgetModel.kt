package so.mindful.widget

import java.time.LocalDate
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.HabitSeries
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

    /**
     * [doneDates] and [skipped] are per activity id; a habit whose schedule changed is shown once, under its
     * current part. [notToday]: routines whose occurrence today was skipped or moved to another day.
     */
    fun build(
        today: LocalDate,
        activities: List<Activity>,
        doneDates: Map<Long, Set<LocalDate>>,
        notToday: Set<Long> = emptySet(),
        skipped: Map<Long, Set<LocalDate>> = emptyMap(),
    ): WidgetData {
        val due = HabitSeries.group(activities, today)
            .filter { it.current.kind == so.mindful.planner.HabitKind.BUILD && it.current.occursOn(today) && it.current.id !in notToday }
            .sortedWith(compareBy({ roughMinute(it.current.anchor) }, { it.current.sortOrder }, { it.current.id }))
            .map { s ->
                val dates = s.members.flatMap { doneDates[it.id].orEmpty() }.toSet()
                val rest = s.members.flatMap { skipped[it.id].orEmpty() }.toSet()
                WidgetHabit(s.current.id, s.current.title, today in dates, HabitStats.streak(s, dates, today, rest))
            }
        val ordered = due.filterNot { it.done } + due.filter { it.done }
        return WidgetData(today, done = due.count { it.done }, total = due.size, habits = ordered)
    }
}
