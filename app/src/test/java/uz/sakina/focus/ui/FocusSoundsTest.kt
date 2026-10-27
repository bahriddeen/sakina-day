package uz.sakina.focus.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.focus.FocusTimer
import uz.sakina.focus.platform.FocusController
import uz.sakina.sound.UiSound
import uz.sakina.testing.TestEnv

/** Pomodoro sounds: Start and Resume play the start sound, Reset and Skip of a running session the end sound. */
@RunWith(AndroidJUnit4::class)
class FocusSoundsTest {
    private val env = TestEnv()
    private val played = CopyOnWriteArrayList<UiSound>()
    private val vm = env.vm {
        val controller = FocusController(ApplicationProvider.getApplicationContext<Application>(), env.focus, env.clock, env.dayState, env.settings)
        FocusViewModel(env.focus, controller, env.dayState, env.clock) { played += it }
    }

    @After fun tearDown() = env.close()

    @Test fun startAndEndingASessionByHandEachHaveTheirSound() = runBlocking {
        vm.primary().join() // start
        assertThat(env.focus.currentTimer()).isInstanceOf(FocusTimer.Running::class.java)
        vm.reset().join() // end by hand
        vm.reset().join() // nothing running: silent
        assertThat(played).containsExactly(UiSound.SESSION_START, UiSound.SESSION_END).inOrder()
        Unit
    }
}
