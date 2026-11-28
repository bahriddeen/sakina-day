package uz.sakina.prayer

import java.time.Duration
import java.time.Instant
import kotlinx.serialization.Serializable

/** The voluntary prayers with a reminder of their own. Not part of [Prayer]: they are never ticked or made up. */
enum class Nafl { DUHA, TAHAJJUD }

/** When the Duha reminder comes. The names are stored in settings and backups: never rename one. */
@Serializable enum class DuhaReminder { OFF, AFTER_SUNRISE_20, AFTER_SUNRISE_45, AFTER_SUNRISE_60, HALFWAY }

/** When the Tahajjud reminder comes. The names are stored in settings and backups: never rename one. */
@Serializable enum class TahajjudReminder { OFF, BEFORE_FAJR_30, BEFORE_FAJR_60, BEFORE_FAJR_90, LAST_THIRD }

/** The moment of each reminder, from the prayer times around it; null when there is none to send. */
object NaflTimes {

    /** On [day], after sunrise. Never at or after Dhuhr. */
    fun duha(day: DaySchedule, choice: DuhaReminder): Instant? {
        val sunrise = day.timeOf(Prayer.SUNRISE)
        val at = when (choice) {
            DuhaReminder.OFF -> return null
            DuhaReminder.AFTER_SUNRISE_20 -> sunrise.plus(Duration.ofMinutes(20))
            DuhaReminder.AFTER_SUNRISE_45 -> sunrise.plus(Duration.ofMinutes(45))
            DuhaReminder.AFTER_SUNRISE_60 -> sunrise.plus(Duration.ofMinutes(60))
            DuhaReminder.HALFWAY -> sunrise.plus(Duration.between(sunrise, day.timeOf(Prayer.DHUHR)).dividedBy(2))
        }
        return at.takeIf { it < day.timeOf(Prayer.DHUHR) }
    }

    /**
     * In the night that ends at [day]'s Fajr and began at [previous]'s Maghrib, so it may fall before midnight.
     * Never at or before that night's Isha.
     */
    fun tahajjud(previous: DaySchedule, day: DaySchedule, choice: TahajjudReminder): Instant? {
        val minutesBeforeFajr = when (choice) {
            TahajjudReminder.OFF -> return null
            TahajjudReminder.BEFORE_FAJR_30 -> 30L
            TahajjudReminder.BEFORE_FAJR_60 -> 60L
            TahajjudReminder.BEFORE_FAJR_90 -> 90L
            TahajjudReminder.LAST_THIRD -> null
        }
        val fajr = day.timeOf(Prayer.FAJR)
        val maghrib = previous.timeOf(Prayer.MAGHRIB)
        val at = if (minutesBeforeFajr != null) fajr.minus(Duration.ofMinutes(minutesBeforeFajr))
        else maghrib.plus(Duration.between(maghrib, fajr).multipliedBy(2).dividedBy(3))
        return at.takeIf { it > previous.timeOf(Prayer.ISHA) }
    }
}
