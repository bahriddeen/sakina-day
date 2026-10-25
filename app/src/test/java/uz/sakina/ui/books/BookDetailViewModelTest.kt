package uz.sakina.ui.books

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.testing.TestEnv
import uz.sakina.testing.await

@RunWith(AndroidJUnit4::class)
class BookDetailViewModelTest {
    private val env = TestEnv()
    private val today = LocalDate.of(2026, 10, 13)
    private val id = runBlocking { env.books.addBook("Riyad", 500, env.now) }
    private val vm = env.vm { BookDetailViewModel(env.books, env.notes, env.dayState, env.clock) }

    @After fun tearDown() = env.close()

    @Test fun readingDaysStreakAndAverage() = runBlocking {
        env.books.advance(id, 20, env.now, today.minusDays(2))
        env.books.advance(id, 10, env.now, today.minusDays(1))
        vm.load(id)
        val ui = vm.ui.await { it != null && it.daysRead == 2 }!!
        assertThat(ui.streak).isEqualTo(2) // yesterday and the day before; today not read yet
        assertThat(ui.averagePages).isEqualTo(15)
        vm.advance(12)
        val after = vm.ui.await { it != null && it.daysRead == 3 && it.book.currentPage == 42 }!!
        assertThat(after.streak).isEqualTo(3)
        assertThat(after.pagesOn[today]).isEqualTo(12)
        assertThat(after.book.currentPage).isEqualTo(42)
    }

    @Test fun notesAreKeptPerDay() = runBlocking {
        vm.load(id)
        vm.ui.await { it != null }
        vm.saveNote(today, "On patience")
        assertThat(vm.notes.await { it.isNotEmpty() }.single().text).isEqualTo("On patience")
    }

    @Test fun aDeletedBookClosesItsPage() = runBlocking {
        vm.load(id)
        vm.ui.await { it != null }
        env.books.delete(id)
        assertThat(vm.missing.await { it }).isTrue()
    }
}
