package uz.sakina.widget

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import org.junit.Test
import uz.sakina.focus.FinishedSession
import uz.sakina.focus.FocusEngine
import uz.sakina.focus.FocusMode
import uz.sakina.focus.FocusSettings
import uz.sakina.focus.FocusTimer

class FocusWidgetModelTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private val now = Instant.parse("2026-10-13T12:00:00Z")
    private val settings = FocusSettings()
    private val min = 60_000L

    private fun session(mode: FocusMode, focusedMin: Long, completed: Boolean) =
        FinishedSession(mode, now.minusSeconds(3600), now.minusSeconds(1800), 25 * min, focusedMin * min, completed, null)

    private fun build(timer: FocusTimer, today: List<FinishedSession> = emptyList()) = FocusWidgetModel.build(timer, settings, today, now, zone)

    @Test fun idleShowsTheFullSessionAhead() {
        val d = build(FocusTimer.Idle(FocusMode.FOCUS, 0))
        assertThat(d.status).isEqualTo(FocusStatus.IDLE)
        assertThat(d.remainingMs).isEqualTo(25 * min)
        assertThat(d.left).isEqualTo(1f)
        assertThat(d.endsAt).isNull()
        assertThat(d.round).isEqualTo(1)
        assertThat(d.filledRounds).isEqualTo(0)
    }

    @Test fun runningCountsDownToItsDeadline() {
        val running = FocusEngine.start(FocusTimer.Idle(FocusMode.FOCUS, 2), settings, now.minus(Duration.ofMinutes(5)), "Arabic").timer
        val d = build(running)
        assertThat(d.status).isEqualTo(FocusStatus.RUNNING)
        assertThat(d.remainingMs).isEqualTo(20 * min)
        assertThat(d.left).isWithin(0.001f).of(0.8f)
        assertThat(d.endsAt).isEqualTo(now.plus(Duration.ofMinutes(20)))
        assertThat(d.label).isEqualTo("Arabic")
        assertThat(d.round).isEqualTo(3)
        assertThat(d.filledRounds).isEqualTo(3)
    }

    @Test fun pausedKeepsWhatWasLeft() {
        val d = build(FocusTimer.Paused(FocusMode.FOCUS, 0, now, 7 * min, 25 * min, null))
        assertThat(d.status).isEqualTo(FocusStatus.PAUSED)
        assertThat(d.remainingMs).isEqualTo(7 * min)
        assertThat(d.endsAt).isNull()
    }

    @Test fun aBreakPointsAtTheFocusRoundAfterIt() {
        assertThat(build(FocusTimer.Idle(FocusMode.SHORT_BREAK, 3)).round).isEqualTo(4)
        val long = build(FocusTimer.Idle(FocusMode.LONG_BREAK, 4))
        assertThat(long.round).isEqualTo(1)
        assertThat(long.filledRounds).isEqualTo(4)
        assertThat(long.isBreak).isTrue()
    }

    @Test fun todayCountsFinishedFocusAndAllTimeFocused() {
        val today = listOf(
            session(FocusMode.FOCUS, 25, completed = true),
            session(FocusMode.FOCUS, 25, completed = true),
            session(FocusMode.FOCUS, 10, completed = false),
            session(FocusMode.SHORT_BREAK, 5, completed = true),
        )
        val d = build(FocusTimer.Idle(FocusMode.FOCUS, 2), today)
        assertThat(d.doneToday).isEqualTo(2)
        assertThat(d.goal).isEqualTo(8)
        assertThat(d.focusedTodayMs).isEqualTo(60 * min)
    }
}
