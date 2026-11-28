package uz.sakina.prayer

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import org.junit.Test
import uz.sakina.data.settings.AppSettings
import uz.sakina.util.MindfulJson

class NaflTimesTest {
    private fun at(text: String): Instant = Instant.parse("${text}:00Z")
    private fun schedule(day: String, vararg times: Pair<Prayer, String>) = DaySchedule(
        LocalDate.parse(day), at("${day}T00:00"), at("${day}T00:00").plus(Duration.ofDays(1)),
        times.associate { it.first to at(it.second) },
    )
    private val previous = schedule("2026-11-27", Prayer.MAGHRIB to "2026-11-27T17:00", Prayer.ISHA to "2026-11-27T18:30")
    private val day = schedule("2026-11-28", Prayer.FAJR to "2026-11-28T06:00", Prayer.SUNRISE to "2026-11-28T07:30", Prayer.DHUHR to "2026-11-28T12:10")

    @Test fun duhaChoices() {
        assertThat(NaflTimes.duha(day, DuhaReminder.OFF)).isNull()
        assertThat(NaflTimes.duha(day, DuhaReminder.AFTER_SUNRISE_20)).isEqualTo(at("2026-11-28T07:50"))
        assertThat(NaflTimes.duha(day, DuhaReminder.AFTER_SUNRISE_45)).isEqualTo(at("2026-11-28T08:15"))
        assertThat(NaflTimes.duha(day, DuhaReminder.AFTER_SUNRISE_60)).isEqualTo(at("2026-11-28T08:30"))
        assertThat(NaflTimes.duha(day, DuhaReminder.HALFWAY)).isEqualTo(at("2026-11-28T09:50"))
    }

    @Test fun duhaNeverReachesDhuhr() {
        val short = schedule("2026-12-21", Prayer.SUNRISE to "2026-12-21T11:10", Prayer.DHUHR to "2026-12-21T12:10")
        assertThat(NaflTimes.duha(short, DuhaReminder.AFTER_SUNRISE_60)).isNull()
        assertThat(NaflTimes.duha(short, DuhaReminder.AFTER_SUNRISE_45)).isEqualTo(at("2026-12-21T11:55"))
    }

    @Test fun tahajjudChoices() {
        assertThat(NaflTimes.tahajjud(previous, day, TahajjudReminder.OFF)).isNull()
        assertThat(NaflTimes.tahajjud(previous, day, TahajjudReminder.BEFORE_FAJR_30)).isEqualTo(at("2026-11-28T05:30"))
        assertThat(NaflTimes.tahajjud(previous, day, TahajjudReminder.BEFORE_FAJR_60)).isEqualTo(at("2026-11-28T05:00"))
        assertThat(NaflTimes.tahajjud(previous, day, TahajjudReminder.BEFORE_FAJR_90)).isEqualTo(at("2026-11-28T04:30"))
        // Maghrib 17:00 to Fajr 06:00 is 13 h; two thirds of it have passed at 01:40.
        assertThat(NaflTimes.tahajjud(previous, day, TahajjudReminder.LAST_THIRD)).isEqualTo(at("2026-11-28T01:40"))
    }

    @Test fun tahajjudNeverReachesIsha() {
        val lateIsha = schedule("2026-11-27", Prayer.MAGHRIB to "2026-11-27T17:00", Prayer.ISHA to "2026-11-28T04:30")
        assertThat(NaflTimes.tahajjud(lateIsha, day, TahajjudReminder.BEFORE_FAJR_90)).isNull()
        assertThat(NaflTimes.tahajjud(lateIsha, day, TahajjudReminder.BEFORE_FAJR_60)).isEqualTo(at("2026-11-28T05:00"))
    }

    @Test fun theLastThirdMayStartBeforeMidnight() {
        val early = schedule("2026-11-27", Prayer.MAGHRIB to "2026-11-27T14:00", Prayer.ISHA to "2026-11-27T15:30")
        val fajrAtTwo = schedule("2026-11-28", Prayer.FAJR to "2026-11-28T02:00")
        assertThat(NaflTimes.tahajjud(early, fajrAtTwo, TahajjudReminder.LAST_THIRD)).isEqualTo(at("2026-11-27T22:00"))
    }

    @Test fun olderSettingsLoadWithBothOff() {
        val old = MindfulJson.decodeFromString(AppSettings.serializer(), """{"city":"Andijon"}""")
        assertThat(old.duha).isEqualTo(DuhaReminder.OFF)
        assertThat(old.tahajjud).isEqualTo(TahajjudReminder.OFF)
        val chosen = old.copy(duha = DuhaReminder.HALFWAY, tahajjud = TahajjudReminder.LAST_THIRD)
        assertThat(MindfulJson.decodeFromString(AppSettings.serializer(), MindfulJson.encodeToString(AppSettings.serializer(), chosen))).isEqualTo(chosen)
    }
}
