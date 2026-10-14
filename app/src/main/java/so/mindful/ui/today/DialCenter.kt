package so.mindful.ui.today

import java.time.Duration
import java.time.Instant
import so.mindful.prayer.DaySchedule
import so.mindful.prayer.Prayer

/** What the middle of the prayer dial says. */
sealed interface DialCenter {
    /** Today: the next prayer and the minutes left until it (a part minute counts as a whole one). */
    data class Countdown(val prayer: Prayer, val at: Instant, val minutes: Long) : DialCenter

    /** Any other day: that day's Fajr and Maghrib, since a countdown from now would run into days. */
    data class Times(val fajr: Instant, val maghrib: Instant) : DialCenter
}

fun dialCenter(isToday: Boolean, next: Pair<Prayer, Instant>?, schedule: DaySchedule, now: Instant): DialCenter {
    if (!isToday || next == null) return DialCenter.Times(schedule.timeOf(Prayer.FAJR), schedule.timeOf(Prayer.MAGHRIB))
    val remaining = Duration.between(now, next.second).let { if (it.isNegative) Duration.ZERO else it }
    val minutes = remaining.toMinutes() + if (remaining.seconds % 60 > 0) 1 else 0
    return DialCenter.Countdown(next.first, next.second, minutes)
}

/** Night on the dial: from Maghrib until sunrise, when the "now" marker is a moon instead of a sun. */
fun isNight(schedule: DaySchedule, now: Instant): Boolean =
    now >= schedule.timeOf(Prayer.MAGHRIB) || now < schedule.timeOf(Prayer.SUNRISE)
