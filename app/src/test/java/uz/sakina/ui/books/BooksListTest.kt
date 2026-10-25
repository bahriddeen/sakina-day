package uz.sakina.ui.books

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.db.Book
import uz.sakina.ui.theme.MindfulTheme

/** Books: "Reading" with its count above one card; Finished folded into one row until opened, then Hide. */
@RunWith(AndroidJUnit4::class)
class BooksListTest {
    @get:Rule val compose = createComposeRule()

    private val reading = Book(1, "Riyad as-Salihin", 420, 268, Instant.EPOCH, null)
    private val finished = Book(2, "Atomic Habits", 320, 320, Instant.EPOCH, Instant.parse("2026-10-04T10:00:00Z"))

    @Test fun finishedBooksFoldIntoOneRowUntilOpened() {
        compose.setContent { MindfulTheme { BooksContent(BooksUi(listOf(reading), listOf(finished)), BookActions()) } }
        compose.onNode(hasText("Reading")).assertIsDisplayed()
        compose.onNode(hasText("Page 268 of 420 · 63%")).assertIsDisplayed()
        compose.onAllNodes(hasText("Atomic Habits")).assertCountEquals(0)
        compose.onNode(hasText("Finished", substring = true) and hasClickAction()).performClick()
        compose.onNode(hasText("Atomic Habits")).assertIsDisplayed()
        compose.onNode(hasText("320 pages · finished", substring = true)).assertIsDisplayed()
        compose.onNode(hasText("Hide") and hasClickAction()).performClick()
        compose.onAllNodes(hasText("Atomic Habits")).assertCountEquals(0)
    }
}
