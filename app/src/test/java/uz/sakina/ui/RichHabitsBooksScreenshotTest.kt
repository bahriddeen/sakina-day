package uz.sakina.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.data.DayNote
import uz.sakina.data.db.Book
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.HabitAnalytics
import uz.sakina.planner.HabitCell
import uz.sakina.planner.HabitDays
import uz.sakina.planner.HabitKind
import uz.sakina.planner.HabitStats
import uz.sakina.planner.RecurrenceRule
import uz.sakina.planner.TodayProgress
import uz.sakina.planner.WeekProgress
import uz.sakina.ui.books.BookDetailContent
import uz.sakina.ui.books.BookDetailUi
import uz.sakina.ui.books.BookDraft
import uz.sakina.ui.books.AddBookContent
import uz.sakina.ui.books.BookActions
import uz.sakina.ui.books.BookEditorContent
import uz.sakina.ui.books.BooksContent
import uz.sakina.ui.books.BooksUi
import uz.sakina.ui.books.NewBook
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import uz.sakina.ui.habits.HabitDetailContent
import uz.sakina.ui.habits.HabitDetailUi
import uz.sakina.ui.habits.HabitsContent
import uz.sakina.ui.habits.HabitsUi
import uz.sakina.ui.icons.IconPicker

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1500dp-xxhdpi")
open class RichHabitsBooksScreenshotTest : ScreenshotTestBase() {
    private val today = LocalDate.of(2026, 10, 13)
    private fun a(id: Long, title: String, icon: String?, color: String?, kind: HabitKind = HabitKind.BUILD, cat: Category = Category.SPIRITUAL, desc: String? = null, goal: Int? = null) =
        Activity(id, title, cat, Anchor.AfterPrayer(uz.sakina.prayer.Prayer.FAJR), 15, RecurrenceRule.Daily, LocalDate.of(2026, 6, 1), null, 0, Instant.EPOCH,
            kind = kind, iconKey = icon, colorKey = color, description = desc, streakGoal = goal)
    private val done = (0L..130L).filter { it % 5 != 3L }.map { today.minusDays(it) }.toSet()
    private val slips = setOf(today.minusDays(9), today.minusDays(23))

    private val quran = a(1, "Read Quran", "material:quran", "teal", desc = "One page after Fajr", goal = 40)
    private val run = a(2, "Morning run", "emoji:🏃", "orange", cat = Category.PHYSICAL)
    private val sugar = a(3, "No sugar", "material:no-sugar", "rose", kind = HabitKind.QUIT, cat = Category.PHYSICAL)

    private fun good(x: Activity) = HabitDays.good(x, x.kind, if (x.kind == HabitKind.BUILD) done else emptySet(), if (x.kind == HabitKind.QUIT) slips else emptySet(), emptySet(), today)

    @Test fun habitsList() = snap("rich-habits") {
        val list = listOf(quran, run, sugar)
        // The run is still open today: one tick filled, one to do.
        fun days(x: Activity) = if (x == run) good(x) - today else good(x)
        val summaries = list.map { HabitStats.summarize(it, days(it), today, 60) }
        HabitsContent(
            HabitsUi(
                today = today,
                habits = summaries,
                doneDates = list.associate { it.id to days(it) },
                todayProgress = TodayProgress(1, 2),
                best = summaries.filter { it.activity.kind == HabitKind.BUILD }.maxBy { it.streak },
                week = list.associate { it.id to WeekProgress(2, 7) },
                slips = mapOf(sugar.id to slips),
            ),
            onToggle = { _, _ -> }, onOpenToday = {},
        )
    }

    @Test fun habitsEmpty() = snap("rich-habits-empty") {
        HabitsContent(HabitsUi(today = today, habits = emptyList(), doneDates = emptyMap()), onToggle = { _, _ -> }, onOpenToday = {})
    }

    @Test fun habitPage() = snap("rich-habit-page") {
        val d = good(quran)
        val first = today.minusDays(364).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        HabitDetailContent(
            HabitDetailUi(
                activity = quran, today = today, summary = HabitStats.summarize(quran, d, today, 30),
                year = HabitStats.summarize(quran, d, today, (today.toEpochDay() - first.toEpochDay() + 1).toInt()).cells,
                strength = HabitAnalytics.strength(quran, d, quran.startDate, today).takeLast(90),
                weekdays = HabitAnalytics.weekdayRates(quran, d, today), week = WeekProgress(2, 7), doneDates = d,
            ),
            onBack = {}, onToggle = {},
            notes = listOf(DayNote(1, today.minusDays(1), "Finished Surah Al-Kahf, felt calm."), DayNote(2, today.minusDays(6), "Read with my brother")),
        )
    }

    @Test fun quitHabitPage() = snap("rich-quit-page") {
        val d = good(sugar)
        val first = today.minusDays(364).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        HabitDetailContent(
            HabitDetailUi(
                activity = sugar, today = today, summary = HabitStats.summarize(sugar, d, today, 30),
                year = HabitStats.summarize(sugar, d, today, (today.toEpochDay() - first.toEpochDay() + 1).toInt()).cells,
                strength = HabitAnalytics.strength(sugar, d, sugar.startDate, today).takeLast(90),
                weekdays = HabitAnalytics.weekdayRates(sugar, d, today), week = WeekProgress(0, 0), doneDates = d, slips = slips,
            ),
            onBack = {}, onToggle = {},
        )
    }

    @org.robolectric.annotation.Config(qualifiers = "w360dp-h1500dp-xxhdpi")
    @Test fun newHabit() = snap("rich-new-habit") {
        uz.sakina.ui.entry.EntryContent(
            uz.sakina.ui.entry.EntryState(
                loaded = true, day = today, date = today, title = "Read Quran", asHabit = true, trackHabit = true,
                repeat = uz.sakina.ui.entry.RepeatKind.DAILY, prayer = uz.sakina.prayer.Prayer.FAJR, duration = "20",
                category = uz.sakina.planner.Category.SPIRITUAL, iconKey = "material:quran", colorKey = "green", streakGoal = 30,
                preview = uz.sakina.ui.entry.EntryPreview(today.plusDays(1), 17, 20),
            ),
            {}, {}, {}, {},
        )
    }

    @Test fun iconColourSheet() = snap("rich-icon-colour") {
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.background(uz.sakina.ui.theme.Tokens.Card).padding(top = 20.dp)) {
            uz.sakina.ui.entry.IconColourContent("Read Quran", "material:quran", "green", uz.sakina.planner.Category.SPIRITUAL, {}, {}, {}, {})
        }
    }

    @Test fun iconPicker() = snap("rich-icon-picker") { IconPicker("material:quran", "teal", {}) }

    @Test fun bookPage() = snap("rich-book-page") {
        val book = Book(1, "Riyad as-Salihin", 600, 214, Instant.EPOCH, null, "material:stories", "brown", "Imam an-Nawawi")
        val pages = (0L..40L).filter { it % 3 != 1L }.associate { today.minusDays(it) to (5 + it % 7).toInt() }
        val first = today.minusDays(364).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val year = generateSequence(first) { it.plusDays(1) }.takeWhile { it <= today }.map { HabitCell(it, true, it in pages) }.toList()
        BookDetailContent(BookDetailUi(book, today, pages, year), listOf(DayNote(1, today, "Chapter on sincerity")), {}, {}, {}, { _, _ -> })
    }

    @Test fun finishedBookPage() = snap("rich-book-finished") {
        val book = Book(2, "Atomic Habits", 320, 320, Instant.EPOCH, Instant.EPOCH, "material:idea", "amber", "James Clear")
        val pages = (9L..40L).filter { it % 2 == 0L }.associate { today.minusDays(it) to 20 }
        val first = today.minusDays(364).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val year = generateSequence(first) { it.plusDays(1) }.takeWhile { it <= today }.map { HabitCell(it, true, it in pages) }.toList()
        BookDetailContent(BookDetailUi(book, today, pages, year, finishedOn = LocalDate.of(2026, 10, 4)), emptyList(), {}, {}, {}, { _, _ -> })
    }

    @Test fun bookEditor() = snap("rich-book-editor") {
        BookEditorContent(BookDraft("Riyad as-Salihin", "600", "Imam an-Nawawi", "material:stories", "green", "268"), {}, {}, {})
    }

    @Config(qualifiers = "w360dp-h640dp-xxhdpi")
    @Test fun booksEmpty() = snap("rich-books-empty") {
        BooksContent(BooksUi(), BookActions())
    }

    @Config(qualifiers = "w360dp-h720dp-xxhdpi")
    @Test fun addBook() = snap("rich-add-book") {
        androidx.compose.foundation.layout.Column(
            androidx.compose.ui.Modifier.background(uz.sakina.ui.theme.Tokens.Card).padding(top = 28.dp),
        ) { AddBookContent(onCancel = {}, onAdd = {}, initial = NewBook(title = "Riyad as-Salihin")) }
    }
}
