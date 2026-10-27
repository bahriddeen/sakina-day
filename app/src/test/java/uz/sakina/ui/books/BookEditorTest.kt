package uz.sakina.ui.books

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.testing.TestEnv
import uz.sakina.ui.theme.MindfulTheme

/** Edit book: Title, Author, Pages beside the page you're on, Icon and colour, Mark as finished beside Delete. */
@RunWith(AndroidJUnit4::class)
class BookEditorTest {
    @get:Rule val compose = createComposeRule()
    private val env = TestEnv()

    @After fun tearDown() = env.close()

    @Test fun thePageYouAreOnMovesTheBookmarkAndCountsTowardToday() = runBlocking {
        val id = env.books.addBook("Riyad", 420, env.now, description = "Imam an-Nawawi")
        env.books.setPage(id, 260, env.now, env.dayState.state.first().today.minusDays(1))
        val vm = env.vm { BookEditorViewModel(env.books, env.dayState, env.clock) }
        vm.load(id).join()
        assertThat(vm.draft.value).isEqualTo(BookDraft("Riyad", "420", "Imam an-Nawawi", null, null, "260"))
        vm.update { it.copy(author = "an-Nawawi", page = "268") }
        assertThat(vm.save()).isTrue()
        val book = env.books.observeBooks().first().single()
        assertThat(book.currentPage).isEqualTo(268)
        assertThat(book.description).isEqualTo("an-Nawawi")
        assertThat(env.books.observeLog(id).first().single { it.date == env.dayState.state.first().today }.pages).isEqualTo(8)
        Unit
    }

    @Test fun turningThePhoneKeepsWhatIsBeingEdited() = runBlocking {
        val id = env.books.addBook("Riyad", 420, env.now)
        val vm = env.vm { BookEditorViewModel(env.books, env.dayState, env.clock) }
        vm.load(id).join()
        vm.update { it.copy(title = "Riyad as-Salihin", page = "40") }
        // After a rotation the screen is composed again and asks for the same book again.
        vm.load(id).join()
        assertThat(vm.draft.value!!.title).isEqualTo("Riyad as-Salihin")
        assertThat(vm.draft.value!!.page).isEqualTo("40")
    }

    @Test fun markAsFinishedMovesToTheLastPageAndSaves() {
        var draft = BookDraft("Riyad", "420", "", null, null, "268")
        var saved = 0
        compose.setContent { MindfulTheme { BookEditorContent(draft, { draft = it(draft) }, onSave = { saved++ }, onClose = {}) } }
        compose.onNode(hasText("Mark as finished") and hasClickAction()).performClick()
        assertThat(draft.page).isEqualTo("420")
        assertThat(saved).isEqualTo(1)
    }

    @Test fun aFinishedBookOffersOnlyDelete() {
        compose.setContent { MindfulTheme { BookEditorContent(BookDraft("Riyad", "420", "", null, null, "420"), {}, onSave = {}, onClose = {}) } }
        compose.onAllNodes(hasText("Mark as finished")).assertCountEquals(0)
        compose.onAllNodes(hasText("Delete") and hasClickAction()).assertCountEquals(1)
    }
}
