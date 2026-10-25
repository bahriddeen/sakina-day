package uz.sakina.ui.habits

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.DayNote
import uz.sakina.ui.theme.MindfulTheme

/** Writing a note never depends on a hidden gesture: a button opens today's, and the card says how to reach another day. */
@RunWith(AndroidJUnit4::class)
class NotesCardTest {
    @get:Rule val compose = createComposeRule()
    private val today = LocalDate.of(2026, 10, 13)

    @Test fun withNoNotesAButtonWritesTodaysAndTheHintNamesOtherDays() {
        val opened = mutableListOf<LocalDate>()
        compose.setContent { MindfulTheme { NotesCard(emptyList(), today, "For another day, press and hold it in the calendar above.") { opened += it } } }
        compose.onNode(hasText("For another day", substring = true)).assertExists()
        compose.onNode(hasText("Write today’s note") and hasClickAction()).assertHeightIsAtLeast(48.dp).performClick()
        assertThat(opened).containsExactly(today)
    }

    @Test fun addOpensTodayUntilTodayHasANote() {
        val opened = mutableListOf<LocalDate>()
        var notes by mutableStateOf(listOf(DayNote(1, today.minusDays(2), "Read with my brother")))
        compose.setContent { MindfulTheme { NotesCard(notes, today, "") { opened += it } } }
        compose.onNode(hasText("Add") and hasClickAction()).performClick()
        assertThat(opened).containsExactly(today)
        notes = listOf(DayNote(2, today, "Felt calm")) + notes
        compose.onAllNodes(hasText("Add") and hasClickAction()).assertCountEquals(0)
        compose.onNode(hasText("Felt calm") and hasClickAction()).performClick()
        assertThat(opened).containsExactly(today, today).inOrder()
    }
}
