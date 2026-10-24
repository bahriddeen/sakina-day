package uz.sakina.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.click
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.settings.AppSettings
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.HabitStats
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.CalcMethod
import uz.sakina.prayer.Prayer
import uz.sakina.ui.habits.HabitsContent
import uz.sakina.ui.habits.HabitsUi
import uz.sakina.ui.theme.MindfulTheme
import uz.sakina.ui.today.TodayActions
import uz.sakina.ui.today.TodayContent
import uz.sakina.ui.today.TodayScreenshotTest

/**
 * Small controls on Today and Habits look small but take touches over 48 dp (or the whole gap to their neighbours):
 * Compose's minimum touch target does it without moving anything, so these tests guard it. Tabs say which is selected.
 */
@RunWith(AndroidJUnit4::class)
class TouchTargetTest {
    @get:Rule val compose = createComposeRule()

    private val checkbox = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Checkbox)
    private fun bounds(m: SemanticsMatcher): DpRect = compose.onNode(m).getBoundsInRoot()

    /** The area that takes touches and that TalkBack and Accessibility Scanner see: Compose grows small controls to 48 dp. */
    private fun assertTouchAtLeast(m: SemanticsMatcher, w: Dp, h: Dp) {
        val r = compose.onNode(m).fetchSemanticsNode().touchBoundsInRoot
        val density = compose.density.density
        assertThat(r.width / density).isAtLeast(w.value - 0.5f)
        assertThat(r.height / density).isAtLeast(h.value - 0.5f)
    }

    // ---- Today ----

    private val today = TodayScreenshotTest().ui(
        AppSettings(city = "Andijon", latitude = 41.31, longitude = 69.28, timezone = "Asia/Tashkent", method = CalcMethod.ISNA),
    )

    @Test fun todaysTickBoxesAndAddButtonTakeA48dpTouch() {
        compose.setContent { MindfulTheme { TodayContent(today, TodayActions()) } }
        assertTouchAtLeast(hasContentDescription("Add") and hasClickAction(), 48.dp, 48.dp)
        val list = compose.onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasContentDescription("Maghrib"))
        assertTouchAtLeast(hasContentDescription("Maghrib") and checkbox, 48.dp, 48.dp)
        list.performScrollToNode(hasContentDescription("Night Dhikr"))
        assertTouchAtLeast(hasContentDescription("Night Dhikr") and checkbox, 48.dp, 48.dp)
    }

    @Test fun aTapJustBesideATasksTickBoxTicksItInsteadOfOpeningTheTask() {
        var toggled = 0
        var opened = 0
        compose.setContent { MindfulTheme { TodayContent(today, TodayActions(onToggleDone = { toggled++ }, onOpenTask = { opened++ })) } }
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasContentDescription("Night Dhikr"))
        val box = bounds(hasContentDescription("Night Dhikr") and checkbox)
        val title = compose.onNode(hasText("Night Dhikr"), useUnmergedTree = true).getBoundsInRoot()
        // 7 dp before the title: in the gap between the tick box and the text, outside the 22 dp box.
        val at = DpOffset(title.left - 7.dp, (box.top + box.bottom) / 2)
        compose.onRoot().performTouchInput { click(at.toPx(density)) }
        compose.waitForIdle()
        assertThat(toggled).isEqualTo(1)
        assertThat(opened).isEqualTo(0)
    }

    @Test fun aTapJustBesideAPrayersCircleTicksIt() {
        val prayed = mutableListOf<Prayer>()
        compose.setContent { MindfulTheme { TodayContent(today, TodayActions(onTogglePrayer = { prayed += it })) } }
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasContentDescription("Isha"))
        val circle = bounds(hasContentDescription("Isha") and checkbox)
        val center = DpOffset((circle.left + circle.right) / 2, (circle.top + circle.bottom) / 2)
        // 20 dp right of the centre: outside the 28 dp circle, inside a 48 dp target.
        compose.onRoot().performTouchInput { click(DpOffset(center.x + 20.dp, center.y).toPx(density)) }
        compose.waitForIdle()
        assertThat(prayed).containsExactly(Prayer.ISHA)
    }

    // ---- Habits ----

    private val day = LocalDate.of(2026, 10, 13)
    private fun habit(id: Long, title: String) =
        Activity(id, title, Category.SPIRITUAL, Anchor.AfterPrayer(Prayer.FAJR), 15, RecurrenceRule.Daily, day.minusDays(30), null, 0, Instant.EPOCH)
    private val habits = listOf(habit(1, "Morning Dhikr"), habit(2, "Quran"))
    private val habitsUi = HabitsUi(day, habits.map { HabitStats.summarize(it, emptySet(), day) }, emptyMap())

    @Test fun habitsHeaderButtonsAndDayCellsTakeTheTouchTheyCan() {
        compose.setContent { MindfulTheme { HabitsContent(habitsUi, { _, _ -> }, {}) } }
        assertTouchAtLeast(hasContentDescription("New habit") and hasClickAction(), 48.dp, 48.dp)
        assertTouchAtLeast(hasContentDescription("Reorder habits") and hasClickAction(), 48.dp, 48.dp)
        // Day cells are 22 dp wide with the gaps stretched between them: at least 16 dp, and 48 dp of height.
        assertTouchAtLeast(hasContentDescription("Morning Dhikr, Tuesday 13 October"), 16.dp, 48.dp)
    }

    @Test fun aTapJustAboveADayCellTicksThatDay() {
        val ticked = mutableListOf<LocalDate>()
        var opened = 0
        compose.setContent { MindfulTheme { HabitsContent(habitsUi, { _, d -> ticked += d }, {}, onOpenHabit = { opened++ }) } }
        val cell = bounds(hasContentDescription("Morning Dhikr, Tuesday 13 October"))
        val center = DpOffset((cell.left + cell.right) / 2, (cell.top + cell.bottom) / 2)
        // 20 dp above the centre: outside the 30 dp cell, inside a 48 dp target.
        compose.onRoot().performTouchInput { click(DpOffset(center.x, center.y - 20.dp).toPx(density)) }
        compose.waitForIdle()
        assertThat(ticked).containsExactly(day)
        assertThat(opened).isEqualTo(0)
    }

    // ---- Bottom bar ----

    @Test fun theBottomTabsSayWhichOneIsSelected() {
        compose.setContent { MindfulTheme { BottomBar(selected = 1) {} } }
        compose.onNode(hasText("Habits") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).assertIsSelected()
        compose.onNode(hasText("Today") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).assertIsNotSelected()
    }

    private data class DpOffset(val x: Dp, val y: Dp) {
        fun toPx(density: Float) = Offset(x.value * density, y.value * density)
    }
}
