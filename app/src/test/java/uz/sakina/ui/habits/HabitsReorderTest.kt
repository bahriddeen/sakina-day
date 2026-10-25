package uz.sakina.ui.habits

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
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
import uz.sakina.planner.HabitStats
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.Prayer
import uz.sakina.ui.theme.MindfulTheme

/** Reorder: × on the left leaves, Done on the right saves (only when the order changed); every row has a handle. */
@RunWith(AndroidJUnit4::class)
class HabitsReorderTest {
    @get:Rule val compose = createComposeRule()

    private val today = LocalDate.of(2026, 10, 13)
    private val habits = listOf(1L to "Quran", 2L to "Walk").map { (id, title) ->
        HabitStats.summarize(Activity(id, title, Category.SPIRITUAL, Anchor.AfterPrayer(Prayer.FAJR), 15, RecurrenceRule.Daily, today, null, 0, Instant.EPOCH), emptySet(), today)
    }

    @Test fun closeAndAnUnchangedDoneLeaveWithoutSaving() {
        var closed = 0
        val saved = mutableListOf<List<Long>>()
        compose.setContent { MindfulTheme { HabitsReorderContent(habits, onClose = { closed++ }, onDone = { saved += it }) } }
        compose.onAllNodes(hasContentDescription("Drag to move")).assertCountEquals(2)
        compose.onNode(hasContentDescription("Close") and hasClickAction()).performClick()
        compose.onNode(hasText("Done") and hasClickAction()).performClick()
        assertThat(closed).isEqualTo(2)
        assertThat(saved).isEmpty()
    }
}
