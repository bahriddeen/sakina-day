package uz.sakina.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.db.MindfulDatabase

@RunWith(AndroidJUnit4::class)
class BookRepositoryTest {
    private lateinit var db: MindfulDatabase
    private lateinit var repo: BookRepository
    private val now = Instant.ofEpochMilli(1_791_900_000_000)
    private val onDay = java.time.LocalDate.of(2026, 10, 13)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MindfulDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = BookRepository(db)
    }

    @After fun tearDown() = db.close()

    @Test fun progressClampsAndFinishes() = runBlocking {
        val id = repo.addBook("Fotimaning bolasi", 176, now)
        repo.setPage(id, 90, now, onDay)
        assertThat(repo.observeBooks().first().single().percent).isEqualTo(51)
        repo.setPage(id, 500, now, onDay)
        val finished = repo.observeBooks().first().single()
        assertThat(finished.currentPage).isEqualTo(176)
        assertThat(finished.finishedAt).isEqualTo(now)
        repo.setPage(id, 100, now, onDay)
        assertThat(repo.observeBooks().first().single().isFinished).isFalse()
        repo.setPage(id, -3, now, onDay)
        assertThat(repo.observeBooks().first().single().currentPage).isEqualTo(0)
    }

    @Test fun readAgainStartsOverAndKeepsTheReadingDays() = runBlocking {
        val id = repo.addBook("Atomic Habits", 320, now)
        repo.setPage(id, 320, now, onDay)
        repo.readAgain(id)
        val book = repo.observeBooks().first().single()
        assertThat(book.currentPage).isEqualTo(0)
        assertThat(book.isFinished).isFalse()
        assertThat(repo.observeLog(id).first().single().pages).isEqualTo(320)
    }

    @Test fun deleteAndRestore() = runBlocking {
        val id = repo.addBook("Atomic Habits", 320, now)
        val book = repo.observeBooks().first().single()
        repo.delete(id)
        assertThat(repo.observeBooks().first()).isEmpty()
        repo.restore(book)
        assertThat(repo.observeBooks().first().single()).isEqualTo(book)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsZeroPages(): Unit = runBlocking { repo.addBook("Empty", 0, now); Unit }

    @Test fun rapidAdvancesAreNeverLost() = runBlocking {
        val id = repo.addBook("Fotimaning bolasi", 176, now)
        (1..20).map { async(Dispatchers.IO) { repo.advance(id, 1, now, onDay); Unit } }.awaitAll()
        assertThat(repo.observeBooks().first().single().currentPage).isEqualTo(20)
    }

    private val day = java.time.LocalDate.of(2026, 10, 13)

    @Test fun pagesReadAreLoggedPerDay() = runBlocking {
        val id = repo.addBook("Riyad", 500, now)
        repo.advance(id, 10, now, day)
        repo.advance(id, 5, now, day)
        repo.advance(id, 7, now, day.plusDays(1))
        repo.setPage(id, 20, now, day.plusDays(1)) // went back 2 pages: corrects that day
        val log = repo.observeLog(id).first()
        assertThat(log.map { it.date to it.pages }).containsExactly(day to 15, day.plusDays(1) to 5).inOrder()
    }

    @Test fun readingStreakCountsConsecutiveDays() {
        val days = setOf(day, day.minusDays(1), day.minusDays(2), day.minusDays(5))
        assertThat(BookStats.streak(days, day)).isEqualTo(3)
        // Not read yet today: yesterday's run still counts.
        assertThat(BookStats.streak(days - day, day)).isEqualTo(2)
        assertThat(BookStats.streak(emptySet(), day)).isEqualTo(0)
    }

    @Test fun deletingABookAndUndoingKeepsItsLogAndNotes() = runBlocking {
        val id = repo.addBook("Riyad", 500, now)
        repo.advance(id, 10, now, day)
        NoteRepository(db).save(uz.sakina.data.db.NoteOwner.BOOK, id, day, "On patience", now)
        val snapshot = repo.deleteWithSnapshot(id)!!
        assertThat(repo.observeBooks().first()).isEmpty()
        repo.restore(snapshot)
        assertThat(repo.observeLog(id).first().single().pages).isEqualTo(10)
        assertThat(NoteRepository(db).observe(uz.sakina.data.db.NoteOwner.BOOK, id).first().single().text).isEqualTo("On patience")
    }

    @Test fun aBooksLookCanBeChanged() = runBlocking {
        val id = repo.addBook("Riyad", 500, now)
        repo.updateBook(id, title = "Riyad as-Salihin", totalPages = 600, description = "Imam an-Nawawi", iconKey = "material:book", colorKey = "teal")
        val b = repo.observeBooks().first().single()
        assertThat(listOf(b.title, b.totalPages, b.description, b.iconKey, b.colorKey))
            .containsExactly("Riyad as-Salihin", 600, "Imam an-Nawawi", "material:book", "teal").inOrder()
    }
}
