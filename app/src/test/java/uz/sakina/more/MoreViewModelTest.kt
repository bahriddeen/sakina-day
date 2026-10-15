package uz.sakina.more

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.R
import uz.sakina.focus.FocusEngine
import uz.sakina.focus.FocusMiniApp
import uz.sakina.qazo.QazoMiniApp
import uz.sakina.qazo.QazoPrayer
import uz.sakina.testing.TestEnv
import uz.sakina.testing.await

@RunWith(AndroidJUnit4::class)
class MoreViewModelTest {
    private val env = TestEnv()
    private val qazo = QazoMiniApp(env.qazo, env.dayState)
    private val focus = FocusMiniApp(env.focus, env.dayState)
    private val vm = env.vm { MoreViewModel(setOf(SettingsMiniApp(), focus, qazo)) }

    @After fun tearDown() = env.close()

    @Test fun miniAppsComeFirstInOrderAndSettingsLast() {
        assertThat(vm.cards.value.map { it.app.id }).containsExactly("qazo", "focus", "settings").inOrder()
    }

    @Test fun cardsShowLiveStatus() = runBlocking {
        val notStarted = vm.cards.await { cards -> cards.first().status != null }
        assertThat(notStarted.first().status!!.text).isEqualTo(R.string.qazo_status_not_started)

        env.qazo.startManual()
        env.qazo.setRemaining(QazoPrayer.FAJR, 3)
        env.qazo.madeUp(QazoPrayer.FAJR, env.now)
        // Wait for the final state: "2 left" can show before the "1 of 5 today" count catches up.
        val q = vm.cards.await { it.first().status?.args == listOf("2", 1, 5) }.first().status!!
        assertThat(q.args).containsExactly("2", 1, 5).inOrder() // 2 left, 1 of 5 today
        assertThat(q.progress).isWithin(0.001f).of(1f / 5) // today against the goal, like Pomodoro

        env.focus.update { t, s -> FocusEngine.start(t, s, env.now) }
        env.focus.update { t, s -> FocusEngine.finish(t, s, env.now.plus(Duration.ofMinutes(25))) }
        val f = vm.cards.await { cards -> cards[1].status?.args == listOf(1, 8, 25) }[1].status!!
        assertThat(f.args).containsExactly(1, 8, 25).inOrder()
        assertThat(f.progress).isWithin(0.001f).of(1f / 8)
    }

    @Test fun settingsHasNoStatus() {
        assertThat(vm.cards.value.last().status).isNull()
    }
}
