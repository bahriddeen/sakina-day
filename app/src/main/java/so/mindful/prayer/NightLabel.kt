package so.mindful.prayer

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Named nights begin at Maghrib of the evening before their day. With calendar days, they are shown on
 * the evening of [forEvening]'s date: Thursday evening is Friday night; the evening of 20 Ramadan opens night 21.
 */
sealed interface NightLabel {
    data object FridayNight : NightLabel
    /** An odd night of the last ten of Ramadan, when Laylat al-Qadr is sought. */
    data class QadrNight(val night: Int) : NightLabel

    companion object {
        fun forEvening(date: LocalDate, hijriOfThatDay: HijriDate): NightLabel? {
            val d = hijriOfThatDay.day
            if (hijriOfThatDay.month == 9 && d in 20..28 && d % 2 == 0) return QadrNight(d + 1)
            if (date.dayOfWeek == DayOfWeek.THURSDAY) return FridayNight
            return null
        }
    }
}
