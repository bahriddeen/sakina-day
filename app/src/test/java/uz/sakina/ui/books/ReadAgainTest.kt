package uz.sakina.ui.books

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.db.Book
import uz.sakina.more.MoreContent
import uz.sakina.ui.theme.MindfulTheme

/** A finished book offers Read again instead of the page buttons; a book page deletes after asking; More opens Settings from its header. */
@RunWith(AndroidJUnit4::class)
class ReadAgainTest {
    @get:Rule val compose = createComposeRule()
    private val today = LocalDate.of(2026, 10, 13)

    @Test fun aFinishedBookSaysWhenAndOffersReadAgain() {
        var again = 0
        val book = Book(2, "Atomic Habits", 320, 320, Instant.EPOCH, Instant.EPOCH)
        compose.setContent {
            MindfulTheme { BookDetailContent(BookDetailUi(book, today, emptyMap(), emptyList(), finishedOn = LocalDate.of(2026, 10, 4)), emptyList(), {}, {}, {}, { _, _ -> }, onReadAgain = { again++ }) }
        }
        compose.onNode(hasText("Finished on", substring = true)).assertExists()
        compose.onAllNodes(hasText("+1")).assertCountEquals(0)
        compose.onNode(hasText("Read again") and hasClickAction()).performClick()
        assertThat(again).isEqualTo(1)
    }

    @Test fun moreOpensSettingsFromItsHeader() {
        var settings = 0
        compose.setContent { MindfulTheme { MoreContent(emptyList(), onOpen = {}, onOpenSettings = { settings++ }) } }
        compose.onNode(androidx.compose.ui.test.hasContentDescription("Settings") and hasClickAction()).performClick()
        assertThat(settings).isEqualTo(1)
    }

    @Test fun theBookPageDeletesAfterAsking() {
        var deleted = 0
        val book = Book(1, "Riyad as-Salihin", 420, 268, Instant.EPOCH, null)
        compose.setContent { MindfulTheme { BookDetailContent(BookDetailUi(book, today, emptyMap(), emptyList()), emptyList(), {}, {}, {}, { _, _ -> }, onDelete = { deleted++ }) } }
        compose.onAllNodes(androidx.compose.ui.test.hasScrollAction())[0].performScrollToNode(hasText("Delete book"))
        compose.onNode(hasText("Delete book") and hasClickAction()).performClick()
        assertThat(deleted).isEqualTo(0)
        compose.onNode(hasText("Delete") and hasClickAction()).performClick()
        assertThat(deleted).isEqualTo(1)
    }
}
