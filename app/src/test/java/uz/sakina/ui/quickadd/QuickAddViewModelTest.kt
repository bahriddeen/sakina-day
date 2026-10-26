package uz.sakina.ui.quickadd

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.CategoryClassifier
import uz.sakina.planner.RecurrenceRule
import uz.sakina.planner.parse.TokenKind
import uz.sakina.prayer.Prayer
import uz.sakina.sound.UiSound
import uz.sakina.testing.TestEnv
import uz.sakina.testing.await

@RunWith(AndroidJUnit4::class)
class QuickAddViewModelTest {
    private val env = TestEnv()
    private val played = java.util.concurrent.CopyOnWriteArrayList<UiSound>()
    private val vm = env.vm { QuickAddViewModel(env.planner, env.dayState, CategoryClassifier.load(), env.clock) { played += it } }

    @After fun tearDown() = env.close()

    @Test fun typingProducesTokensDraftAndPreview() {
        vm.open(prayer = null, date = null)
        vm.onTextChange("Gym every Tue Thu Sat after Isha 90 min #physical")
        val s = vm.state.await { it.draft?.title == "Gym" }
        assertThat(s.parse.tokens.map { it.kind }).containsExactly(
            TokenKind.REPEAT, TokenKind.PRAYER, TokenKind.DURATION, TokenKind.CATEGORY,
        ).inOrder()
        assertThat(s.draft!!.rule).isEqualTo(RecurrenceRule.Weekly(setOf(2, 4, 6)))
        assertThat(s.preview!!.date).isEqualTo(LocalDate.of(2026, 10, 13)) // Tuesday = today's key
        assertThat(s.canLog).isTrue()
    }

    @Test fun tappingATokenTurnsItBackIntoText() {
        vm.open(prayer = null, date = null)
        vm.onTextChange("Read Hadith of Monday")
        val dateToken = vm.state.await { s -> s.parse.tokens.any { it.kind == TokenKind.DATE } }.parse.tokens.single()
        vm.toggleToken(dateToken)
        assertThat(vm.state.await { it.draft?.title == "Read Hadith of Monday" }.parse.date).isNull()
    }

    @Test fun presetPrayerAnchorsUntypedTasks() {
        vm.open(prayer = Prayer.MAGHRIB, date = null)
        vm.onTextChange("Quran")
        assertThat(vm.state.await { it.draft != null }.draft!!.anchor).isEqualTo(Anchor.AfterPrayer(Prayer.MAGHRIB))
    }

    @Test fun nothingToAddSoundsAnErrorAndATaskSoundsAdded() = runBlocking {
        vm.open(prayer = null, date = null)
        vm.onTextChange("after isha 20 min")
        assertThat(vm.log()).isFalse()
        vm.onTextChange("Quran after isha 20 min")
        assertThat(vm.log()).isTrue()
        assertThat(played).containsExactly(UiSound.ERROR, UiSound.ADD).inOrder()
    }

    @Test fun blankTitleCannotBeLogged() {
        vm.open(prayer = null, date = null)
        vm.onTextChange("after isha 20 min")
        assertThat(vm.state.await { it.parse.tokens.size == 2 }.canLog).isFalse()
    }

    @Test fun logSavesTheActivityAndReusesLastDuration() = runBlocking {
        vm.open(prayer = null, date = null)
        vm.onTextChange("Gym 75 min after isha")
        vm.state.await { it.canLog }
        assertThat(vm.log()).isTrue()
        val saved = env.planner.observeActivities().first().single()
        assertThat(saved.title).isEqualTo("Gym")
        assertThat(saved.category).isEqualTo(Category.PHYSICAL)
        assertThat(saved.rule).isEqualTo(RecurrenceRule.Once(LocalDate.of(2026, 10, 13)))

        vm.open(prayer = null, date = null)
        vm.onTextChange("gym")
        assertThat(vm.state.await { it.draft?.durationMin == 75 }.draft!!.durationMin).isEqualTo(75)
    }
}
