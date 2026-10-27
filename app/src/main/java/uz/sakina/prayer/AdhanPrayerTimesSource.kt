package uz.sakina.prayer

import com.batoulapps.adhan.CalculationMethod
import com.batoulapps.adhan.CalculationParameters
import com.batoulapps.adhan.Coordinates
import com.batoulapps.adhan.HighLatitudeRule
import com.batoulapps.adhan.Madhab
import com.batoulapps.adhan.PrayerTimes
import com.batoulapps.adhan.data.DateComponents
import java.time.LocalDate

class AdhanPrayerTimesSource(private val settings: PrayerSettings) : PrayerTimesSource {
    private val coordinates = Coordinates(settings.latitude, settings.longitude)
    private val nearest = Coordinates(settings.latitude.coerceIn(-NEAREST_LATITUDE, NEAREST_LATITUDE), settings.longitude)
    private val params: CalculationParameters = settings.method.toAdhan().parameters.apply {
        madhab = when (settings.madhhab) {
            Madhhab.HANAFI -> Madhab.HANAFI
            Madhhab.SHAFII -> Madhab.SHAFI
        }
        highLatitudeRule = when (settings.highLatRule) {
            HighLatRule.MIDDLE_OF_NIGHT -> HighLatitudeRule.MIDDLE_OF_THE_NIGHT
            HighLatRule.SEVENTH_OF_NIGHT -> HighLatitudeRule.SEVENTH_OF_THE_NIGHT
            HighLatRule.ANGLE_BASED -> HighLatitudeRule.TWILIGHT_ANGLE
        }
    }
    private val cache = HashMap<LocalDate, CivilPrayerTimes>()

    override fun timesOn(date: LocalDate): CivilPrayerTimes = synchronized(cache) {
        cache.getOrPut(date) { compute(date) }
    }

    /**
     * In polar day or night the sun neither sets nor rises, and the library then gives no times at all; on the days
     * around them the sun stays so low that it puts Asr after Maghrib. Those days take the times of the nearest
     * latitude that has every time in order, at the same longitude.
     */
    private fun compute(date: LocalDate): CivilPrayerTimes {
        val t = checkNotNull(timesAt(coordinates, date) ?: timesAt(nearest, date)) { "No prayer times at $nearest on $date" }
        return CivilPrayerTimes(
            date = date,
            fajr = t.fajr.toInstant(),
            sunrise = t.sunrise.toInstant(),
            dhuhr = t.dhuhr.toInstant(),
            asr = t.asr.toInstant(),
            maghrib = t.maghrib.toInstant(),
            isha = t.isha.toInstant(),
        )
    }

    private fun timesAt(at: Coordinates, date: LocalDate): PrayerTimes? =
        PrayerTimes(at, DateComponents(date.year, date.monthValue, date.dayOfMonth), params)
            .takeIf { t ->
                val times = listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha)
                times.all { it != null } && times.zipWithNext().all { (a, b) -> a.before(b) }
            }
}

/** Degrees north or south up to which the sun rises and sets on every day of the year. */
private const val NEAREST_LATITUDE = 65.0

private fun CalcMethod.toAdhan(): CalculationMethod = when (this) {
    CalcMethod.MWL -> CalculationMethod.MUSLIM_WORLD_LEAGUE
    CalcMethod.ISNA -> CalculationMethod.NORTH_AMERICA
    CalcMethod.EGYPTIAN -> CalculationMethod.EGYPTIAN
    CalcMethod.KARACHI -> CalculationMethod.KARACHI
    CalcMethod.UMM_AL_QURA -> CalculationMethod.UMM_AL_QURA
    CalcMethod.DUBAI -> CalculationMethod.DUBAI
    CalcMethod.MOONSIGHTING -> CalculationMethod.MOON_SIGHTING_COMMITTEE
    CalcMethod.KUWAIT -> CalculationMethod.KUWAIT
    CalcMethod.QATAR -> CalculationMethod.QATAR
    CalcMethod.SINGAPORE -> CalculationMethod.SINGAPORE
}
