package uz.sakina.ui.books

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.sound.UiSound
import uz.sakina.testing.TestEnv
import uz.sakina.testing.await

@RunWith(AndroidJUnit4::class)
class BooksViewModelTest {
    private val env = TestEnv()
    private val played = java.util.concurrent.CopyOnWriteArrayList<UiSound>()
    private val vm = env.vm { BooksViewModel(env.books, env.dayState, env.clock) { played += it } }

    @After fun tearDown() = env.close()

    @Test fun addAndAdvancePages() {
        assertThat(vm.add("Fotimaning bolasi", "176")).isTrue()
        val book = vm.ui.await { it.reading.isNotEmpty() }.reading.single()
        vm.advance(book, 10)
        vm.advance(book.copy(currentPage = 10), 5)
        assertThat(vm.ui.await { it.reading.singleOrNull()?.currentPage == 15 }.reading.single().percent).isEqualTo(8)
    }

    @Test fun addingDeletingAndABadPageCountEachPlayTheirSound() {
        assertThat(vm.add("Book", "0")).isFalse()
        assertThat(vm.add("Book", "120")).isTrue()
        vm.delete(vm.ui.await { it.reading.isNotEmpty() }.reading.single())
        assertThat(played).containsExactly(UiSound.ERROR, UiSound.ADD, UiSound.REMOVE).inOrder()
    }

    @Test fun addKeepsAuthorIconAndColour() {
        assertThat(vm.add(NewBook("Riyad as-Salihin", "  Imam an-Nawawi ", "600", "material:stories", "brown"))).isTrue()
        val book = vm.ui.await { it.reading.isNotEmpty() }.reading.single()
        assertThat(book.description).isEqualTo("Imam an-Nawawi")
        assertThat(book.iconKey).isEqualTo("material:stories")
        assertThat(book.colorKey).isEqualTo("brown")
    }

    @Test fun blankAuthorIsStoredAsNone() {
        vm.add(NewBook("Book", " ", "100"))
        val book = vm.ui.await { it.reading.isNotEmpty() }.reading.single()
        assertThat(book.description).isNull()
        assertThat(book.iconKey).isNull()
    }

    @Test fun invalidInputIsRejected() {
        assertThat(vm.add("", "100")).isFalse()
        assertThat(vm.add("Book", "0")).isFalse()
        assertThat(vm.add("Book", "abc")).isFalse()
    }

    @Test fun finishingMovesToFinishedAndDeleteCanBeUndone() {
        vm.add("Atomic Habits", "320")
        val book = vm.ui.await { it.reading.isNotEmpty() }.reading.single()
        vm.setPage(book, 320)
        val finished = vm.ui.await { it.finished.isNotEmpty() }.finished.single()
        vm.delete(finished)
        vm.ui.await { it.finished.isEmpty() && it.reading.isEmpty() }
        vm.undoDelete()
        assertThat(vm.ui.await { it.finished.isNotEmpty() }.finished.single().title).isEqualTo("Atomic Habits")
    }
}
