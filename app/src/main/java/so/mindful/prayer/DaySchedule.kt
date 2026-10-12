package so.mindful.prayer

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One Islamic day keyed by the civil date it ends on: [Maghrib of day−1, Maghrib of day). */
data class DaySchedule(
    val day: LocalDate,
    val start: Instant,
    val end: Instant,
    val times: Map<Prayer, Instant>,
) {
    fun timeOf(prayer: Prayer): Instant = times.getValue(prayer)
}

class DayScheduleFactory(private val source: PrayerTimesSource, private val zone: ZoneId) {

    fun dayOf(instant: Instant): LocalDate {
        val civil = instant.atZone(zone).toLocalDate()
        return if (instant >= source.timesOn(civil).maghrib) civil.plusDays(1) else civil
    }

    fun schedule(day: LocalDate): DaySchedule {
        val prev = source.timesOn(day.minusDays(1))
        val cur = source.timesOn(day)
        return DaySchedule(
            day = day,
            start = prev.maghrib,
            end = cur.maghrib,
            times = mapOf(
                Prayer.MAGHRIB to prev.maghrib,
                Prayer.ISHA to prev.isha,
                Prayer.FAJR to cur.fajr,
                Prayer.SUNRISE to cur.sunrise,
                Prayer.DHUHR to cur.dhuhr,
                Prayer.ASR to cur.asr,
            ),
        )
    }

    /** The salah whose time has started and not been superseded; null between sunrise and Dhuhr. */
    fun currentPeriod(instant: Instant): Prayer? {
        val schedule = schedule(dayOf(instant))
        val last = schedule.times.entries
            .filter { it.value <= instant }
            .maxByOrNull { it.value }
            ?.key
        return if (last == Prayer.SUNRISE) null else last
    }

    /** The next salah strictly after [instant] (Sunrise is not a salah). */
    fun next(instant: Instant): Pair<Prayer, Instant> {
        val schedule = schedule(dayOf(instant))
        return Prayer.DAY_ORDER
            .map { it to schedule.timeOf(it) }
            .firstOrNull { it.second > instant }
            ?: (Prayer.MAGHRIB to schedule.end)
    }
}
