package so.mindful.prayer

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

    private fun compute(date: LocalDate): CivilPrayerTimes {
        val t = PrayerTimes(coordinates, DateComponents(date.year, date.monthValue, date.dayOfMonth), params)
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
}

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
