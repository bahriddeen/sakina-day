package so.mindful.widget

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import org.junit.Test
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.Prayer

class HabitWidgetModelTest {
    private val today = LocalDate.of(2026, 10, 13) // Tuesday
    private fun a(id: Long, title: String, rule: RecurrenceRule, anchor: Anchor = Anchor.AfterPrayer(Prayer.FAJR), sort: Int = 0) =
        Activity(id, title, Category.SPIRITUAL, anchor, 15, rule, LocalDate.of(2026, 9, 1), null, sort, Instant.EPOCH)

    @Test fun showsTodaysRoutinesInDayOrderWithDoneOnesLast() {
        val gym = a(1, "Gym", RecurrenceRule.Weekly(setOf(2)), Anchor.AfterPrayer(Prayer.ISHA))
        val dhikr = a(2, "Morning Dhikr", RecurrenceRule.Daily, Anchor.AfterPrayer(Prayer.FAJR))
        val walk = a(3, "Walk", RecurrenceRule.Daily, Anchor.Fixed(7 * 60))
        val notToday = a(4, "Tafsir", RecurrenceRule.Weekly(setOf(6)))
        val oneOff = a(5, "Dentist", RecurrenceRule.Once(today))
        val done = mapOf(2L to setOf(today, today.minusDays(1), today.minusDays(2)))

        val data = HabitWidgetModel.build(today, listOf(gym, dhikr, walk, notToday, oneOff), done)

        assertThat(data.total).isEqualTo(3)
        assertThat(data.done).isEqualTo(1)
        assertThat(data.habits.map { it.title }).containsExactly("Walk", "Gym", "Morning Dhikr").inOrder()
        assertThat(data.habits.last().done).isTrue()
        assertThat(data.habits.last().streak).isEqualTo(3)
    }

    @Test fun emptyWhenNothingIsDueToday() {
        val data = HabitWidgetModel.build(today, listOf(a(1, "Tafsir", RecurrenceRule.Weekly(setOf(6)))), emptyMap())
        assertThat(data.total).isEqualTo(0)
        assertThat(data.habits).isEmpty()
    }

    @Test fun leavesOutRoutinesSkippedOrMovedAwayToday() {
        val dhikr = a(1, "Morning Dhikr", RecurrenceRule.Daily)
        val walk = a(2, "Walk", RecurrenceRule.Daily, Anchor.Fixed(7 * 60))
        val data = HabitWidgetModel.build(today, listOf(dhikr, walk), emptyMap(), notToday = setOf(1L))
        assertThat(data.total).isEqualTo(1)
        assertThat(data.habits.map { it.title }).containsExactly("Walk")
    }

    @Test fun streakCarriesAcrossAScheduleChangeAndSkippedDays() {
        val before = a(1, "Morning Dhikr", RecurrenceRule.Daily).copy(endDate = today.minusDays(1))
        val after = a(2, "Morning Dhikr", RecurrenceRule.Daily).copy(startDate = today, seriesId = 1)
        val done = mapOf(1L to setOf(today.minusDays(1), today.minusDays(3)))
        val skipped = mapOf(1L to setOf(today.minusDays(2)))

        val data = HabitWidgetModel.build(today, listOf(before, after), done, skipped = skipped)

        assertThat(data.habits.map { it.id }).containsExactly(2L) // one habit, ticked on today's part
        assertThat(data.habits.single().streak).isEqualTo(2)
    }

    @Test fun quitHabitsAreNotOnTheWidget() {
        val quit = a(1, "No sugar", RecurrenceRule.Daily).copy(kind = so.mindful.planner.HabitKind.QUIT)
        assertThat(HabitWidgetModel.build(today, listOf(quit), emptyMap()).total).isEqualTo(0)
    }
}
