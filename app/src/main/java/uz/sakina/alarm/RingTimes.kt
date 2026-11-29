@file:UseSerializers(InstantSerializer::class, LocalDateSerializer::class)

package uz.sakina.alarm

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import uz.sakina.prayer.DayScheduleFactory
import uz.sakina.prayer.Prayer
import uz.sakina.util.InstantSerializer
import uz.sakina.util.LocalDateSerializer

/** One ring of an alarm: the [day] it belongs to (the prayer's date for a prayer alarm) and when. */
@Serializable
data class Occurrence(val day: LocalDate, val at: Instant)

/** When an alarm rings. Pure: the phone's zone and the saved city's prayers are given. */
object RingTimes {
    /** How far ahead [next] looks: a weekly alarm is at most a week away. */
    private val HORIZON: Duration = Duration.ofDays(9)

    /** The rings after [from] and up to [until], oldest first. Without a location ([prayers] null) a prayer alarm has none. */
    fun occurrences(alarm: Alarm, zone: ZoneId, prayers: DayScheduleFactory?, from: Instant, until: Instant): List<Occurrence> {
        if (!alarm.repeats) {
            return listOfNotNull(once(alarm, zone, prayers)).filter { it.at > from && it.at <= until }
        }
        return days(from, until, alarm.time, zone, prayers)
            .filter { it.dayOfWeek.value in alarm.days }
            .mapNotNull { day -> timeOn(alarm.time, day, zone, prayers)?.let { Occurrence(day, it) } }
            .filter { it.at > from && it.at <= until && it.at > alarm.since }
            .sortedBy { it.at }
            .toList()
    }

    fun next(alarm: Alarm, zone: ZoneId, prayers: DayScheduleFactory?, from: Instant): Occurrence? =
        occurrences(alarm, zone, prayers, from, from.plus(HORIZON)).firstOrNull()

    /** The one ring of an alarm without days: the first after it was saved. It doesn't move on once it has passed. */
    private fun once(alarm: Alarm, zone: ZoneId, prayers: DayScheduleFactory?): Occurrence? =
        days(alarm.since, alarm.since.plus(Duration.ofDays(2)), alarm.time, zone, prayers)
            .mapNotNull { day -> timeOn(alarm.time, day, zone, prayers)?.let { Occurrence(day, it) } }
            .filter { it.at > alarm.since }
            .minByOrNull { it.at }

    /** Every date whose ring could fall between the two: a day more on each side, as a prayer's offset can cross midnight. */
    private fun days(from: Instant, until: Instant, time: AlarmTime, zone: ZoneId, prayers: DayScheduleFactory?): Sequence<LocalDate> {
        val dayOf: (Instant) -> LocalDate = if (time is AlarmTime.AtPrayer && prayers != null) prayers::dayOf else { i -> i.atZone(zone).toLocalDate() }
        val last = dayOf(until).plusDays(1)
        return generateSequence(dayOf(from).minusDays(1)) { it.plusDays(1) }.takeWhile { !it.isAfter(last) }
    }

    private fun timeOn(time: AlarmTime, day: LocalDate, zone: ZoneId, prayers: DayScheduleFactory?): Instant? = when (time) {
        // A time the clock skips rings just after the jump; one it repeats rings at the first.
        is AlarmTime.Fixed -> day.atStartOfDay().plusMinutes(time.minuteOfDay.toLong()).atZone(zone).toInstant()
        // The prayer library leaves stray milliseconds in its times, different on every call.
        is AlarmTime.AtPrayer -> prayers?.let { anchor(time.anchor, day, it).truncatedTo(ChronoUnit.SECONDS).plus(Duration.ofMinutes(time.offsetMin.toLong())) }
    }

    private fun anchor(anchor: AlarmAnchor, day: LocalDate, prayers: DayScheduleFactory): Instant {
        val schedule = prayers.schedule(day)
        return when (anchor) {
            AlarmAnchor.FAJR -> schedule.timeOf(Prayer.FAJR)
            AlarmAnchor.SUNRISE -> schedule.timeOf(Prayer.SUNRISE)
            AlarmAnchor.DHUHR -> schedule.timeOf(Prayer.DHUHR)
            AlarmAnchor.ASR -> schedule.timeOf(Prayer.ASR)
            AlarmAnchor.MAGHRIB -> schedule.timeOf(Prayer.MAGHRIB)
            AlarmAnchor.ISHA -> schedule.timeOf(Prayer.ISHA)
            AlarmAnchor.LAST_THIRD -> {
                val maghrib = prayers.schedule(day.minusDays(1)).timeOf(Prayer.MAGHRIB)
                maghrib.plus(Duration.between(maghrib, schedule.timeOf(Prayer.FAJR)).multipliedBy(2).dividedBy(3))
            }
        }
    }
}
