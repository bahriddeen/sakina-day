package so.mindful.prayer

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test

/** Calendar days: midnight to midnight, prayers in the order Fajr → Isha. */
class DayScheduleFactoryTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private fun at(date: LocalDate, hhmm: String): Instant =
        LocalDateTime.parse("${date}T$hhmm").atZone(zone).toInstant()

    /** Same clock times every day: Fajr 05:16, Sunrise 06:32, Dhuhr 12:10, Asr 16:02, Maghrib 17:48, Isha 19:03. */
    private val source = PrayerTimesSource { d ->
        CivilPrayerTimes(d, at(d, "05:16"), at(d, "06:32"), at(d, "12:10"), at(d, "16:02"), at(d, "17:48"), at(d, "19:03"))
    }
    private val factory = DayScheduleFactory(source, zone)
    private val oct12 = LocalDate.of(2026, 10, 12)
    private val oct13 = LocalDate.of(2026, 10, 13)

    @Test fun dayIsTheCalendarDate() {
        assertThat(factory.dayOf(at(oct12, "17:47"))).isEqualTo(oct12)
        assertThat(factory.dayOf(at(oct12, "23:11"))).isEqualTo(oct12)
        assertThat(factory.dayOf(at(oct13, "00:30"))).isEqualTo(oct13)
    }

    @Test fun scheduleRunsMidnightToMidnightWithThatDaysPrayers() {
        val s = factory.schedule(oct13)
        assertThat(s.start).isEqualTo(at(oct13, "00:00"))
        assertThat(s.end).isEqualTo(at(oct13.plusDays(1), "00:00"))
        assertThat(s.timeOf(Prayer.FAJR)).isEqualTo(at(oct13, "05:16"))
        assertThat(s.timeOf(Prayer.MAGHRIB)).isEqualTo(at(oct13, "17:48"))
        assertThat(s.timeOf(Prayer.ISHA)).isEqualTo(at(oct13, "19:03"))
    }

    @Test fun prayerOrderIsFajrToIsha() {
        assertThat(Prayer.DAY_ORDER).containsExactly(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA).inOrder()
    }

    @Test fun currentPeriodNullBeforeFajrAndAfterSunrise() {
        assertThat(factory.currentPeriod(at(oct12, "23:11"))).isEqualTo(Prayer.ISHA)
        assertThat(factory.currentPeriod(at(oct13, "00:30"))).isNull()
        assertThat(factory.currentPeriod(at(oct13, "05:30"))).isEqualTo(Prayer.FAJR)
        assertThat(factory.currentPeriod(at(oct13, "09:00"))).isNull()
        assertThat(factory.currentPeriod(at(oct13, "12:10"))).isEqualTo(Prayer.DHUHR)
    }

    @Test fun nextWrapsToTomorrowsFajr() {
        assertThat(factory.next(at(oct12, "23:11"))).isEqualTo(Prayer.FAJR to at(oct13, "05:16"))
        assertThat(factory.next(at(oct13, "00:30"))).isEqualTo(Prayer.FAJR to at(oct13, "05:16"))
        assertThat(factory.next(at(oct13, "17:00"))).isEqualTo(Prayer.MAGHRIB to at(oct13, "17:48"))
    }
}
