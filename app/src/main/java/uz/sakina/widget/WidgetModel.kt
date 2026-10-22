package uz.sakina.widget

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import uz.sakina.planner.DayPlan
import uz.sakina.planner.PlannedTask
import uz.sakina.prayer.DaySchedule
import uz.sakina.prayer.Prayer

/** Where the day stands between two prayers: the widgets' headers and the ring. */
data class PrayerClock(
    /** The salah whose time it is; null between sunrise and Dhuhr. Before Fajr it is still (last night's) Isha. */
    val current: Prayer?,
    /** The salah the wait started from; Fajr also covers the morning after sunrise. */
    val since: Prayer,
    val sinceAt: Instant,
    val next: Prayer,
    val nextAt: Instant,
    /** Minutes left until [next]; a part minute counts as a whole one, as on Today's dial. */
    val minutesLeft: Long,
    /** Share of the wait from [sinceAt] to [nextAt] already gone, 0 to 1. */
    val progress: Float,
) {
    companion object {
        /** [schedule] gives the prayer times of a date; [today] is the date [now] falls on. */
        fun of(now: Instant, today: LocalDate, schedule: (LocalDate) -> DaySchedule): PrayerClock {
            val day = schedule(today)
            val times = Prayer.DAY_ORDER.map { it to day.timeOf(it) }
            val last = times.lastOrNull { it.second <= now }
            val since = last ?: (Prayer.ISHA to schedule(today.minusDays(1)).timeOf(Prayer.ISHA))
            val next = times.firstOrNull { it.second > now } ?: (Prayer.FAJR to schedule(today.plusDays(1)).timeOf(Prayer.FAJR))
            val current = if (since.first == Prayer.FAJR && now >= day.timeOf(Prayer.SUNRISE)) null else since.first
            val left = Duration.between(now, next.second)
            val span = Duration.between(since.second, next.second).toMillis().coerceAtLeast(1)
            return PrayerClock(
                current = current,
                since = since.first,
                sinceAt = since.second,
                next = next.first,
                nextAt = next.second,
                minutesLeft = left.toMinutes() + if (left.seconds % 60 > 0) 1 else 0,
                progress = (Duration.between(since.second, now).toMillis().toFloat() / span).coerceIn(0f, 1f),
            )
        }
    }
}

data class WidgetTask(val id: Long, val title: String, val time: LocalTime?, val done: Boolean)

/** [tasks]: the rows to show; [done] and [total] count the whole day. */
data class TodayWidgetData(
    val day: LocalDate,
    val zone: ZoneId,
    val clock: PrayerClock?,
    val tasks: List<WidgetTask>,
    val done: Int,
    val total: Int,
)

/** What the Today widget lists: the current prayer's tasks, else the next prayer's, else the whole day's. */
object TodayWidgetModel {

    fun build(plan: DayPlan, clock: PrayerClock?, now: Instant, zone: ZoneId): TodayWidgetData {
        // Without prayer times, tasks after a prayer have no time and go after the fixed-time ones.
        val all = (plan.looseTasks + plan.blocks.flatMap { it.tasks }).sortedWith(compareBy(nullsLast()) { it.start })
        val (current, next) = currentAndNext(plan, now)
        val shown = current.ifEmpty { next }.ifEmpty { all }
        return TodayWidgetData(
            day = plan.day,
            zone = zone,
            clock = clock,
            tasks = (shown.filterNot { it.isDone } + shown.filter { it.isDone }).map { it.toWidget(zone) },
            done = all.count { it.isDone },
            total = all.size,
        )
    }

    /**
     * The tasks of the prayer period [now] is in, and of the one after it within the same day. Before Fajr
     * the period is the night (the plan's loose tasks). Without prayer times there are no periods.
     */
    private fun currentAndNext(plan: DayPlan, now: Instant): Pair<List<PlannedTask>, List<PlannedTask>> {
        val blocks = plan.blocks.filter { it.time != null }
        if (blocks.isEmpty()) return emptyList<PlannedTask>() to emptyList()
        val at = blocks.indexOfLast { it.time!! <= now }
        if (at < 0) return plan.looseTasks to blocks.first().tasks
        return blocks[at].tasks to blocks.getOrNull(at + 1)?.tasks.orEmpty()
    }

    private fun PlannedTask.toWidget(zone: ZoneId) =
        WidgetTask(activity.id, activity.title, start?.atZone(zone)?.toLocalTime(), isDone)
}
