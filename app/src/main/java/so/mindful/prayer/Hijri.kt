package so.mindful.prayer

import java.time.LocalDate
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField

data class HijriDate(val year: Int, val month: Int, val day: Int)

object Hijri {
    /** Umm al-Qura date of the Islamic day keyed by [day], shifted by the user's [offsetDays]. */
    fun of(day: LocalDate, offsetDays: Int = 0): HijriDate {
        val h = HijrahDate.from(day.plusDays(offsetDays.toLong()))
        return HijriDate(
            year = h.get(ChronoField.YEAR),
            month = h.get(ChronoField.MONTH_OF_YEAR),
            day = h.get(ChronoField.DAY_OF_MONTH),
        )
    }
}
