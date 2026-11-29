package uz.sakina.alarm

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test
import uz.sakina.prayer.AdhanPrayerTimesSource
import uz.sakina.prayer.CalcMethod
import uz.sakina.prayer.CivilPrayerTimes
import uz.sakina.prayer.DayScheduleFactory
import uz.sakina.prayer.HighLatRule
import uz.sakina.prayer.Madhhab
import uz.sakina.prayer.NaflTimes
import uz.sakina.prayer.Prayer
import uz.sakina.prayer.PrayerSettings
import uz.sakina.prayer.PrayerTimesSource
import uz.sakina.prayer.TahajjudReminder

/** When an alarm rings next: fixed times on the phone's clock, prayer times from the saved city. */
class RingTimesTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private fun at(text: String, z: ZoneId = zone): Instant = LocalDateTime.parse(text).atZone(z).toInstant()
    private val tuesday = at("2026-10-13T23:11")
    private fun week(from: Instant = tuesday) = from.plus(Duration.ofDays(7))

    private val source = PrayerTimesSource { d ->
        fun t(hhmm: String) = LocalDateTime.parse("${d}T$hhmm").atZone(zone).toInstant()
        CivilPrayerTimes(d, t("05:16"), t("06:32"), t("12:10"), t("16:02"), t("17:48"), t("19:03"))
    }
    private val prayers = DayScheduleFactory(source, zone)

    private fun fixed(hhmm: String, vararg days: Int, since: Instant = at("2026-10-01T00:00")) = Alarm(
        time = AlarmTime.Fixed(hhmm.substringBefore(':').toInt() * 60 + hhmm.substringAfter(':').toInt()), days = days.toSet(), since = since,
    )
    private fun prayer(anchor: AlarmAnchor, offset: Int, vararg days: Int, since: Instant = at("2026-10-01T00:00")) =
        Alarm(time = AlarmTime.AtPrayer(anchor, offset), days = days.toSet(), since = since)

    private val daily = intArrayOf(1, 2, 3, 4, 5, 6, 7)
    private fun rings(a: Alarm, from: Instant = tuesday, until: Instant = week(from), z: ZoneId = zone, p: DayScheduleFactory? = prayers) =
        RingTimes.occurrences(a, z, p, from, until)

    @Test fun everyDayRingsOnEachDayOfTheWeek() {
        val r = rings(fixed("05:00", *daily))
        assertThat(r).hasSize(7)
        assertThat(r.first()).isEqualTo(Occurrence(LocalDate.parse("2026-10-14"), at("2026-10-14T05:00")))
        assertThat(r.last().at).isEqualTo(at("2026-10-20T05:00"))
    }

    @Test fun laterTodayCounts() {
        assertThat(RingTimes.next(fixed("23:12", *daily), zone, prayers, tuesday)!!.at).isEqualTo(at("2026-10-13T23:12"))
    }

    /** The minute itself has started: it rang (or is being rung), so the next is tomorrow's. */
    @Test fun thisVeryMomentIsNotNext() {
        assertThat(RingTimes.next(fixed("23:11", *daily), zone, prayers, tuesday)!!.at).isEqualTo(at("2026-10-14T23:11"))
    }

    @Test fun onlyOnItsWeekdays() {
        val r = rings(fixed("05:00", 5, 1)) // Friday and Monday
        assertThat(r.map { it.day.toString() }).containsExactly("2026-10-16", "2026-10-19").inOrder()
    }

    @Test fun onceOnlyRingsTomorrowWhenTodaysTimeHasPassed() {
        val a = fixed("05:00", since = tuesday)
        assertThat(rings(a).map { it.at }).containsExactly(at("2026-10-14T05:00"))
    }

    @Test fun onceOnlyRingsTodayWhenItsTimeIsStillAhead() {
        assertThat(rings(fixed("23:30", since = tuesday)).map { it.at }).containsExactly(at("2026-10-13T23:30"))
    }

    /** Its one time doesn't roll over to the next day, so a ring missed while the phone was off is seen as missed. */
    @Test fun onceOnlyKeepsItsOneTimeAfterItHasPassed() {
        val a = fixed("05:00", since = tuesday)
        assertThat(RingTimes.next(a, zone, prayers, at("2026-10-14T05:00"))).isNull()
        assertThat(rings(a, from = at("2026-10-14T04:00"), until = at("2026-10-14T06:00")).map { it.at }).containsExactly(at("2026-10-14T05:00"))
    }

    @Test fun nothingBeforeItWasSaved() {
        assertThat(rings(fixed("05:00", *daily, since = at("2026-10-16T09:00"))).first().day.toString()).isEqualTo("2026-10-17")
    }

    @Test fun aTimeTheClockSkipsRingsJustAfterTheJump() {
        val berlin = ZoneId.of("Europe/Berlin")
        val r = rings(fixed("02:30", *daily), from = at("2027-03-27T12:00", berlin), until = at("2027-03-28T12:00", berlin), z = berlin)
        assertThat(r.single().at).isEqualTo(at("2027-03-28T03:30", berlin))
    }

    @Test fun aTimeTheClockRepeatsRingsOnce() {
        val berlin = ZoneId.of("Europe/Berlin")
        val r = rings(fixed("02:30", *daily), from = at("2026-10-24T12:00", berlin), until = at("2026-10-25T12:00", berlin), z = berlin)
        assertThat(r).hasSize(1)
        assertThat(r.single().day.toString()).isEqualTo("2026-10-25")
    }

    @Test fun beforeFajrFollowsFajr() {
        val r = rings(prayer(AlarmAnchor.FAJR, -20, *daily))
        assertThat(r.first()).isEqualTo(Occurrence(LocalDate.parse("2026-10-14"), at("2026-10-14T04:56")))
        assertThat(r).hasSize(7)
    }

    /** The prayer library leaves different stray milliseconds in its times on every call. */
    @Test fun prayerTimesHaveNoStrayMilliseconds() {
        val stray = DayScheduleFactory({ d -> source.timesOn(d).let { it.copy(fajr = it.fajr.plusMillis(679)) } }, zone)
        assertThat(rings(prayer(AlarmAnchor.FAJR, -20, *daily), p = stray).first().at).isEqualTo(at("2026-10-14T04:56"))
    }

    @Test fun afterAPrayer() {
        assertThat(rings(prayer(AlarmAnchor.ISHA, 30, *daily)).first().at).isEqualTo(at("2026-10-14T19:33"))
        assertThat(rings(prayer(AlarmAnchor.SUNRISE, 0, *daily)).first().at).isEqualTo(at("2026-10-14T06:32"))
        assertThat(rings(prayer(AlarmAnchor.DHUHR, 0, *daily)).first().at).isEqualTo(at("2026-10-14T12:10"))
        assertThat(rings(prayer(AlarmAnchor.ASR, 0, *daily)).first().at).isEqualTo(at("2026-10-14T16:02"))
        assertThat(rings(prayer(AlarmAnchor.MAGHRIB, 0, *daily)).first().at).isEqualTo(at("2026-10-14T17:48"))
    }

    @Test fun ishaPlusTwoHoursAfterMidnightKeepsTheDayItBelongsTo() {
        val late = DayScheduleFactory({ d -> source.timesOn(d).copy(isha = LocalDateTime.parse("${d}T22:30").atZone(zone).toInstant()) }, zone)
        val r = rings(prayer(AlarmAnchor.ISHA, 120, 2), from = at("2026-10-13T23:50"), until = at("2026-10-14T12:00"), p = late)
        assertThat(r.single()).isEqualTo(Occurrence(LocalDate.parse("2026-10-13"), at("2026-10-14T00:30")))
    }

    @Test fun itIsStillFoundAfterMidnight() {
        val late = DayScheduleFactory({ d -> source.timesOn(d).copy(isha = LocalDateTime.parse("${d}T22:30").atZone(zone).toInstant()) }, zone)
        val r = rings(prayer(AlarmAnchor.ISHA, 120, 2), from = at("2026-10-14T00:10"), until = at("2026-10-14T12:00"), p = late)
        assertThat(r.single()).isEqualTo(Occurrence(LocalDate.parse("2026-10-13"), at("2026-10-14T00:30")))
    }

    @Test fun lastThirdMatchesTheTahajjudReminder() {
        val day = LocalDate.parse("2026-10-14")
        val expected = NaflTimes.tahajjud(prayers.schedule(day.minusDays(1)), prayers.schedule(day), TahajjudReminder.LAST_THIRD)
        assertThat(rings(prayer(AlarmAnchor.LAST_THIRD, 0, *daily)).first()).isEqualTo(Occurrence(day, expected!!))
    }

    /** Sunday night's last third, when it starts before midnight, belongs to Monday's Fajr. */
    @Test fun aLastThirdBeforeMidnightBelongsToTheNextDaysFajr() {
        // Maghrib 15:00 to Fajr 02:00: two thirds of eleven hours is 22:20.
        val north = DayScheduleFactory({ d ->
            fun t(hhmm: String) = LocalDateTime.parse("${d}T$hhmm").atZone(zone).toInstant()
            CivilPrayerTimes(d, t("02:00"), t("04:00"), t("12:00"), t("14:00"), t("15:00"), t("16:00"))
        }, zone)
        val r = rings(prayer(AlarmAnchor.LAST_THIRD, 0, 1), p = north) // Mondays only
        assertThat(r.single()).isEqualTo(Occurrence(LocalDate.parse("2026-10-19"), at("2026-10-18T22:20")))
        // Also when the search ends before midnight.
        val tonight = rings(prayer(AlarmAnchor.LAST_THIRD, 0, 1), from = at("2026-10-18T20:00"), until = at("2026-10-18T23:00"), p = north)
        assertThat(tonight.single().at).isEqualTo(at("2026-10-18T22:20"))
    }

    @Test fun murmanskInTheDarkStillHasTimes() {
        val moscow = ZoneId.of("Europe/Moscow")
        val settings = PrayerSettings(68.97, 33.08, moscow, CalcMethod.MWL, HighLatRule.SEVENTH_OF_NIGHT, Madhhab.HANAFI)
        val p = DayScheduleFactory(AdhanPrayerTimesSource(settings), moscow)
        val from = at("2026-12-20T12:00", moscow)
        assertThat(rings(prayer(AlarmAnchor.FAJR, -20, *daily, since = from), from = from, z = moscow, p = p)).hasSize(7)
    }

    @Test fun withoutALocationAPrayerAlarmHasNoTimeAndAFixedOneDoes() {
        assertThat(rings(prayer(AlarmAnchor.FAJR, 0, *daily), p = null)).isEmpty()
        assertThat(rings(fixed("05:00", *daily), p = null)).hasSize(7)
    }

    @Test fun onceOnlyForAPrayer() {
        val a = prayer(AlarmAnchor.FAJR, -20, since = tuesday)
        assertThat(rings(a).map { it.at }).containsExactly(at("2026-10-14T04:56"))
    }
}
