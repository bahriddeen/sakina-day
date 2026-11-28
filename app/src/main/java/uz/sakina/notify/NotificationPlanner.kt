package uz.sakina.notify

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import uz.sakina.data.settings.AdhanSound
import uz.sakina.data.settings.ReminderMode
import uz.sakina.planner.Activity
import uz.sakina.planner.Category
import uz.sakina.planner.DayPlanner
import uz.sakina.planner.OccurrenceOverride
import uz.sakina.prayer.Nafl
import uz.sakina.prayer.NaflTimes
import uz.sakina.prayer.Prayer
import uz.sakina.ui.state.DayState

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

    /** A Duha or Tahajjud reminder; [day] is the date whose prayer times it was worked out from. */
    data class NaflAlarm(override val at: Instant, val nafl: Nafl, val day: LocalDate) : AlarmEvent {
        override val requestCode: Int get() = "n:$day:$nafl".hashCode()
    }
}

/** A snoozed task reminder; persisted so it survives a reboot. */
@kotlinx.serialization.Serializable
data class SnoozedTask(
    @kotlinx.serialization.Serializable(with = uz.sakina.util.InstantSerializer::class) override val at: Instant,
    val activityId: Long,
    @kotlinx.serialization.Serializable(with = uz.sakina.util.LocalDateSerializer::class) val day: LocalDate,
    val title: String,
    val durationMin: Int,
) : AlarmEvent {
    override val requestCode: Int get() = "s:$activityId:$day".hashCode()
}

/** Decides which notifications should fire in the next [HORIZON] — pure, so it is unit-tested. */
object NotificationPlanner {
    val HORIZON: Duration = Duration.ofHours(48)

    fun plan(state: DayState, activities: List<Activity>, overrides: List<OccurrenceOverride>): List<AlarmEvent> {
        @Suppress("NAME_SHADOWING") val activities = activities.filter { it.kind == uz.sakina.planner.HabitKind.BUILD } // quit habits get no reminders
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
        // One day further than the rest: its last third of the night can start before midnight, inside the window.
        for (offset in 0L..3L) {
            val day = state.today.plusDays(offset)
            val schedule = state.schedule(day) ?: break
            val previous = state.schedule(day.minusDays(1)) ?: break
            listOf(
                Nafl.DUHA to NaflTimes.duha(schedule, settings.duha),
                Nafl.TAHAJJUD to NaflTimes.tahajjud(previous, schedule, settings.tahajjud),
            ).forEach { (nafl, at) -> if (at != null && at > now && at <= until) events += AlarmEvent.NaflAlarm(at, nafl, day) }
        }
        return events.sortedBy { it.at }
    }
}
