package uz.sakina.ui.habits

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.HabitKind
import uz.sakina.planner.HabitStats
import uz.sakina.planner.RecurrenceRule
import uz.sakina.planner.TodayProgress
import uz.sakina.prayer.Prayer
import uz.sakina.ui.theme.MindfulTheme

/** The Habits tab in groups: due today (each with a tick), not today, and quitting; the summary says what is left. */
@RunWith(AndroidJUnit4::class)
class HabitsGroupsTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 10, 13) // a Tuesday
    private fun habit(id: Long, title: String, rule: RecurrenceRule = RecurrenceRule.Daily, kind: HabitKind = HabitKind.BUILD) =
        Activity(id, title, Category.SPIRITUAL, Anchor.AfterPrayer(Prayer.FAJR), 15, rule, today.minusDays(30), null, 0, Instant.EPOCH, kind = kind)

    private val quran = habit(1, "Quran")
    private val gym = habit(2, "Gym", RecurrenceRule.Weekly(setOf(6)))
    private val sugar = habit(3, "No sugar", kind = HabitKind.QUIT)
    private val quranDone = setOf(today.minusDays(1), today.minusDays(2), today.minusDays(3))

    private fun ui(done: Set<LocalDate> = quranDone) = HabitsUi(
        today,
        listOf(HabitStats.summarize(quran, done, today), HabitStats.summarize(gym, emptySet(), today), HabitStats.summarize(sugar, (0L..9L).map { today.minusDays(it) }.toSet(), today)),
        mapOf(1L to done),
        todayProgress = TodayProgress(if (today in done) 1 else 0, 1),
    )

    private fun tick(title: String, state: ToggleableState) =
        hasContentDescription(title) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox) and
            SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, state)

    @Test fun habitsAreGroupedAndOnlyThoseDueTodayHaveATick() {
        val ticked = mutableListOf<Pair<Long, LocalDate>>()
        compose.setContent { MindfulTheme { HabitsContent(ui(), { id, d -> ticked += id to d }, {}) } }
        compose.onNode(hasText("1 left today")).assertIsDisplayed()
        val list = compose.onAllNodes(hasScrollAction()).onFirst()
        for (label in listOf("TODAY", "NOT TODAY", "QUITTING")) list.performScrollToNode(hasText(label))
        list.performScrollToNode(hasText("Quran"))
        compose.onNode(tick("Quran", ToggleableState.Off)).performClick()
        assertThat(ticked).containsExactly(1L to today)
        compose.onAllNodes(tick("Gym", ToggleableState.Off)).assertCountEquals(0)
        compose.onAllNodes(tick("No sugar", ToggleableState.Off)).assertCountEquals(0)
    }

    @Test fun streaksAreInWordsAndADoneTickIsTicked() {
        compose.setContent { MindfulTheme { HabitsContent(ui(quranDone + today), { _, _ -> }, {}) } }
        compose.onNode(hasText("All done today")).assertIsDisplayed()
        compose.onAllNodes(hasText("Daily · 4 days in a row")).onFirst().assertIsDisplayed()
        compose.onAllNodes(tick("Quran", ToggleableState.On)).assertCountEquals(1)
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("10 days clean"))
    }

    @Test fun eachStripShowsTheLastFourteenDays() {
        compose.setContent { MindfulTheme { HabitsContent(ui(), { _, _ -> }, {}) } }
        compose.onAllNodes(hasContentDescription("Quran, ", substring = true)).assertCountEquals(14)
    }
}
