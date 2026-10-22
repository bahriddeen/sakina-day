package uz.sakina.widget

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Test
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.DayPlanner
import uz.sakina.planner.HabitKind
import uz.sakina.planner.OccurrenceOverride
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.DaySchedule
import uz.sakina.prayer.Prayer

class WidgetModelTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private val today = LocalDate.of(2026, 10, 13)

    private fun at(day: LocalDate, h: Int, m: Int = 0) = day.atTime(LocalTime.of(h, m)).atZone(zone).toInstant()

    private fun schedule(day: LocalDate) = DaySchedule(
        day, day.atStartOfDay(zone).toInstant(), day.plusDays(1).atStartOfDay(zone).toInstant(),
        mapOf(
            Prayer.FAJR to at(day, 5, 0), Prayer.SUNRISE to at(day, 6, 30), Prayer.DHUHR to at(day, 12, 15),
            Prayer.ASR to at(day, 15, 30), Prayer.MAGHRIB to at(day, 18, 0), Prayer.ISHA to at(day, 19, 30),
        ),
    )

    private fun a(id: Long, title: String, anchor: Anchor, sort: Int = 0) =
        Activity(id, title, Category.SPIRITUAL, anchor, 15, RecurrenceRule.Daily, LocalDate.of(2026, 9, 1), null, sort, Instant.EPOCH)

    private fun status(id: Long, s: OccurrenceStatus) = OccurrenceOverride(id, today, status = s)

    private fun build(now: Instant, activities: List<Activity>, overrides: List<OccurrenceOverride> = emptyList(), withTimes: Boolean = true): TodayWidgetData {
        val plan = DayPlanner.plan(today, if (withTimes) schedule(today) else null, zone, activities, overrides)
        val clock = if (withTimes) PrayerClock.of(now, today, ::schedule) else null
        return TodayWidgetModel.build(plan, clock, now, zone)
    }

    @Test fun clockCountsDownFromTheCurrentPrayerToTheNext() {
        val c = PrayerClock.of(at(today, 13, 0), today, ::schedule)
        assertThat(c.current).isEqualTo(Prayer.DHUHR)
        assertThat(c.next).isEqualTo(Prayer.ASR)
        assertThat(c.minutesLeft).isEqualTo(150)
        assertThat(c.progress).isWithin(0.001f).of(45f / 195f)
    }

    @Test fun afterIshaTheWaitRunsToTomorrowsFajr() {
        val c = PrayerClock.of(at(today, 20, 24), today, ::schedule)
        assertThat(c.current).isEqualTo(Prayer.ISHA)
        assertThat(c.next).isEqualTo(Prayer.FAJR)
        assertThat(c.nextAt).isEqualTo(at(today.plusDays(1), 5, 0))
        assertThat(c.minutesLeft).isEqualTo(8 * 60 + 36)
    }

    @Test fun beforeFajrItIsStillLastNightsIsha() {
        val c = PrayerClock.of(at(today, 2, 0), today, ::schedule)
        assertThat(c.current).isEqualTo(Prayer.ISHA)
        assertThat(c.sinceAt).isEqualTo(at(today.minusDays(1), 19, 30))
        assertThat(c.next).isEqualTo(Prayer.FAJR)
        assertThat(c.nextAt).isEqualTo(at(today, 5, 0))
    }

    @Test fun afterSunriseNoSalahIsCurrentButTheWaitStartedAtFajr() {
        val c = PrayerClock.of(at(today, 9, 0), today, ::schedule)
        assertThat(c.current).isNull()
        assertThat(c.since).isEqualTo(Prayer.FAJR)
        assertThat(c.next).isEqualTo(Prayer.DHUHR)
    }

    @Test fun aPartMinuteCountsAsAWholeOne() {
        assertThat(PrayerClock.of(at(today, 12, 30).plusSeconds(1), today, ::schedule).minutesLeft).isEqualTo(180)
    }

    @Test fun listsTheCurrentPrayersTasksOpenOnesFirstAndCountsTheWholeDay() {
        val dhikr = a(1, "Night Dhikr", Anchor.AfterPrayer(Prayer.ISHA), sort = 2)
        val book = a(2, "Read a book", Anchor.AfterPrayer(Prayer.ISHA), sort = 1)
        val quran = a(3, "Quran", Anchor.AfterPrayer(Prayer.FAJR))
        val data = build(at(today, 20, 30), listOf(dhikr, book, quran), listOf(status(2, OccurrenceStatus.DONE), status(3, OccurrenceStatus.DONE)))

        assertThat(data.tasks.map { it.title }).containsExactly("Night Dhikr", "Read a book").inOrder()
        assertThat(data.tasks.map { it.done }).containsExactly(false, true).inOrder()
        assertThat(data.tasks.last().time).isEqualTo(LocalTime.of(19, 50))
        assertThat(data.done).isEqualTo(2)
        assertThat(data.total).isEqualTo(3)
    }

    @Test fun anEmptyPrayerFallsBackToTheNextPrayersTasks() {
        val asr = a(1, "Walk", Anchor.AfterPrayer(Prayer.ASR))
        val isha = a(2, "Dhikr", Anchor.AfterPrayer(Prayer.ISHA))
        assertThat(build(at(today, 13, 0), listOf(asr, isha)).tasks.map { it.title }).containsExactly("Walk")
    }

    @Test fun withNothingNowOrNextItListsTheWholeDay() {
        val fajr = a(1, "Quran", Anchor.AfterPrayer(Prayer.FAJR))
        val gym = a(2, "Gym", Anchor.Fixed(17 * 60))
        // After Isha there is no next prayer today.
        assertThat(build(at(today, 21, 0), listOf(fajr, gym)).tasks.map { it.title }).containsExactly("Quran", "Gym").inOrder()
    }

    @Test fun beforeFajrTheNightTasksComeFirst() {
        val tahajjud = a(1, "Tahajjud", Anchor.Fixed(3 * 60))
        val quran = a(2, "Quran", Anchor.AfterPrayer(Prayer.FAJR))
        assertThat(build(at(today, 2, 0), listOf(tahajjud, quran)).tasks.map { it.title }).containsExactly("Tahajjud")
        assertThat(build(at(today, 4, 0), listOf(quran)).tasks.map { it.title }).containsExactly("Quran")
    }

    @Test fun quitHabitsAndSkippedTasksStayOff() {
        val quit = a(1, "Sugar", Anchor.AfterPrayer(Prayer.ISHA)).copy(kind = HabitKind.QUIT)
        val skipped = a(2, "Walk", Anchor.AfterPrayer(Prayer.ISHA))
        val data = build(at(today, 20, 0), listOf(quit, skipped), listOf(status(2, OccurrenceStatus.SKIPPED)))
        assertThat(data.tasks).isEmpty()
        assertThat(data.total).isEqualTo(0)
    }

    @Test fun withoutPrayerTimesItListsTheWholeDay() {
        val fajr = a(1, "Quran", Anchor.AfterPrayer(Prayer.FAJR))
        val gym = a(2, "Gym", Anchor.Fixed(17 * 60))
        val data = build(at(today, 20, 0), listOf(fajr, gym), withTimes = false)
        assertThat(data.clock).isNull()
        assertThat(data.tasks.map { it.title }).containsExactly("Gym", "Quran").inOrder()
        assertThat(data.tasks.last().time).isNull()
    }
}
