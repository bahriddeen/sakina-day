package so.mindful.ui.today

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.data.settings.AppSettings
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.DayPlanner
import so.mindful.planner.OccurrenceOverride
import so.mindful.planner.OccurrenceStatus
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.CalcMethod
import so.mindful.prayer.Prayer
import so.mindful.ui.ScreenshotTestBase
import so.mindful.ui.state.DayState

@RunWith(AndroidJUnit4::class)
open class TodayScreenshotTest : ScreenshotTestBase() {
    private val zone = ZoneId.of("Asia/Tashkent")
    private val now: Instant = LocalDateTime.parse("2026-10-12T23:11").atZone(zone).toInstant()
    private val settings = AppSettings(city = "Andijon", latitude = 41.31, longitude = 69.28, timezone = zone.id, method = CalcMethod.ISNA, hijriOffset = -1)

    private fun a(id: Long, title: String, p: Prayer, min: Int, cat: Category, sort: Int = 0) = Activity(
        id, title, cat, Anchor.AfterPrayer(p), min, RecurrenceRule.Daily, LocalDate.of(2026, 10, 1), null, sort, Instant.EPOCH,
    )

    fun ui(settings: AppSettings): TodayUi {
        val state = DayState.from(settings, now)
        val day = state.today
        val activities = listOf(
            a(1, "Night Dhikr", Prayer.ISHA, 30, Category.SPIRITUAL),
            a(2, "Gym/Workout", Prayer.ISHA, 90, Category.PHYSICAL, 1),
            a(3, "Morning Dhikr", Prayer.FAJR, 15, Category.SPIRITUAL),
            a(4, "Quran", Prayer.MAGHRIB, 20, Category.SPIRITUAL),
        )
        val overrides = listOf(OccurrenceOverride(4, day, OccurrenceStatus.DONE, now))
        return TodayUi(state, day, true, DayPlanner.plan(day, state.schedule(day), zone, activities, overrides), setOf(Prayer.MAGHRIB))
    }

    @Test fun today() = snap("today") { TodayContent(ui(settings), TodayActions()) }

    @Test fun todayWithoutLocation() = snap("today-no-location") {
        TodayContent(ui(AppSettings(timezone = zone.id)), TodayActions())
    }

    @Test fun calendar() = snap("today-calendar") {
        CalendarPopup(selected = LocalDate.of(2026, 10, 13), today = LocalDate.of(2026, 10, 13), onPick = {}, onDismiss = {})
    }
}
