package uz.sakina.ui.today

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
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
            a(5, "Morning walk", Prayer.FAJR, 20, Category.PHYSICAL, 1),
            a(6, "Arabic vocabulary", Prayer.ASR, 20, Category.EDUCATIONAL),
            a(7, "Call parents", Prayer.ASR, 15, Category.SOCIAL, 1),
            a(8, "Tahajjud", Prayer.FAJR, 20, Category.SPIRITUAL).copy(anchor = Anchor.Fixed(4 * 60)),
        )
        // Night and Fajr all done (they fold away), Asr half done, Maghrib done, Isha (now) still open.
        val overrides = listOf(4L, 3L, 5L, 7L, 8L, 2L).map { OccurrenceOverride(it, day, OccurrenceStatus.DONE, now) }
        val prayed = setOf(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB)
        return TodayUi(state, day, true, DayPlanner.plan(day, state.schedule(day), zone, activities, overrides), prayed)
    }

    @org.robolectric.annotation.Config(qualifiers = "w360dp-h1700dp-xxhdpi")
    @Test fun today() = snap("today") { TodayContent(ui(settings), TodayActions(), qazoLeft = 1204) }

    @Test fun emptyDay() = snap("today-empty") {
        val state = DayState.from(settings, now)
        val plan = DayPlanner.plan(state.today, state.schedule(state.today), zone, emptyList(), emptyList())
        TodayContent(TodayUi(state, state.today, true, plan, emptySet()), TodayActions())
    }

    @Test fun todayWithoutLocation() = snap("today-no-location") {
        TodayContent(ui(AppSettings(timezone = zone.id)), TodayActions())
    }

    @Test fun calendar() = snap("today-calendar") {
        // The sheet's content on the card colour, as it shows inside the bottom sheet.
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(uz.sakina.ui.theme.Tokens.Card).padding(top = 24.dp)) {
            CalendarSheetContent(selected = LocalDate.of(2026, 10, 15), today = LocalDate.of(2026, 10, 13), onPick = {})
        }
    }
}
