package so.mindful.planner

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import org.junit.Test
import so.mindful.prayer.Prayer

class HabitStatsTest {
    private val today = LocalDate.of(2026, 10, 13) // Tuesday
    private fun d(s: String) = LocalDate.parse(s)
    private fun habit(rule: RecurrenceRule) = Activity(
        1, "Dhikr", Category.SPIRITUAL, Anchor.AfterPrayer(Prayer.FAJR), 15, rule,
        d("2026-09-01"), null, 0, Instant.EPOCH,
    )

    @Test
    fun cellsCoverTheWindowEndingToday() {
        val s = HabitStats.summarize(habit(RecurrenceRule.Daily), emptySet(), today)
        assertThat(s.cells).hasSize(60)
        assertThat(s.cells.first().date).isEqualTo(d("2026-08-15"))
        assertThat(s.cells.last().date).isEqualTo(today)
        assertThat(s.cells.first().scheduled).isFalse() // before the start date
    }

    @Test
    fun streakIgnoresAnUnfinishedToday() {
        val done = setOf(d("2026-10-10"), d("2026-10-11"), d("2026-10-12"))
        val s = HabitStats.summarize(habit(RecurrenceRule.Daily), done, today)
        assertThat(s.streak).isEqualTo(3)
        assertThat(s.best).isEqualTo(3)
    }

    @Test
    fun bestStreakComesFromHistory() {
        val done = (1..5).map { d("2026-09-0$it") }.toSet() + d("2026-10-12")
        val s = HabitStats.summarize(habit(RecurrenceRule.Daily), done, today)
        assertThat(s.streak).isEqualTo(1)
        assertThat(s.best).isEqualTo(5)
    }

    @Test
    fun percentIsDoneOverScheduledExcludingUnfinishedToday() {
        val done = (1..5).map { d("2026-09-0$it") }.toSet() + setOf(d("2026-10-10"), d("2026-10-11"), d("2026-10-12"))
        val s = HabitStats.summarize(habit(RecurrenceRule.Daily), done, today)
        assertThat(s.percent).isEqualTo(19) // 8 of 42 (Sep 1 … Oct 12)
    }

    @Test
    fun unscheduledDaysNeitherCountNorBreakStreak() {
        val rule = RecurrenceRule.Weekly(setOf(2, 4)) // Tue, Thu
        val done = setOf(d("2026-10-06"), d("2026-10-08"), d("2026-10-13"))
        val s = HabitStats.summarize(habit(rule), done, today)
        assertThat(s.streak).isEqualTo(3)
        assertThat(s.cells.single { it.date == d("2026-10-07") }.scheduled).isFalse()
    }

    @Test
    fun skippedDaysAreRestDaysNotMisses() {
        val done = setOf(d("2026-10-10"), d("2026-10-12"))
        val skipped = setOf(d("2026-10-11"))
        val s = HabitStats.summarize(habit(RecurrenceRule.Daily), done, today, skipped = skipped)
        assertThat(s.streak).isEqualTo(2) // Oct 10 + Oct 12, the skip in between doesn't break it
        assertThat(s.best).isEqualTo(2)
        assertThat(s.cells.single { it.date == d("2026-10-11") }.scheduled).isFalse()
    }
}
