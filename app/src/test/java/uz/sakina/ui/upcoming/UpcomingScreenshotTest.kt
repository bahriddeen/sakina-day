package uz.sakina.ui.upcoming

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.settings.AppSettings
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.DayPlanner
import uz.sakina.planner.OccurrenceOverride
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.CalcMethod
import uz.sakina.prayer.Prayer
import uz.sakina.ui.ScreenshotTestBase
import uz.sakina.ui.state.DayState

@RunWith(AndroidJUnit4::class)
open class UpcomingScreenshotTest : ScreenshotTestBase() {
    private val zone = ZoneId.of("Asia/Tashkent")
    private val now: Instant = LocalDateTime.parse("2026-10-12T09:45").atZone(zone).toInstant()
    private val settings = AppSettings(city = "Andijon", latitude = 41.31, longitude = 69.28, timezone = zone.id, method = CalcMethod.ISNA, hijriOffset = -1)
    private val today = LocalDate.of(2026, 10, 12)

    private fun a(id: Long, title: String, p: Prayer, min: Int, rule: RecurrenceRule, habit: Boolean, sort: Int = 0) = Activity(
        id, title, Category.SPIRITUAL, Anchor.AfterPrayer(p), min, rule, LocalDate.of(2026, 10, 1), null, sort, Instant.EPOCH, trackHabit = habit,
    )

    private fun ui(): UpcomingUi {
        val state = DayState.from(settings, now)
        val activities = listOf(
            a(1, "Morning Dhikr", Prayer.FAJR, 15, RecurrenceRule.Daily, habit = true),
            a(2, "Quran recitation", Prayer.FAJR, 20, RecurrenceRule.Daily, habit = true, sort = 1),
            a(3, "Arabic lesson", Prayer.ASR, 45, RecurrenceRule.Weekly(setOf(1, 3, 5)), habit = false),
            a(4, "Call grandma", Prayer.MAGHRIB, 15, RecurrenceRule.Once(today), habit = false),
            a(5, "Pick up books from library", Prayer.DHUHR, 30, RecurrenceRule.Once(today.plusDays(1)), habit = false),
            a(6, "Family dinner", Prayer.ISHA, 60, RecurrenceRule.Weekly(setOf(5)), habit = false),
            a(7, "Pay rent", Prayer.DHUHR, 10, RecurrenceRule.Once(today.plusDays(3)), habit = false),
        )
        val overrides = listOf(OccurrenceOverride(4, today, OccurrenceStatus.DONE, now))
        return UpcomingUi(today, zone, java.time.DayOfWeek.MONDAY, (0L..13L).map { i ->
            val d = today.plusDays(i)
            val plan = DayPlanner.plan(d, state.schedule(d), zone, activities, overrides)
            val all = (plan.looseTasks + plan.blocks.flatMap { it.tasks }).sortedBy { it.start }
            val (habits, tasks) = all.partition { UpcomingViewModel.isHabit(it) }
            UpcomingDay(d, tasks, habits)
        })
    }

    @Test fun upcoming() = snap("upcoming") { UpcomingContent(ui(), {}, {}, {}, {}, {}, {}, {}) }

    @Test fun upcomingMonth() = snap("upcoming-month") { UpcomingContent(ui(), {}, {}, {}, {}, {}, {}, {}, startExpanded = true) }
}
