package so.mindful.focus

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.focus.data.FocusRepository
import so.mindful.testing.TestEnv

@RunWith(AndroidJUnit4::class)
class FocusRepositoryTest {
    private val env = TestEnv()
    private val repo = env.focus

    @After fun tearDown() = env.close()

    @Test fun startsIdleOnFocusWithDefaultSettings() = runBlocking {
        assertThat(repo.timer.first()).isEqualTo(FocusTimer.Idle(FocusMode.FOCUS, 0))
        assertThat(repo.settings.first()).isEqualTo(FocusSettings())
    }

    @Test fun aRunningTimerSurvivesARestart() = runBlocking {
        repo.update { t, s -> FocusEngine.start(t, s, env.now, "Thesis") }
        // A fresh repository on the same database, as after the process was killed.
        val again = FocusRepository(env.db)
        val t = again.timer.first() as FocusTimer.Running
        assertThat(t.endsAt).isEqualTo(env.now.plus(Duration.ofMinutes(25)))
        assertThat(t.label).isEqualTo("Thesis")
    }

    @Test fun pausedTimersKeepTheirRemainingTime() = runBlocking {
        repo.update { t, s -> FocusEngine.start(t, s, env.now) }
        repo.update { t, _ -> FocusEngine.pause(t, env.now.plus(Duration.ofMinutes(10))) }
        val p = FocusRepository(env.db).timer.first() as FocusTimer.Paused
        assertThat(p.remainingMs).isEqualTo(Duration.ofMinutes(15).toMillis())
    }

    @Test fun finishedSessionsAreStoredWithTheirLabel() = runBlocking {
        repo.update { t, s -> FocusEngine.start(t, s, env.now, "Read") }
        val tr = repo.update { t, s -> FocusEngine.finish(t, s, env.now.plus(Duration.ofMinutes(25))) }
        assertThat(tr.ended).isTrue()
        val sessions = repo.sessionsSince(env.now.minusSeconds(60)).first()
        assertThat(sessions.single().completed).isTrue()
        assertThat(sessions.single().label).isEqualTo("Read")
        assertThat(repo.recentLabels.first()).containsExactly("Read")
        assertThat(repo.timer.first()).isEqualTo(FocusTimer.Idle(FocusMode.SHORT_BREAK, 1))
    }

    @Test fun settingsAreSavedClamped() = runBlocking {
        repo.saveSettings(FocusSettings(focusMin = 50, shortBreakMin = 0, autoStartBreaks = true))
        val s = repo.settings.first()
        assertThat(s.focusMin).isEqualTo(50)
        assertThat(s.shortBreakMin).isEqualTo(1)
        assertThat(s.autoStartBreaks).isTrue()
    }
}
