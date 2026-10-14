package so.mindful.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import so.mindful.data.db.Book
import so.mindful.data.settings.AppSettings
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.DoneOccurrence
import so.mindful.planner.HabitStats
import so.mindful.planner.RecurrenceRule
import so.mindful.planner.StatsCalculator
import so.mindful.planner.StatsWindow
import so.mindful.planner.parse.SmartAddParser
import so.mindful.planner.parse.QuickAddResolver
import so.mindful.planner.parse.QuickAddContext
import so.mindful.planner.CategoryClassifier
import so.mindful.prayer.CalcMethod
import so.mindful.prayer.Prayer
import so.mindful.ui.books.BookActions
import so.mindful.ui.books.BooksContent
import so.mindful.ui.books.BooksUi
import so.mindful.ui.entry.AnchorKind
import so.mindful.ui.entry.EntryContent
import so.mindful.ui.entry.EntryPreview
import so.mindful.ui.entry.EntryState
import so.mindful.ui.entry.RepeatKind
import so.mindful.ui.habits.HabitsContent
import so.mindful.ui.habits.HabitsUi
import so.mindful.ui.quickadd.QuickAddContent
import so.mindful.ui.quickadd.QuickAddPreview
import so.mindful.ui.quickadd.QuickAddState
import so.mindful.ui.settings.PrayerRemindersContent
import so.mindful.ui.settings.SettingsCallbacks
import so.mindful.ui.settings.SettingsContent
import so.mindful.ui.settings.SettingsUi
import so.mindful.ui.stats.StatsContent
import so.mindful.ui.stats.StatsUi

@RunWith(AndroidJUnit4::class)
open class ScreensScreenshotTest : ScreenshotTestBase() {
    private val today = LocalDate.of(2026, 10, 13)
    private val zone = ZoneId.of("Asia/Tashkent")
    private fun act(id: Long, title: String, cat: Category, rule: RecurrenceRule, min: Int = 30) =
        Activity(id, title, cat, Anchor.AfterPrayer(Prayer.ISHA), min, rule, LocalDate.of(2026, 8, 1), null, 0, Instant.EPOCH)

    @Test fun quickAdd() = snap("quick-add") {
        val text = "Gym every Tue Thu Sat after Isha 90 min #physical"
        val parse = SmartAddParser { today }.parse(text)
        val draft = QuickAddResolver(CategoryClassifier.load()).resolve(parse, QuickAddContext(today, Prayer.FAJR, { null }, { null }))
        QuickAddContent(
            QuickAddState(text = text, presetPrayer = Prayer.MAGHRIB, parse = parse, draft = draft, preview = QuickAddPreview(today, Instant.parse("2026-10-12T15:03:00Z"))),
            zone, {}, {}, {}, {}, {}, autoFocus = false,
        )
    }

    @Test fun entry() = snap("entry") {
        EntryContent(
            EntryState(
                loaded = true, day = today, title = "Gym/Workout", anchor = AnchorKind.PRAYER, prayer = Prayer.ISHA, duration = "90",
                repeat = RepeatKind.WEEKLY, date = today, weeklyDays = setOf(1, 2, 3, 4, 5), category = Category.PHYSICAL,
                preview = EntryPreview(today.plusDays(1), 14, 90),
            ),
            {}, {}, {}, {},
        )
    }

    @Test fun habits() = snap("habits") {
        val dhikr = act(1, "Night Dhikr", Category.SPIRITUAL, RecurrenceRule.Daily)
        val morning = act(2, "Morning Dhikr", Category.SPIRITUAL, RecurrenceRule.Daily)
        val gym = act(3, "Gym/Workout", Category.PHYSICAL, RecurrenceRule.Weekly(setOf(2, 4, 6, 7)))
        val done = mapOf(2L to setOf(today.minusDays(3), today.minusDays(1), today), 3L to setOf(today.minusDays(5)))
        val list = listOf(dhikr, morning, gym)
        val summaries = list.map { HabitStats.summarize(it, done[it.id].orEmpty(), today) }
        HabitsContent(
            HabitsUi(
                today, summaries, done,
                todayProgress = so.mindful.planner.HabitAnalytics.today(list, done, today),
                week = list.associate { it.id to so.mindful.planner.HabitAnalytics.weekProgress(it, done[it.id].orEmpty(), today) },
                best = summaries.maxByOrNull { it.streak },
            ),
            { _, _ -> }, {},
        )
    }

    @Config(qualifiers = "w360dp-h1500dp-xxhdpi")
    @Test fun habitDetail() = snap("habit-detail") {
        val a = act(2, "Morning Dhikr", Category.SPIRITUAL, RecurrenceRule.Daily).copy(startDate = today.minusDays(200))
        val rnd = java.util.Random(3)
        val done = (1L..200L).map { today.minusDays(it) }.filter { rnd.nextDouble() < if (it.dayOfWeek.value == 7) 0.3 else 0.85 }.toSet() + today
        val first = today.minusDays(364).with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
        so.mindful.ui.habits.HabitDetailContent(
            so.mindful.ui.habits.HabitDetailUi(
                activity = a, today = today,
                summary = HabitStats.summarize(a, done, today, 30),
                year = HabitStats.summarize(a, done, today, (today.toEpochDay() - first.toEpochDay() + 1).toInt()).cells,
                strength = so.mindful.planner.HabitAnalytics.strength(a, done, a.startDate, today).takeLast(90),
                weekdays = so.mindful.planner.HabitAnalytics.weekdayRates(a, done, today),
                week = so.mindful.planner.HabitAnalytics.weekProgress(a, done, today),
                doneDates = done,
            ),
            {}, {},
        )
    }

    @Test fun stats() = snap("stats") {
        val a = mapOf(1L to act(1, "Night Dhikr", Category.SPIRITUAL, RecurrenceRule.Daily), 2L to act(2, "Gym", Category.PHYSICAL, RecurrenceRule.Daily, 90), 3L to act(3, "Read", Category.EDUCATIONAL, RecurrenceRule.Daily, 20))
        val done = (0..29).flatMap { d -> listOfNotNull(DoneOccurrence(1, today.minusDays(d.toLong())).takeIf { d % 2 == 0 }, DoneOccurrence(2, today.minusDays(d.toLong())).takeIf { d % 3 == 0 }, DoneOccurrence(3, today.minusDays(d.toLong())).takeIf { d % 4 == 0 }) } +
            (30..59).map { DoneOccurrence(2, today.minusDays(it.toLong())) }
        StatsContent(StatsUi(today, StatsCalculator.compute(StatsWindow.MONTH, today, a, done), null, emptyList()), {}, {})
    }

    @Test fun books() = snap("books") {
        BooksContent(
            BooksUi(
                reading = listOf(Book(1, "Fotimaning bolasi", 176, 90, Instant.EPOCH, null), Book(2, "Bidoyatul-hidoya", 240, 31, Instant.EPOCH, null)),
                finished = listOf(Book(3, "Atomic Habits", 320, 320, Instant.EPOCH, Instant.EPOCH)),
            ),
            BookActions(),
        )
    }

    @Config(qualifiers = "w360dp-h1800dp-xxhdpi")
    @Test fun settings() = snap("settings") {
        val s = AppSettings(displayName = "Bahriddin", city = "Andijon", country = "Uzbekistan", latitude = 40.78, longitude = 72.34, timezone = "Asia/Tashkent", method = CalcMethod.ISNA)
        SettingsContent(SettingsUi(s, 5, canUndo = true), notificationsOff = true, locating = false, cb = SettingsCallbacks())
    }

    @Test fun reminders() = snap("reminders") {
        PrayerRemindersContent(AppSettings().reminders, {}, { _, _ -> })
    }
}
