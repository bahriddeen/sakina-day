package so.mindful.data

import java.time.Instant
import androidx.room.withTransaction
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import so.mindful.data.db.Book
import so.mindful.data.db.BookEntity
import so.mindful.data.db.MindfulDatabase
import so.mindful.data.db.toDomain
import so.mindful.data.db.toEntity

@Singleton
class BookRepository @Inject constructor(private val db: MindfulDatabase) {
    private val books = db.bookDao()

    fun observeBooks(): Flow<List<Book>> = books.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun addBook(title: String, totalPages: Int, now: Instant): Long {
        require(title.isNotBlank()) { "Title is required" }
        require(totalPages > 0) { "Total pages must be positive" }
        return books.insert(BookEntity(title = title.trim(), totalPages = totalPages, currentPage = 0, startedAt = now, finishedAt = null))
    }

    /** Clamps to 0..totalPages; reaching the last page finishes the book, going back reopens it. */
    suspend fun setPage(id: Long, page: Int, now: Instant) = update(id, now) { page }

    /** Adds [delta] pages to what is stored right now, so rapid taps never overwrite each other. */
    suspend fun advance(id: Long, delta: Int, now: Instant) = update(id, now) { it + delta }

    private suspend fun update(id: Long, now: Instant, page: (Int) -> Int) = db.withTransaction {
        val book = books.getById(id) ?: return@withTransaction
        val clamped = page(book.currentPage).coerceIn(0, book.totalPages)
        val finishedAt = if (clamped == book.totalPages) book.finishedAt ?: now else null
        books.update(book.copy(currentPage = clamped, finishedAt = finishedAt))
    }

    suspend fun delete(id: Long) = books.delete(id)

    /** Re-inserts a deleted book with its original id (used by Undo). */
    suspend fun restore(book: Book) {
        books.insert(book.toEntity())
    }
}
