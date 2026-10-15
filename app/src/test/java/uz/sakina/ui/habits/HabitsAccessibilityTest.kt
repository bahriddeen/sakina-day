package uz.sakina.ui.habits

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.HabitStats
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.Prayer
import uz.sakina.ui.theme.MindfulTheme

/** The day strip under each habit is how habits are ticked; TalkBack must hear which day and whether it is done. */
@RunWith(AndroidJUnit4::class)
class HabitsAccessibilityTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 10, 13) // a Tuesday
    private val habit = Activity(1, "Morning Dhikr", Category.SPIRITUAL, Anchor.AfterPrayer(Prayer.FAJR), 15, RecurrenceRule.Daily, today.minusDays(30), null, 0, Instant.EPOCH)

    private fun day(label: String, state: String) =
        hasContentDescription(label, substring = true) and SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state)

    @Test fun eachDayOfTheStripSaysItsDateAndWhetherItIsDone() {
        val done = setOf(today)
        val summary = HabitStats.summarize(habit, done, today)
        compose.setContent { MindfulTheme { HabitsContent(HabitsUi(today, listOf(summary), mapOf(1L to done)), { _, _ -> }, {}) } }
        compose.onAllNodes(day("Tuesday 13 October", "Done")).assertCountEquals(1)
        compose.onAllNodes(day("Monday 12 October", "Not done")).assertCountEquals(1)
    }
}
