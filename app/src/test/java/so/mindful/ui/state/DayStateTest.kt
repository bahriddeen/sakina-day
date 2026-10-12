package so.mindful.ui.state

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test
import so.mindful.data.settings.AppSettings
import so.mindful.prayer.CalcMethod
import so.mindful.prayer.Prayer

class DayStateTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(zone).toInstant()
    private val located = AppSettings(latitude = 41.31, longitude = 69.28, timezone = "Asia/Tashkent", method = CalcMethod.ISNA)

    @Test
    fun withoutLocationTodayIsTheCivilDateAndThereIsNoSchedule() {
        val s = DayState.from(AppSettings(timezone = "Asia/Tashkent"), at("2026-10-12T23:11"))
        assertThat(s.today).isEqualTo(LocalDate.of(2026, 10, 12))
        assertThat(s.hasLocation).isFalse()
        assertThat(s.schedule(s.today)).isNull()
        assertThat(s.next).isNull()
    }

    @Test
    fun withLocationTodayFollowsMaghrib() {
        val s = DayState.from(located, at("2026-10-12T23:11"))
        assertThat(s.today).isEqualTo(LocalDate.of(2026, 10, 13))
        assertThat(s.currentPeriod).isEqualTo(Prayer.ISHA)
        assertThat(s.next!!.first).isEqualTo(Prayer.FAJR)
        assertThat(s.schedule(s.today)!!.timeOf(Prayer.ISHA)).isLessThan(at("2026-10-12T23:11"))
    }

    @Test
    fun hijriUsesTheUserOffset() {
        val s = DayState.from(located.copy(hijriOffset = -1), at("2026-10-12T23:11"))
        assertThat(s.hijri(s.today).day).isEqualTo(1)
    }
}
