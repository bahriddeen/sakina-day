package so.mindful.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.HabitAnalytics
import so.mindful.planner.HabitStats
import so.mindful.planner.RecurrenceRule
import so.mindful.planner.TodayProgress
import so.mindful.planner.WeekProgress
import so.mindful.ui.habits.HabitDetailContent
import so.mindful.ui.habits.HabitDetailUi
import so.mindful.ui.habits.HabitsContent
import so.mindful.ui.habits.HabitsReorderContent
import so.mindful.ui.habits.HabitsUi
import so.mindful.ui.today.CalendarPopup

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1100dp-xxhdpi")
class HabitsStopReorderScreenshotTest : ScreenshotTestBase() {
    private val today = LocalDate.of(2026, 10, 13)
    private fun a(id: Long, title: String, rule: RecurrenceRule, end: LocalDate? = null) =
        Activity(id, title, Category.SPIRITUAL, Anchor.Fixed(6 * 60), 15, rule, LocalDate.of(2026, 7, 1), end, 0, Instant.EPOCH)
    private val done = (1L..60L).filter { it % 4 != 0L }.map { today.minusDays(it) }.toSet()
    private fun summary(x: Activity) = HabitStats.summarize(x, done, today, 60)

    private val active = listOf(a(1, "Morning Dhikr", RecurrenceRule.Daily), a(2, "Quran recitation", RecurrenceRule.Daily), a(3, "Deep work", RecurrenceRule.Weekdays))
    private val stopped = listOf(a(4, "Cold shower", RecurrenceRule.Daily, end = today.minusDays(3)), a(5, "Duolingo", RecurrenceRule.Daily, end = today.minusDays(40)))

    @Test fun habitsWithStopped() = snap("habits-stopped") {
        HabitsContent(
            HabitsUi(
                today = today,
                habits = active.map(::summary),
                doneDates = active.associate { it.id to done },
                todayProgress = TodayProgress(1, 3),
                week = active.associate { it.id to WeekProgress(1, 7) },
                stopped = stopped.map(::summary),
            ),
            onToggle = { _, _ -> }, onOpenToday = {},
        )
    }

    @Test fun reorder() = snap("habits-reorder") { HabitsReorderContent(active.map(::summary), onBack = {}, onOrder = {}) }

    @Test fun stoppedHabitPage() = snap("habit-stopped") {
        val x = stopped.first()
        CompositionLocalProvider(LocalWeekStart provides DayOfWeek.SUNDAY) {
            HabitDetailContent(
                HabitDetailUi(
                    activity = x, today = today, summary = HabitStats.summarize(x, done, today, 30),
                    // Aligned to whole weeks, as HabitDetailViewModel does.
                    year = HabitStats.summarize(
                        x, done, today,
                        (today.toEpochDay() - today.minusDays(364).with(java.time.temporal.TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).toEpochDay() + 1).toInt(),
                    ).cells,
                    strength = HabitAnalytics.strength(x, done, x.startDate, today).takeLast(90),
                    weekdays = HabitAnalytics.weekdayRates(x, done, today),
                    week = WeekProgress(0, 0), doneDates = done, stopped = true, weekStart = DayOfWeek.SUNDAY,
                ),
                onBack = {}, onToggle = {},
            )
        }
    }

    @Test fun calendarSundayFirst() = snap("calendar-sunday") {
        CompositionLocalProvider(LocalWeekStart provides DayOfWeek.SUNDAY) {
            CalendarPopup(selected = today, today = today, onPick = {}, onDismiss = {})
        }
    }
}
