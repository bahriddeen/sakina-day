package uz.sakina.data

import java.time.Instant
import androidx.room.withTransaction
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import uz.sakina.data.db.Book
import uz.sakina.data.db.BookEntity
import uz.sakina.data.db.BookLogEntity
import uz.sakina.data.db.NoteEntity
import uz.sakina.data.db.NoteOwner
import java.time.LocalDate
import uz.sakina.data.db.MindfulDatabase
import uz.sakina.data.db.toDomain
import uz.sakina.data.db.toEntity

@Singleton
class BookRepository @Inject constructor(private val db: MindfulDatabase) {
    private val books = db.bookDao()
    private val notes = db.noteDao()

    fun observeBooks(): Flow<List<Book>> = books.observeAll().map { list -> list.map { it.toDomain() } }

    /** [description] is the "Author or description" line; blank means none. */
    suspend fun addBook(
        title: String, totalPages: Int, now: Instant,
        description: String? = null, iconKey: String? = null, colorKey: String? = null,
    ): Long {
        require(title.isNotBlank()) { "Title is required" }
        require(totalPages > 0) { "Total pages must be positive" }
        return books.insert(
            BookEntity(
                title = title.trim(), totalPages = totalPages, currentPage = 0, startedAt = now, finishedAt = null,
                iconKey = iconKey, colorKey = colorKey, description = description?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
    }

    fun observeLog(id: Long): Flow<List<BookLogEntity>> = books.observeLog(id)

    /** Clamps to 0..totalPages; reaching the last page finishes the book, going back reopens it. [day]: the app's today. */
    suspend fun setPage(id: Long, page: Int, now: Instant, day: LocalDate) =
        update(id, now, day) { page }

    /** Adds [delta] pages to what is stored right now, so rapid taps never overwrite each other. */
    suspend fun advance(id: Long, delta: Int, now: Instant, day: LocalDate) =
        update(id, now, day) { it + delta }

    /** Moves the bookmark and records the pages on [day]: reading adds to the day, going back corrects it. */
    private suspend fun update(id: Long, now: Instant, day: LocalDate, page: (Int) -> Int) = db.withTransaction {
        val book = books.getById(id) ?: return@withTransaction
        val clamped = page(book.currentPage).coerceIn(0, book.totalPages)
        val finishedAt = if (clamped == book.totalPages) book.finishedAt ?: now else null
        books.update(book.copy(currentPage = clamped, finishedAt = finishedAt))
        val delta = clamped - book.currentPage
        if (delta != 0) {
            val today = (books.getLogDay(id, day)?.pages ?: 0) + delta
            if (today > 0) books.upsertLog(BookLogEntity(id, day, today)) else books.deleteLogDay(id, day)
        }
    }

    suspend fun updateBook(id: Long, title: String, totalPages: Int, description: String?, iconKey: String?, colorKey: String?) = db.withTransaction {
        val book = books.getById(id) ?: return@withTransaction
        require(title.isNotBlank() && totalPages > 0)
        val current = book.currentPage.coerceAtMost(totalPages)
        books.update(
            book.copy(
                title = title.trim(), totalPages = totalPages, currentPage = current,
                finishedAt = if (current == totalPages) book.finishedAt ?: book.startedAt else null,
                description = description?.trim()?.takeIf { it.isNotEmpty() }, iconKey = iconKey, colorKey = colorKey,
            ),
        )
    }

    /** Starts a finished book over: the bookmark back to page 0, no longer finished; its reading days stay. */
    suspend fun readAgain(id: Long) = db.withTransaction {
        val book = books.getById(id) ?: return@withTransaction
        books.update(book.copy(currentPage = 0, finishedAt = null))
    }

    suspend fun delete(id: Long) = books.delete(id)

    /** Everything Undo needs: the book, its pages per day and its notes. */
    data class BookSnapshot(val book: BookEntity, val log: List<BookLogEntity>, val notes: List<NoteEntity>)

    suspend fun deleteWithSnapshot(id: Long): BookSnapshot? = db.withTransaction {
        val book = books.getById(id) ?: return@withTransaction null
        val snapshot = BookSnapshot(book, books.getLog(id), notes.get(NoteOwner.BOOK, id))
        notes.deleteAllFor(NoteOwner.BOOK, id)
        books.delete(id) // the log goes with it (foreign key)
        snapshot
    }

    suspend fun restore(snapshot: BookSnapshot) = db.withTransaction {
        books.insert(snapshot.book)
        books.insertLogs(snapshot.log)
        notes.insertAll(snapshot.notes)
    }

    /** Re-inserts a deleted book with its original id. */
    suspend fun restore(book: Book) {
        books.insert(book.toEntity())
    }
}

object BookStats {
    /** Consecutive days with reading, ending today, or yesterday if today has none yet. */
    fun streak(readDays: Set<LocalDate>, today: LocalDate): Int {
        var d = if (today in readDays) today else today.minusDays(1)
        var n = 0
        while (d in readDays) { n++; d = d.minusDays(1) }
        return n
    }
}
