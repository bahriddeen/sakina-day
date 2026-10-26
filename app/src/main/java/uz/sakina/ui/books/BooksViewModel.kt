package uz.sakina.ui.books

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import uz.sakina.data.BookRepository
import uz.sakina.data.db.Book
import uz.sakina.sound.UiSound
import uz.sakina.sound.UiSounds

/** [zone]: the app's timezone, for the day a book was finished. */
data class BooksUi(
    val reading: List<Book> = emptyList(),
    val finished: List<Book> = emptyList(),
    val zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
)

@HiltViewModel
class BooksViewModel @Inject constructor(
    private val books: BookRepository,
    private val dayState: uz.sakina.ui.state.DayStateSource,
    private val clock: Clock,
    private val sounds: UiSounds = UiSounds.None,
) : ViewModel() {
    /** The delete in flight (or done); Undo waits for it, so even an instant Undo restores everything. */
    private var lastDeleted: kotlinx.coroutines.Deferred<BookRepository.BookSnapshot?>? = null

    val ui: StateFlow<BooksUi> = kotlinx.coroutines.flow.combine(books.observeBooks(), dayState.day) { list, day ->
        BooksUi(list.filterNot { it.isFinished }, list.filter { it.isFinished }.sortedByDescending { it.finishedAt }, day.zone)
    }
        .stateIn(viewModelScope, SharingStarted.Eagerly, BooksUi())

    /** Returns false (and saves nothing) when the title is blank or the page count is not a positive number. */
    fun add(title: String, pages: String, author: String = "", iconKey: String? = null, colorKey: String? = null): Boolean {
        val total = pages.trim().toIntOrNull()
        if (total == null || title.isBlank() || total <= 0 || total > 100_000) return false.also { sounds.play(UiSound.ERROR) }
        sounds.play(UiSound.ADD)
        viewModelScope.launch { books.addBook(title, total, clock.instant(), author, iconKey, colorKey) }
        return true
    }

    fun add(book: NewBook): Boolean = add(book.title, book.pages, book.author, book.iconKey, book.colorKey)

    fun advance(book: Book, delta: Int) {
        viewModelScope.launch { books.advance(book.id, delta, clock.instant(), dayState.day.first().today) }
    }

    fun setPage(book: Book, page: Int) {
        viewModelScope.launch { books.setPage(book.id, page, clock.instant(), dayState.day.first().today) }
    }

    /** Deletes with its reading log and notes, kept for Undo. */
    fun delete(book: Book) {
        sounds.play(UiSound.REMOVE)
        lastDeleted = viewModelScope.async { books.deleteWithSnapshot(book.id) }
    }

    fun undoDelete() {
        val pending = lastDeleted ?: return
        lastDeleted = null
        viewModelScope.launch { pending.await()?.let { books.restore(it) } }
    }
}
