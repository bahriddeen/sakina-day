package uz.sakina.ui.state

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test
import uz.sakina.data.settings.AppSettings
import uz.sakina.prayer.CalcMethod
import uz.sakina.prayer.Prayer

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
    fun withLocationTodayIsStillTheCalendarDate() {
        val s = DayState.from(located, at("2026-10-12T23:11"))
        assertThat(s.today).isEqualTo(LocalDate.of(2026, 10, 12))
        assertThat(s.currentPeriod).isEqualTo(Prayer.ISHA)
        assertThat(s.next!!.first).isEqualTo(Prayer.FAJR)
        assertThat(s.next!!.second).isGreaterThan(at("2026-10-13T00:00"))
    }

    @Test
    fun hijriUsesTheUserOffset() {
        val s = DayState.from(located.copy(hijriOffset = 1), at("2026-10-12T12:00"))
        assertThat(s.hijri(s.today).day).isEqualTo(2)
    }

    @Test
    fun anUnknownTimezoneIdFallsBackInsteadOfCrashing() {
        // E.g. a backup made on a phone whose time zone database knows a zone this phone doesn't.
        val s = DayState.from(located.copy(timezone = "America/Nowhere_Yet"), at("2026-10-12T12:00"))
        assertThat(s.zone).isEqualTo(ZoneId.systemDefault())
        assertThat(s.schedule(s.today)).isNotNull()
    }
}
