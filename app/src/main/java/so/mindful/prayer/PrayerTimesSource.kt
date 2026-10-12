package so.mindful.prayer

import java.time.Instant
import java.time.LocalDate

/** Prayer times for one civil (midnight-to-midnight) date. */
data class CivilPrayerTimes(
    val date: LocalDate,
    val fajr: Instant,
    val sunrise: Instant,
    val dhuhr: Instant,
    val asr: Instant,
    val maghrib: Instant,
    val isha: Instant,
) {
    operator fun get(prayer: Prayer): Instant = when (prayer) {
        Prayer.FAJR -> fajr
        Prayer.SUNRISE -> sunrise
        Prayer.DHUHR -> dhuhr
        Prayer.ASR -> asr
        Prayer.MAGHRIB -> maghrib
        Prayer.ISHA -> isha
    }
}

fun interface PrayerTimesSource {
    fun timesOn(date: LocalDate): CivilPrayerTimes
}
