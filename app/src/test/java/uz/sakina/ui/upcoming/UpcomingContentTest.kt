package uz.sakina.ui.upcoming

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.PlannedTask
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.Prayer
import uz.sakina.ui.theme.MindfulTheme

/** The Upcoming screen: day headings, folded habits, and where a tap leads. */
@RunWith(AndroidJUnit4::class)
class UpcomingContentTest {
    @get:Rule val compose = createComposeRule()
    private val today = LocalDate.of(2026, 10, 12) // a Monday
    private fun task(title: String, date: LocalDate, track: Boolean = false) = PlannedTask(
        Activity(title.hashCode().toLong(), title, Category.SPIRITUAL, Anchor.AfterPrayer(Prayer.FAJR), 20, if (track) RecurrenceRule.Daily else RecurrenceRule.Once(date), today, null, 0, Instant.EPOCH, trackHabit = track),
        date, null, null,
    )
    private val ui = UpcomingUi(
        today, ZoneId.of("Asia/Tashkent"), DayOfWeek.MONDAY,
        (0L..9L).map { i ->
            val d = today.plusDays(i)
            UpcomingDay(d, if (i == 1L) listOf(task("Dentist", d)) else emptyList(), listOf(task("Morning Dhikr", d, track = true), task("Quran", d, track = true)))
        },
    )

    @Test fun headingsSayTodayAndTomorrowAndHabitsFoldIntoOneLine() {
        compose.setContent { MindfulTheme { UpcomingContent(ui, {}, {}, {}, {}, {}, {}, {}) } }
        compose.onNode(hasText("Monday, 12 Oct")).assertExists()
        compose.onNode(hasText(" · Today")).assertExists()
        compose.onNode(hasText(" · Tomorrow")).assertExists()
        compose.onNode(hasText("Dentist")).assertExists()
        compose.onAllNodes(hasText("Morning Dhikr")).assertCountEquals(0)
        compose.onAllNodes(hasText("2 habits") and hasClickAction()).onFirst().performClick()
        compose.onAllNodes(hasText("Morning Dhikr")).assertCountEquals(1)
    }

    @Test fun aHeadingOpensItsDayAndPlusAddsToTheShownDay() {
        val opened = mutableListOf<LocalDate>()
        val added = mutableListOf<LocalDate>()
        compose.setContent { MindfulTheme { UpcomingContent(ui, {}, {}, { opened += it }, { added += it }, {}, {}, {}) } }
        compose.onNode(hasText("Monday, 12 Oct") and hasClickAction()).performClick()
        compose.onNode(hasContentDescription("Add") and hasClickAction()).performClick()
        assertThat(opened).containsExactly(today)
        assertThat(added).containsExactly(today)
    }

    @Test fun aFutureTaskCannotBeTickedButOpens() {
        val openedTasks = mutableListOf<String>()
        val ticked = mutableListOf<String>()
        compose.setContent { MindfulTheme { UpcomingContent(ui, {}, { openedTasks += it.activity.title }, {}, {}, { ticked += it.activity.title }, {}, {}) } }
        compose.onAllNodes(hasContentDescription("Dentist")).assertCountEquals(0) // no tick box on a future day
        compose.onNode(hasText("Dentist") and hasClickAction()).performClick()
        assertThat(openedTasks).containsExactly("Dentist")
        assertThat(ticked).isEmpty()
    }

    @org.robolectric.annotation.Config(qualifiers = "w360dp-h1000dp")
    @Test fun withTheMonthOpenTheCalendarFollowsTheListIntoTheNextMonth() {
        val long = ui.copy(days = (0L..40L).map { UpcomingDay(today.plusDays(it), emptyList(), emptyList()) })
        compose.setContent { MindfulTheme { UpcomingContent(long, {}, {}, {}, {}, {}, {}, {}, startExpanded = true) } }
        compose.onNode(hasText("October 2026")).assertExists()
        compose.onNode(androidx.compose.ui.test.hasScrollAction() and androidx.compose.ui.test.hasAnyDescendant(hasText("Nothing planned")))
            .performScrollToNode(hasText("Monday, 9 Nov"))
        compose.waitForIdle()
        compose.onNode(hasText("November 2026")).assertExists()
    }

    @Test fun calendarDaysSayTheirWholeDateToTalkBack() {
        compose.setContent { MindfulTheme { UpcomingContent(ui, {}, {}, {}, {}, {}, {}, {}) } }
        compose.onNode(hasContentDescription("Thursday, 15 Oct") and hasClickAction()).assertExists()
    }
}
