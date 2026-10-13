package so.mindful.planner

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import org.junit.Test
import so.mindful.prayer.Prayer

class HabitAnalyticsTest {
    private val today = LocalDate.of(2026, 10, 13) // Tuesday
    private fun d(s: String) = LocalDate.parse(s)
    private fun habit(id: Long, rule: RecurrenceRule, start: LocalDate = d("2026-08-01")) =
        Activity(id, "h$id", Category.SPIRITUAL, Anchor.AfterPrayer(Prayer.FAJR), 15, rule, start, null, 0, Instant.EPOCH)

    @Test fun strengthRisesWithConsistencyAndFallsSlowlyAfterAMiss() {
        val daily = habit(1, RecurrenceRule.Daily, start = today.minusDays(29))
        val all = (0L..29L).map { today.minusDays(it) }.toSet()
        val series = HabitAnalytics.strength(daily, all, today.minusDays(29), today)
        assertThat(series).hasSize(30)
        assertThat(series.zipWithNext().all { (a, b) -> b.second >= a.second }).isTrue()
        assertThat(series.last().second).isGreaterThan(0.7)

        val missedYesterday = all - today.minusDays(1) - today
        val dipped = HabitAnalytics.strength(daily, missedYesterday, today.minusDays(29), today).last().second
        assertThat(dipped).isLessThan(series.last().second)
        assertThat(dipped).isGreaterThan(0.5) // one or two misses don't wipe it out
    }

    @Test fun strengthIgnoresUnscheduledDays() {
        val weekly = habit(2, RecurrenceRule.Weekly(setOf(2)), start = d("2026-09-01")) // Tuesdays
        val tuesdays = generateSequence(d("2026-09-01")) { it.plusWeeks(1) }.takeWhile { it <= today }.toSet()
        val s = HabitAnalytics.strength(weekly, tuesdays, d("2026-09-01"), today).toMap()
        // Wednesday to Monday are not scheduled: the score holds still, then rises again on Tuesday.
        assertThat(s.getValue(d("2026-10-12"))).isEqualTo(s.getValue(d("2026-10-06")))
        assertThat(s.getValue(today)).isGreaterThan(s.getValue(d("2026-10-12")))
    }

    @Test fun weekdayRatesShowWhichDaysAreSkipped() {
        val daily = habit(3, RecurrenceRule.Daily, start = today.minusDays(27))
        val notSundays = (0L..27L).map { today.minusDays(it) }.filter { it.dayOfWeek.value != 7 }.toSet()
        val rates = HabitAnalytics.weekdayRates(daily, notSundays, today, windowDays = 28)
        assertThat(rates.keys).containsExactly(1, 2, 3, 4, 5, 6, 7).inOrder()
        assertThat(rates.getValue(7)).isEqualTo(0.0)
        assertThat(rates.getValue(1)).isEqualTo(1.0)
    }

    @Test fun weekProgressCountsMondayToSunday() {
        val tueThu = habit(4, RecurrenceRule.Weekly(setOf(2, 4)))
        val p = HabitAnalytics.weekProgress(tueThu, setOf(today), today)
        assertThat(p).isEqualTo(WeekProgress(done = 1, scheduled = 2))
    }

    @Test fun todaySummaryAcrossHabits() {
        val a = habit(5, RecurrenceRule.Daily)
        val b = habit(6, RecurrenceRule.Weekly(setOf(3))) // Wednesday: not today
        val c = habit(7, RecurrenceRule.Daily)
        val s = HabitAnalytics.today(listOf(a, b, c), mapOf(5L to setOf(today)), today)
        assertThat(s).isEqualTo(TodayProgress(done = 1, scheduled = 2))
    }

    @Test fun skippedDaysDoNotLowerStrengthOrWeekProgress() {
        val daily = habit(8, RecurrenceRule.Daily, start = today.minusDays(9))
        val all = (0L..9L).map { today.minusDays(it) }.toSet()
        val skipped = setOf(today.minusDays(3))
        val withSkip = HabitAnalytics.strength(daily, all - skipped, today.minusDays(9), today, skipped).last().second
        val noMissAtAll = HabitAnalytics.strength(daily, all, today.minusDays(9), today).last().second
        val withMiss = HabitAnalytics.strength(daily, all - skipped, today.minusDays(9), today).last().second
        assertThat(withSkip).isGreaterThan(withMiss)
        assertThat(withSkip).isLessThan(noMissAtAll)
        assertThat(HabitAnalytics.weekProgress(daily, setOf(today), today, skipped = setOf(today.minusDays(1))))
            .isEqualTo(WeekProgress(done = 1, scheduled = 6)) // Mon skipped (not counted), Tue done, Wed–Sun still ahead
    }
}
