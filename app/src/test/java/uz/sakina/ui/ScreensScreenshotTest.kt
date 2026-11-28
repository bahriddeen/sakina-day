package uz.sakina.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.data.db.Book
import uz.sakina.data.settings.AppSettings
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.DoneOccurrence
import uz.sakina.planner.HabitStats
import uz.sakina.planner.RecurrenceRule
import uz.sakina.planner.StatsCalculator
import uz.sakina.planner.StatsWindow
import uz.sakina.planner.parse.SmartAddParser
import uz.sakina.planner.parse.QuickAddResolver
import uz.sakina.planner.parse.QuickAddContext
import uz.sakina.planner.CategoryClassifier
import uz.sakina.prayer.CalcMethod
import uz.sakina.prayer.DuhaReminder
import uz.sakina.prayer.Prayer
import uz.sakina.prayer.TahajjudReminder
import uz.sakina.ui.books.BookActions
import uz.sakina.ui.books.BooksContent
import uz.sakina.ui.books.BooksUi
import uz.sakina.ui.entry.AnchorKind
import uz.sakina.ui.entry.EntryContent
import uz.sakina.ui.entry.EntryPreview
import uz.sakina.ui.entry.EntryState
import uz.sakina.ui.entry.RepeatKind
import uz.sakina.ui.habits.HabitsContent
import uz.sakina.ui.habits.HabitsUi
import uz.sakina.ui.quickadd.QuickAddContent
import uz.sakina.ui.quickadd.QuickAddPreview
import uz.sakina.ui.quickadd.QuickAddState
import uz.sakina.ui.settings.NaflRemindersContent
import uz.sakina.ui.settings.PrayerRemindersContent
import uz.sakina.ui.settings.SettingsCallbacks
import uz.sakina.ui.settings.SettingsContent
import uz.sakina.ui.settings.SettingsUi
import uz.sakina.ui.stats.StatsContent
import uz.sakina.ui.stats.StatsUi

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
            QuickAddState(text = text, presetPrayer = Prayer.MAGHRIB, parse = parse, draft = draft, preview = QuickAddPreview(today, Instant.parse("2026-10-12T15:03:00Z"), zone)),
            {}, {}, {}, {}, {}, autoFocus = false,
        )
    }

    @Config(qualifiers = "w360dp-h1250dp-xxhdpi")
    @Test fun entry() = snap("entry") {
        EntryContent(
            EntryState(
                loaded = true, day = today, title = "English lesson", anchor = AnchorKind.FIXED, fixedMinute = 8 * 60, duration = "45",
                repeat = RepeatKind.WEEKLY, date = today, weeklyDays = setOf(1, 3, 6), category = Category.EDUCATIONAL,
                preview = EntryPreview(today.plusDays(4), 8, 45),
            ),
            {}, {}, {}, {},
        )
    }

    @Config(qualifiers = "w360dp-h1700dp-xxhdpi")
    @Test fun entryEdit() = snap("entry-edit") {
        val dinner = act(9, "Family dinner", Category.SOCIAL, RecurrenceRule.Daily, 60).copy(anchor = Anchor.AfterPrayer(Prayer.MAGHRIB), iconKey = "material:meal", colorKey = "pink", streakGoal = 30)
        EntryContent(
            EntryState(
                loaded = true, editing = dinner, day = today, title = "Family dinner", anchor = AnchorKind.PRAYER, prayer = Prayer.MAGHRIB, duration = "60",
                repeat = RepeatKind.DAILY, date = today, category = Category.SOCIAL, trackHabit = true, asHabit = false,
                iconKey = "material:meal", colorKey = "pink", streakGoal = 30, preview = EntryPreview(today.plusDays(1), 19, 60),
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
                todayProgress = uz.sakina.planner.HabitAnalytics.today(list, done, today),
                week = list.associate { it.id to uz.sakina.planner.HabitAnalytics.weekProgress(it, done[it.id].orEmpty(), today) },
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
        uz.sakina.ui.habits.HabitDetailContent(
            uz.sakina.ui.habits.HabitDetailUi(
                activity = a, today = today,
                summary = HabitStats.summarize(a, done, today, 30),
                year = HabitStats.summarize(a, done, today, (today.toEpochDay() - first.toEpochDay() + 1).toInt()).cells,
                strength = uz.sakina.planner.HabitAnalytics.strength(a, done, a.startDate, today).takeLast(90),
                weekdays = uz.sakina.planner.HabitAnalytics.weekdayRates(a, done, today),
                week = uz.sakina.planner.HabitAnalytics.weekProgress(a, done, today),
                doneDates = done,
            ),
            {}, {},
        )
    }

    @Config(qualifiers = "w360dp-h1900dp-xxhdpi")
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

    @Test fun naflReminders() = snap("nafl-reminders") {
        NaflRemindersContent(DuhaReminder.HALFWAY, TahajjudReminder.OFF, {}, {}, {})
    }
}
