package so.mindful.prayer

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

    @Test
    fun timesAreInChronologicalOrderForEveryMethod() {
        val date = LocalDate.of(2026, 3, 1)
        for (method in CalcMethod.entries) {
            val t = AdhanPrayerTimesSource(settings.copy(method = method)).timesOn(date)
            assertThat(listOf(t.fajr, t.sunrise, t.dhuhr, t.asr, t.maghrib, t.isha)).isInStrictOrder()
        }
    }
}
