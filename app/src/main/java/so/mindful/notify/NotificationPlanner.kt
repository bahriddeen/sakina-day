package so.mindful.notify

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import so.mindful.data.settings.AdhanSound
import so.mindful.data.settings.ReminderMode
import so.mindful.planner.Activity
import so.mindful.planner.Category
import so.mindful.planner.DayPlanner
import so.mindful.planner.OccurrenceOverride
import so.mindful.prayer.Prayer
import so.mindful.ui.state.DayState

sealed interface AlarmEvent {
    val at: Instant
    val requestCode: Int

    data class PrayerAlarm(
        override val at: Instant,
        val prayer: Prayer,
        val day: LocalDate,
        val sound: AdhanSound,
        val leadMin: Int,
    ) : AlarmEvent {
        override val requestCode: Int get() = "p:$day:$prayer".hashCode()
    }

    data class TaskAlarm(
        override val at: Instant,
        val activityId: Long,
        val day: LocalDate,
        val title: String,
        val durationMin: Int,
        val category: Category,
    ) : AlarmEvent {
        override val requestCode: Int get() = "t:$activityId:$day".hashCode()
    }
}

/** A snoozed task reminder; persisted so it survives a reboot. */
@kotlinx.serialization.Serializable
data class SnoozedTask(
    @kotlinx.serialization.Serializable(with = so.mindful.util.InstantSerializer::class) override val at: Instant,
    val activityId: Long,
    @kotlinx.serialization.Serializable(with = so.mindful.util.LocalDateSerializer::class) val day: LocalDate,
    val title: String,
    val durationMin: Int,
) : AlarmEvent {
    override val requestCode: Int get() = "s:$activityId:$day".hashCode()
}

/** Decides which notifications should fire in the next [HORIZON] — pure, so it is unit-tested. */
object NotificationPlanner {
    val HORIZON: Duration = Duration.ofHours(48)

    fun plan(state: DayState, activities: List<Activity>, overrides: List<OccurrenceOverride>): List<AlarmEvent> {
        @Suppress("NAME_SHADOWING") val activities = activities.filter { it.kind == so.mindful.planner.HabitKind.BUILD } // quit habits get no reminders
        val settings = state.settings
        val now = state.now
        val until = now.plus(HORIZON)
        val events = mutableListOf<AlarmEvent>()
        for (offset in 0L..2L) {
            val day = state.today.plusDays(offset)
            val schedule = state.schedule(day)
            if (schedule != null) {
                for (p in Prayer.DAY_ORDER) {
                    val pref = settings.reminders[p] ?: continue
                    if (pref.mode == ReminderMode.OFF) continue
                    val lead = if (pref.mode == ReminderMode.LEAD) pref.leadMin else 0
                    val at = schedule.timeOf(p).minus(Duration.ofMinutes(lead.toLong()))
                    if (at > now && at <= until) events += AlarmEvent.PrayerAlarm(at, p, day, pref.sound, lead)
                }
            }
            if (settings.taskRemindersEnabled) {
                val plan = DayPlanner.plan(day, schedule, state.zone, activities, overrides)
                for (task in plan.blocks.flatMap { it.tasks } + plan.looseTasks) {
                    val start = task.start ?: continue
                    if (task.status != null || start <= now || start > until) continue
                    val a = task.activity
                    events += AlarmEvent.TaskAlarm(start, a.id, day, a.title, a.durationMin, a.category)
                }
            }
        }
        return events.sortedBy { it.at }
    }
}
