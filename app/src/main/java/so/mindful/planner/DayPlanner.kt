package so.mindful.planner

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import so.mindful.prayer.DaySchedule
import so.mindful.prayer.Prayer

data class PlannedTask(
    val activity: Activity,
    val date: LocalDate,
    val start: Instant?,
    val status: OccurrenceStatus?,
) {
    val end: Instant? get() = start?.plusSeconds(activity.durationMin * 60L)
    val isDone: Boolean get() = status == OccurrenceStatus.DONE
}

data class PrayerBlock(val prayer: Prayer, val time: Instant?, val tasks: List<PlannedTask>)

/**
 * [looseTasks]: fixed-time tasks before Fajr (the "Night" group), or every fixed-time task when there is no
 * prayer schedule (no location set).
 */
data class DayPlan(val day: LocalDate, val blocks: List<PrayerBlock>, val looseTasks: List<PlannedTask>)

object DayPlanner {
    const val PRAYER_BUFFER_MIN = 20L
    const val GAP_MIN = 10L

    fun plan(
        day: LocalDate,
        schedule: DaySchedule?,
        zone: ZoneId,
        activities: List<Activity>,
        overrides: List<OccurrenceOverride>,
    ): DayPlan {
        @Suppress("NAME_SHADOWING") val activities = activities.filter { it.kind == HabitKind.BUILD } // quit habits never show on Today
        val byKey = overrides.associateBy { it.activityId to it.date }
        val movedHere = overrides.filter { it.movedToDate == day && it.date != day }.map { it.activityId }.toSet()

        val todays = activities.filter { a ->
            val own = byKey[a.id to day]
            val occursHere = a.occursOn(day) && (own?.movedToDate == null || own.movedToDate == day)
            (occursHere || a.id in movedHere) && own?.status != OccurrenceStatus.SKIPPED
        }

        fun status(a: Activity) = byKey[a.id to day]?.status
        fun sortKey(a: Activity) = byKey[a.id to day]?.sortOrderOverride ?: a.sortOrder
        val chainOrder = compareBy<Activity>({ sortKey(it) }, { it.id })

        val anchored = todays.filter { it.anchor is Anchor.AfterPrayer }
            .groupBy { (it.anchor as Anchor.AfterPrayer).prayer }
        val fixed = todays.filter { it.anchor is Anchor.Fixed }

        if (schedule == null) {
            val blocks = Prayer.DAY_ORDER.map { p ->
                PrayerBlock(p, null, anchored[p].orEmpty().sortedWith(chainOrder).map { PlannedTask(it, day, null, status(it)) })
            }
            val loose = fixed.map { a ->
                val minute = (a.anchor as Anchor.Fixed).minuteOfDay
                PlannedTask(a, day, day.atTime(LocalTime.of(minute / 60, minute % 60)).atZone(zone).toInstant(), status(a))
            }.sortedBy { it.start }
            return DayPlan(day, blocks, loose)
        }

        val fixedPlaced = fixed.map { a ->
            PlannedTask(a, day, fixedInstant(day, (a.anchor as Anchor.Fixed).minuteOfDay, zone), status(a))
        }
        val blocks = Prayer.DAY_ORDER.map { p ->
            var cursor = schedule.timeOf(p).plusSeconds(PRAYER_BUFFER_MIN * 60)
            val chain = anchored[p].orEmpty().sortedWith(chainOrder).map { a ->
                val task = PlannedTask(a, day, cursor, status(a))
                cursor = task.end!!.plusSeconds(GAP_MIN * 60)
                task
            }
            val fixedHere = fixedPlaced.filter { blockFor(it.start!!, schedule) == p }
            PrayerBlock(p, schedule.timeOf(p), (chain + fixedHere).sortedBy { it.start })
        }
        val night = fixedPlaced.filter { blockFor(it.start!!, schedule) == null }.sortedBy { it.start }
        return DayPlan(day, blocks, night)
    }

    private fun fixedInstant(day: LocalDate, minuteOfDay: Int, zone: ZoneId): Instant =
        day.atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)).atZone(zone).toInstant()

    /** The prayer period a time falls in; null before Fajr. */
    private fun blockFor(start: Instant, schedule: DaySchedule): Prayer? =
        Prayer.DAY_ORDER.lastOrNull { schedule.timeOf(it) <= start }
}
