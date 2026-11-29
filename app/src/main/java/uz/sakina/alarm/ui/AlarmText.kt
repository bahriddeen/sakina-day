package uz.sakina.alarm.ui

import android.content.Context
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import uz.sakina.R
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.MathLevel
import uz.sakina.alarm.ShakeStrength
import uz.sakina.planner.weekOrder

/** How alarms read, in [context]'s language: for screens, notifications and the ringing page alike. */
class AlarmText(private val context: Context) {
    private val res = context.resources

    /** Its label, or what it is for: "Fajr, 20 min before", "Alarm". */
    fun title(alarm: Alarm): String = alarm.label.trim().ifEmpty {
        when (val t = alarm.time) {
            is AlarmTime.Fixed -> res.getString(R.string.alarm_title)
            is AlarmTime.AtPrayer -> time(t)
        }
    }

    fun time(t: AlarmTime.AtPrayer): String {
        val name = anchor(t.anchor)
        return when {
            t.offsetMin < 0 -> res.getString(R.string.alarm_before, name, -t.offsetMin)
            t.offsetMin > 0 -> res.getString(R.string.alarm_after, name, t.offsetMin)
            else -> name
        }
    }

    fun anchor(anchor: AlarmAnchor): String = res.getString(
        when (anchor) {
            AlarmAnchor.FAJR -> R.string.prayer_fajr
            AlarmAnchor.SUNRISE -> R.string.prayer_sunrise
            AlarmAnchor.DHUHR -> R.string.prayer_dhuhr
            AlarmAnchor.ASR -> R.string.prayer_asr
            AlarmAnchor.MAGHRIB -> R.string.prayer_maghrib
            AlarmAnchor.ISHA -> R.string.prayer_isha
            AlarmAnchor.LAST_THIRD -> R.string.alarm_last_third
        },
    )

    /** "every day", "weekdays", "Mon Fri"; null for an alarm that rings once. */
    fun days(days: Set<Int>, weekStart: DayOfWeek): String? = when (days) {
        emptySet<Int>() -> null
        (1..7).toSet() -> res.getString(R.string.alarm_every_day)
        (1..5).toSet() -> res.getString(R.string.repeat_weekdays)
        setOf(6, 7) -> res.getString(R.string.alarm_weekends)
        else -> res.getStringArray(R.array.weekdays_short).let { names -> weekOrder(weekStart).filter { it in days }.joinToString(" ") { names[it - 1] } }
    }

    /** "today", "tomorrow", or the weekday. */
    fun day(at: Instant, now: Instant, zone: ZoneId): String {
        val day = at.atZone(zone).toLocalDate()
        return when (java.time.temporal.ChronoUnit.DAYS.between(now.atZone(zone).toLocalDate(), day)) {
            0L -> res.getString(R.string.alarm_day_today)
            1L -> res.getString(R.string.alarm_day_tomorrow)
            else -> res.getStringArray(R.array.weekdays_short)[day.dayOfWeek.value - 1]
        }
    }

    /** "Rings in 7 h 12 min", counting a started minute as a whole one. */
    fun ringsIn(d: Duration): String {
        if (d < Duration.ofMinutes(1)) return res.getString(R.string.alarm_rings_soon)
        val minutes = (d.toMillis() + 59_999) / 60_000
        val (days, hours, mins) = Triple((minutes / 1_440).toInt(), (minutes % 1_440 / 60).toInt(), (minutes % 60).toInt())
        val length = when {
            days > 0 && hours > 0 -> res.getString(R.string.alarm_in_dh, days, hours)
            days > 0 -> res.getString(R.string.alarm_in_d, days)
            hours > 0 && mins > 0 -> res.getString(R.string.alarm_in_hm, hours, mins)
            hours > 0 -> res.getString(R.string.alarm_in_h, hours)
            else -> res.getString(R.string.alarm_in_min, mins)
        }
        return res.getString(R.string.alarm_rings_in, length)
    }

    fun minutes(n: Int): String = res.getString(R.string.alarm_in_min, n)

    /** A prayer wheel's row: "20 min before", "At the time". */
    fun offset(min: Int): String = when {
        min < 0 -> res.getString(R.string.alarm_min_before, -min)
        min > 0 -> res.getString(R.string.alarm_min_after, min)
        else -> res.getString(R.string.alarm_at_the_time)
    }

    fun rise(sec: Int, atOnce: String): String = when {
        sec == 0 -> atOnce
        sec < 60 -> res.getString(R.string.alarm_rise_sec, sec)
        else -> minutes(sec / 60)
    }

    fun taskName(task: AlarmTask): String = res.getString(
        when (task) {
            is AlarmTask.Math -> R.string.alarm_task_math
            is AlarmTask.Shake -> R.string.alarm_task_shake
            is AlarmTask.Code -> R.string.alarm_task_code
            is AlarmTask.Steps -> R.string.alarm_task_steps
            is AlarmTask.Memory -> R.string.alarm_task_memory
            is AlarmTask.Typing -> R.string.alarm_task_typing
        },
    )

    /** What a task asks for: "Medium · 3 problems". [codes]: the saved codes' names by id. */
    fun task(task: AlarmTask, codes: Map<Long, String> = emptyMap()): String = when (task) {
        is AlarmTask.Math -> both(level(task.level), res.getQuantityString(R.plurals.alarm_problems, task.count, task.count))
        is AlarmTask.Shake -> both(strength(task.strength), res.getQuantityString(R.plurals.alarm_shakes, task.count, task.count))
        is AlarmTask.Code -> task.codeIds.mapNotNull { codes[it] }.joinToString(", ").ifEmpty { res.getString(R.string.alarm_code_none) }
        is AlarmTask.Steps -> res.getQuantityString(R.plurals.alarm_steps, task.count, task.count)
        is AlarmTask.Memory -> both(board(task.size), res.getQuantityString(R.plurals.alarm_rounds_n, task.rounds, task.rounds))
        is AlarmTask.Typing -> both(task.phrase, res.getQuantityString(R.plurals.alarm_times_n, task.times, task.times))
    }

    fun level(level: MathLevel): String = res.getString(
        when (level) {
            MathLevel.EASY -> R.string.alarm_level_easy
            MathLevel.MEDIUM -> R.string.alarm_level_medium
            MathLevel.HARD -> R.string.alarm_level_hard
        },
    )

    fun strength(strength: ShakeStrength): String = res.getString(
        when (strength) {
            ShakeStrength.GENTLE -> R.string.alarm_strength_gentle
            ShakeStrength.NORMAL -> R.string.alarm_strength_normal
            ShakeStrength.STRONG -> R.string.alarm_strength_strong
        },
    )

    fun board(size: Int): String = res.getString(R.string.alarm_board_size, size, size)

    /** The list's line for a hard alarm: "hard: shake, barcode". */
    fun hardWith(tasks: List<AlarmTask>): String =
        res.getString(R.string.alarm_hard_with, tasks.joinToString(", ") { taskName(it).lowercase(res.configuration.locales[0]) })

    private fun both(a: String, b: String) = res.getString(R.string.alarm_two_parts, a, b)
}
