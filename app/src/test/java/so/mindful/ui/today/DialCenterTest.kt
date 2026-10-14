package so.mindful.ui.today

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Test
import so.mindful.prayer.DaySchedule
import so.mindful.prayer.Prayer

class DialCenterTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private val today = LocalDate.of(2026, 10, 14)

    private fun at(day: LocalDate, h: Int, m: Int = 0) = day.atTime(LocalTime.of(h, m)).atZone(zone).toInstant()

    private fun schedule(day: LocalDate) = DaySchedule(
        day, day.atStartOfDay(zone).toInstant(), day.plusDays(1).atStartOfDay(zone).toInstant(),
        mapOf(
            Prayer.FAJR to at(day, 5, 30), Prayer.SUNRISE to at(day, 6, 50), Prayer.DHUHR to at(day, 12, 20),
            Prayer.ASR to at(day, 15, 40), Prayer.MAGHRIB to at(day, 17, 55), Prayer.ISHA to at(day, 19, 15),
        ),
    )

    @Test fun todayCountsDownToTheNextPrayer() {
        val now = at(today, 10, 16)
        val c = dialCenter(isToday = true, next = Prayer.DHUHR to at(today, 12, 20), schedule = schedule(today), now = now)
        assertThat(c).isEqualTo(DialCenter.Countdown(Prayer.DHUHR, at(today, 12, 20), minutes = 124))
    }

    @Test fun anotherDayShowsItsOwnTimesNotAMultiDayCountdown() {
        // Looking at tomorrow at 4 am used to count down to tomorrow's midnight: 44 hours.
        val now = at(today, 4, 0)
        val tomorrow = today.plusDays(1)
        val c = dialCenter(isToday = false, next = Prayer.FAJR to at(today, 5, 30), schedule = schedule(tomorrow), now = now)
        assertThat(c).isEqualTo(DialCenter.Times(fajr = at(tomorrow, 5, 30), maghrib = at(tomorrow, 17, 55)))
    }

    @Test fun aPartMinuteRoundsUp() {
        val now = at(today, 12, 19).plusSeconds(1)
        val c = dialCenter(isToday = true, next = Prayer.DHUHR to at(today, 12, 20), schedule = schedule(today), now = now)
        assertThat((c as DialCenter.Countdown).minutes).isEqualTo(1)
    }

    @Test fun theNowMarkerIsAMoonFromMaghribUntilSunrise() {
        val s = schedule(today)
        assertThat(isNight(s, at(today, 17, 54))).isFalse()
        assertThat(isNight(s, at(today, 17, 55))).isTrue()
        assertThat(isNight(s, at(today, 23, 30))).isTrue()
        assertThat(isNight(s, at(today, 5, 40))).isTrue()
        assertThat(isNight(s, at(today, 6, 50))).isFalse()
    }
}
