package uz.sakina.prayer

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import org.junit.Test

class AdhanPrayerTimesSourceTest {
    private val tashkent = ZoneId.of("Asia/Tashkent")
    private val settings = PrayerSettings(
        latitude = 41.31, longitude = 69.28, zone = tashkent,
        method = CalcMethod.ISNA, highLatRule = HighLatRule.MIDDLE_OF_NIGHT, madhhab = Madhhab.HANAFI,
    )

    private fun local(i: Instant): LocalTime = i.atZone(tashkent).toLocalTime().truncatedTo(ChronoUnit.MINUTES)

    @Test
    fun matchesTheOriginalAppWithinAMinute() {
        val source = AdhanPrayerTimesSource(settings)
        val oct12 = source.timesOn(LocalDate.of(2026, 10, 12))
        val oct13 = source.timesOn(LocalDate.of(2026, 10, 13))
        // today.jpeg shows Maghrib 17:48, Isha 19:03, Fajr 05:16.
        assertThat(local(oct12.maghrib)).isEqualTo(LocalTime.of(17, 47))
        assertThat(local(oct12.isha)).isEqualTo(LocalTime.of(19, 3))
        assertThat(local(oct13.fajr)).isEqualTo(LocalTime.of(5, 16))
    }

    @Test
    fun hanafiAsrIsLaterThanShafii() {
        val date = LocalDate.of(2026, 10, 13)
        val hanafi = AdhanPrayerTimesSource(settings).timesOn(date)
        val shafii = AdhanPrayerTimesSource(settings.copy(madhhab = Madhhab.SHAFII)).timesOn(date)
        assertThat(hanafi.asr).isGreaterThan(shafii.asr)
    }

    // Polar day and night: the sun neither sets nor rises, so the times come from the nearest latitude that has them (AUD-005).
    @Test
    fun polarDayAndNightUseTheNearestLatitudeWithPrayerTimes() {
        val norilsk = PrayerSettings(
            latitude = 69.35, longitude = 88.2, zone = ZoneId.of("Asia/Krasnoyarsk"),
            method = CalcMethod.MWL, highLatRule = HighLatRule.SEVENTH_OF_NIGHT, madhhab = Madhhab.HANAFI,
        )
        val source = AdhanPrayerTimesSource(norilsk)
        val atNearest = AdhanPrayerTimesSource(norilsk.copy(latitude = 65.0))
        fun minutes(t: CivilPrayerTimes) = listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha).map { it.truncatedTo(ChronoUnit.MINUTES) }
        for (date in listOf(LocalDate.of(2026, 6, 21), LocalDate.of(2026, 12, 21))) {
            val t = source.timesOn(date)
            assertThat(minutes(t)).isInStrictOrder()
            assertThat(minutes(t)).isEqualTo(minutes(atNearest.timesOn(date)))
        }
    }

    @Test
    fun everyDayOfTheYearHasTimesInsideTheArcticCircle() {
        val source = AdhanPrayerTimesSource(settings.copy(latitude = 69.35, longitude = 88.2, zone = ZoneId.of("Asia/Krasnoyarsk")))
        var date = LocalDate.of(2026, 1, 1)
        while (date.year == 2026) {
            val t = source.timesOn(date)
            assertThat(listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha)).isInStrictOrder()
            date = date.plusDays(1)
        }
    }

    @Test
    fun theSouthernPolarRegionUsesTheNearestLatitudeToo() {
        val t = AdhanPrayerTimesSource(settings.copy(latitude = -70.0, longitude = 2.5, zone = ZoneId.of("UTC"))).timesOn(LocalDate.of(2026, 6, 21))
        assertThat(listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha)).isInStrictOrder()
    }

    @Test
    fun timesAreInChronologicalOrderForEveryMethod() {
        val date = LocalDate.of(2026, 3, 1)
        for (method in CalcMethod.entries) {
            val t = AdhanPrayerTimesSource(settings.copy(method = method)).timesOn(date)
            assertThat(listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha)).isInStrictOrder()
        }
    }
}
