package so.mindful.planner

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import org.junit.Test
import so.mindful.prayer.Prayer

class StatsCalculatorTest {
    private val today = LocalDate.of(2026, 10, 13)
    private fun d(s: String) = LocalDate.parse(s)
    private fun act(id: Long, category: Category, minutes: Int) = Activity(
        id, "a$id", category, Anchor.AfterPrayer(Prayer.ISHA), minutes, RecurrenceRule.Daily,
        d("2026-01-01"), null, 0, Instant.EPOCH,
    )
    private val gym = act(1, Category.PHYSICAL, 90)
    private val dhikr = act(2, Category.SPIRITUAL, 30)
    private val activities = mapOf(1L to gym, 2L to dhikr)
    private val done = listOf(
        DoneOccurrence(1, d("2026-10-10")), DoneOccurrence(1, d("2026-10-12")),
        DoneOccurrence(2, d("2026-10-13")),
        DoneOccurrence(1, d("2026-10-01")), // previous week
        DoneOccurrence(1, d("2026-09-01")), // outside both windows
    )
    private val s = StatsCalculator.compute(StatsWindow.WEEK, today, activities, done)
    private fun cat(c: Category) = s.categories.single { it.category == c }

    @Test fun tiles() {
        assertThat(s.sessions).isEqualTo(3)
        assertThat(s.minutes).isEqualTo(210)
        assertThat(s.dailyAverage).isEqualTo(30)
    }

    @Test fun perCategoryMinutesAndChange() {
        assertThat(cat(Category.PHYSICAL).minutes).isEqualTo(180)
        assertThat(cat(Category.PHYSICAL).previousMinutes).isEqualTo(90)
        assertThat(cat(Category.PHYSICAL).changePercent).isEqualTo(100)
        assertThat(cat(Category.SPIRITUAL).changePercent).isNull()
        assertThat(cat(Category.SOCIAL).changePercent).isEqualTo(0)
    }

    @Test fun scoresScaleLargestAxisToTen() {
        assertThat(cat(Category.PHYSICAL).score).isEqualTo(10.0)
        assertThat(cat(Category.PHYSICAL).previousScore).isEqualTo(5.0)
        assertThat(cat(Category.SPIRITUAL).score).isEqualTo(1.7)
    }

    @Test fun dailySeriesHasOneValuePerDay() {
        assertThat(cat(Category.PHYSICAL).daily).containsExactly(0, 0, 0, 90, 0, 90, 0).inOrder()
    }

    @Test fun shiftsPutNewFirstThenLargestChange() {
        assertThat(s.shifts.map { it.category }.take(2)).containsExactly(Category.SPIRITUAL, Category.PHYSICAL).inOrder()
        assertThat(s.categories.map { it.category }).containsExactlyElementsIn(Category.entries).inOrder()
    }

    @Test fun emptyDataIsAllZero() {
        val empty = StatsCalculator.compute(StatsWindow.MONTH, today, activities, emptyList())
        assertThat(empty.minutes).isEqualTo(0)
        assertThat(empty.categories.all { it.score == 0.0 && it.changePercent == 0 }).isTrue()
    }

    @Test fun dailyAverageCountsOnlyDaysSinceTrackingStarted() {
        val newGym = act(9, Category.PHYSICAL, 60).copy(startDate = today.minusDays(9)) // started 10 days ago
        val doneLast10 = (0L..9L).map { DoneOccurrence(9, today.minusDays(it)) }
        val s = StatsCalculator.compute(StatsWindow.MONTH, today, mapOf(9L to newGym), doneLast10)
        assertThat(s.minutes).isEqualTo(600)
        assertThat(s.dailyAverage).isEqualTo(60) // 600 min over 10 active days, not over 30
    }

    @Test fun completedSessionsKeepTheDurationTheyHadWhenDone() {
        val gym90 = act(10, Category.PHYSICAL, 60) // the task is 60 min now…
        val doneAt90 = listOf(DoneOccurrence(10, today.minusDays(1), minutes = 90)) // …but was 90 when done
        val s = StatsCalculator.compute(StatsWindow.WEEK, today, mapOf(10L to gym90), doneAt90)
        assertThat(s.minutes).isEqualTo(90)
    }

    @Test fun aStrayTickBeforeTheHabitStartedDoesNotStretchTheAverage() {
        val newGym = act(11, Category.PHYSICAL, 60).copy(startDate = today.minusDays(9))
        val done = (0L..9L).map { DoneOccurrence(11, today.minusDays(it)) } + DoneOccurrence(11, today.minusDays(80))
        val s = StatsCalculator.compute(StatsWindow.QUARTER, today, mapOf(11L to newGym), done)
        assertThat(s.dailyAverage).isEqualTo((11 * 60) / 10)
    }
}
