package so.mindful.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import so.mindful.data.DayNote
import so.mindful.data.db.Book
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.HabitAnalytics
import so.mindful.planner.HabitCell
import so.mindful.planner.HabitDays
import so.mindful.planner.HabitKind
import so.mindful.planner.HabitStats
import so.mindful.planner.RecurrenceRule
import so.mindful.planner.TodayProgress
import so.mindful.planner.WeekProgress
import so.mindful.ui.books.BookDetailContent
import so.mindful.ui.books.BookDetailUi
import so.mindful.ui.books.BookDraft
import so.mindful.ui.books.BookEditorContent
import so.mindful.ui.habits.HabitDetailContent
import so.mindful.ui.habits.HabitDetailUi
import so.mindful.ui.habits.HabitDraft
import so.mindful.ui.habits.HabitEditorContent
import so.mindful.ui.habits.HabitsContent
import so.mindful.ui.habits.HabitsUi
import so.mindful.ui.icons.IconPicker

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1500dp-xxhdpi")
open class RichHabitsBooksScreenshotTest : ScreenshotTestBase() {
    private val today = LocalDate.of(2026, 10, 13)
    private fun a(id: Long, title: String, icon: String?, color: String?, kind: HabitKind = HabitKind.BUILD, cat: Category = Category.SPIRITUAL, desc: String? = null, goal: Int? = null) =
        Activity(id, title, cat, Anchor.AfterPrayer(so.mindful.prayer.Prayer.FAJR), 15, RecurrenceRule.Daily, LocalDate.of(2026, 6, 1), null, 0, Instant.EPOCH,
            kind = kind, iconKey = icon, colorKey = color, description = desc, streakGoal = goal)
    private val done = (0L..130L).filter { it % 5 != 3L }.map { today.minusDays(it) }.toSet()
    private val slips = setOf(today.minusDays(9), today.minusDays(23))

    private val quran = a(1, "Read Quran", "material:quran", "teal", desc = "One page after Fajr", goal = 40)
    private val run = a(2, "Morning run", "emoji:🏃", "orange", cat = Category.PHYSICAL)
    private val sugar = a(3, "No sugar", "material:no-sugar", "rose", kind = HabitKind.QUIT, cat = Category.PHYSICAL)

    private fun good(x: Activity) = HabitDays.good(x, x.kind, if (x.kind == HabitKind.BUILD) done else emptySet(), if (x.kind == HabitKind.QUIT) slips else emptySet(), emptySet(), today)

    @Test fun habitsList() = snap("rich-habits") {
        val list = listOf(quran, run, sugar)
        HabitsContent(
            HabitsUi(
                today = today,
                habits = list.map { HabitStats.summarize(it, good(it), today, 60) },
                doneDates = list.associate { it.id to good(it) },
                todayProgress = TodayProgress(1, 2),
                week = list.associate { it.id to WeekProgress(2, 7) },
                slips = mapOf(sugar.id to slips),
            ),
            onToggle = { _, _ -> }, onOpenToday = {},
        )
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

    @Test fun newHabit() = snap("rich-new-habit") {
        HabitEditorContent(HabitDraft(title = "Read Quran", iconKey = "material:quran", colorKey = "teal"), {}, {}, {})
    }

    @Test fun iconPicker() = snap("rich-icon-picker") { IconPicker("material:quran", "teal", {}) }

    @Test fun bookPage() = snap("rich-book-page") {
        val book = Book(1, "Riyad as-Salihin", 600, 214, Instant.EPOCH, null, "material:stories", "brown", "Imam an-Nawawi")
        val pages = (0L..40L).filter { it % 3 != 1L }.associate { today.minusDays(it) to (5 + it % 7).toInt() }
        val first = today.minusDays(364).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val year = generateSequence(first) { it.plusDays(1) }.takeWhile { it <= today }.map { HabitCell(it, true, it in pages) }.toList()
        BookDetailContent(BookDetailUi(book, today, pages, year), listOf(DayNote(1, today, "Chapter on sincerity")), {}, {}, {}, { _, _ -> })
    }

    @Test fun bookEditor() = snap("rich-book-editor") {
        BookEditorContent(BookDraft("Riyad as-Salihin", "600", "Imam an-Nawawi", "material:stories", "brown"), {}, {}, {})
    }
}
