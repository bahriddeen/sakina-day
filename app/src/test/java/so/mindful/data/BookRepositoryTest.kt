package so.mindful.data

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
import so.mindful.data.db.MindfulDatabase

@RunWith(AndroidJUnit4::class)
class BookRepositoryTest {
    private lateinit var db: MindfulDatabase
    private lateinit var repo: BookRepository
    private val now = Instant.ofEpochMilli(1_791_900_000_000)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MindfulDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = BookRepository(db)
    }

    @After fun tearDown() = db.close()

    @Test fun progressClampsAndFinishes() = runBlocking {
        val id = repo.addBook("Fotimaning bolasi", 176, now)
        repo.setPage(id, 90, now)
        assertThat(repo.observeBooks().first().single().percent).isEqualTo(51)
        repo.setPage(id, 500, now)
        val finished = repo.observeBooks().first().single()
        assertThat(finished.currentPage).isEqualTo(176)
        assertThat(finished.finishedAt).isEqualTo(now)
        repo.setPage(id, 100, now)
        assertThat(repo.observeBooks().first().single().isFinished).isFalse()
        repo.setPage(id, -3, now)
        assertThat(repo.observeBooks().first().single().currentPage).isEqualTo(0)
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
        (1..20).map { async(Dispatchers.IO) { repo.advance(id, 1, now); Unit } }.awaitAll()
        assertThat(repo.observeBooks().first().single().currentPage).isEqualTo(20)
    }
}
