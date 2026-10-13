package so.mindful.prayer

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One calendar day, midnight to midnight, with that date's prayer times. */
data class DaySchedule(
    val day: LocalDate,
    val start: Instant,
    val end: Instant,
    val times: Map<Prayer, Instant>,
) {
    fun timeOf(prayer: Prayer): Instant = times.getValue(prayer)
}

class DayScheduleFactory(private val source: PrayerTimesSource, private val zone: ZoneId) {

    fun dayOf(instant: Instant): LocalDate = instant.atZone(zone).toLocalDate()

    fun schedule(day: LocalDate): DaySchedule {
        val t = source.timesOn(day)
        return DaySchedule(
            day = day,
            start = day.atStartOfDay(zone).toInstant(),
            end = day.plusDays(1).atStartOfDay(zone).toInstant(),
            times = Prayer.entries.associateWith { t[it] },
        )
    }

    /** The salah whose time has started; null between midnight and Fajr and between sunrise and Dhuhr. */
    fun currentPeriod(instant: Instant): Prayer? {
        val last = schedule(dayOf(instant)).times.entries
            .filter { it.value <= instant }
            .maxByOrNull { it.value }
            ?.key
        return if (last == Prayer.SUNRISE) null else last
    }

    /** The next salah strictly after [instant]; after Isha that is tomorrow's Fajr. */
    fun next(instant: Instant): Pair<Prayer, Instant> {
        val today = schedule(dayOf(instant))
        return Prayer.DAY_ORDER.map { it to today.timeOf(it) }.firstOrNull { it.second > instant }
            ?: (Prayer.FAJR to schedule(today.day.plusDays(1)).timeOf(Prayer.FAJR))
    }
}
