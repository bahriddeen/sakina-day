package so.mindful.focus

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import org.junit.Test

class FocusEngineTest {
    private val t0 = Instant.parse("2026-10-13T08:00:00Z")
    private val settings = FocusSettings()
    private fun at(min: Long, sec: Long = 0) = t0.plus(Duration.ofMinutes(min)).plusSeconds(sec)

    @Test fun defaultsMatchTheClassicTechnique() {
        assertThat(settings.focusMin).isEqualTo(25)
        assertThat(settings.shortBreakMin).isEqualTo(5)
        assertThat(settings.longBreakMin).isEqualTo(15)
        assertThat(settings.roundsUntilLongBreak).isEqualTo(4)
        assertThat(settings.dailyGoal).isEqualTo(8)
    }

    @Test fun startRunsUntilTheDurationFromNow() {
        val r = FocusEngine.start(FocusTimer.Idle(FocusMode.FOCUS, 0), settings, t0, label = "Thesis").timer as FocusTimer.Running
        assertThat(r.endsAt).isEqualTo(at(25))
        assertThat(r.startedAt).isEqualTo(t0)
        assertThat(r.label).isEqualTo("Thesis")
        assertThat(r.remainingAt(at(10))).isEqualTo(Duration.ofMinutes(15))
    }

    @Test fun pauseKeepsTheRemainingTimeAndResumeContinuesFromIt() {
        val running = FocusEngine.start(FocusTimer.Idle(FocusMode.FOCUS, 0), settings, t0).timer
        val paused = FocusEngine.pause(running, at(10)).timer as FocusTimer.Paused
        assertThat(paused.remainingMs).isEqualTo(Duration.ofMinutes(15).toMillis())
        // An hour later the remaining time is unchanged; resuming moves the deadline.
        val resumed = FocusEngine.resume(paused, at(70)).timer as FocusTimer.Running
        assertThat(resumed.endsAt).isEqualTo(at(85))
        assertThat(resumed.startedAt).isEqualTo(t0)
    }

    @Test fun finishingAFocusRecordsItAndOffersAShortBreak() {
        val running = FocusEngine.start(FocusTimer.Idle(FocusMode.FOCUS, 0), settings, t0, "Read").timer
        val t = FocusEngine.finish(running, settings, at(25))
        assertThat(t.timer).isEqualTo(FocusTimer.Idle(FocusMode.SHORT_BREAK, 1))
        assertThat(t.ended).isTrue()
        val s = t.record!!
        assertThat(s.completed).isTrue()
        assertThat(s.mode).isEqualTo(FocusMode.FOCUS)
        assertThat(s.focusedMs).isEqualTo(Duration.ofMinutes(25).toMillis())
        assertThat(s.endedAt).isEqualTo(at(25))
        assertThat(s.label).isEqualTo("Read")
    }

    @Test fun theFourthFocusLeadsToALongBreakThenTheCycleRestarts() {
        val fourth = FocusTimer.Running(FocusMode.FOCUS, 3, t0, at(25), Duration.ofMinutes(25).toMillis(), null)
        val afterFocus = FocusEngine.finish(fourth, settings, at(25)).timer
        assertThat(afterFocus).isEqualTo(FocusTimer.Idle(FocusMode.LONG_BREAK, 4))
        val longBreak = FocusEngine.start(afterFocus, settings, at(26)).timer
        assertThat(FocusEngine.finish(longBreak, settings, at(41)).timer).isEqualTo(FocusTimer.Idle(FocusMode.FOCUS, 0))
    }

    @Test fun aShortBreakLeadsBackToFocusKeepingTheRound() {
        val br = FocusTimer.Running(FocusMode.SHORT_BREAK, 2, t0, at(5), Duration.ofMinutes(5).toMillis(), null)
        assertThat(FocusEngine.finish(br, settings, at(5)).timer).isEqualTo(FocusTimer.Idle(FocusMode.FOCUS, 2))
    }

    @Test fun autoStartBeginsTheNextPhaseRightAway() {
        val auto = settings.copy(autoStartBreaks = true)
        val running = FocusEngine.start(FocusTimer.Idle(FocusMode.FOCUS, 0), auto, t0).timer
        val next = FocusEngine.finish(running, auto, at(25)).timer as FocusTimer.Running
        assertThat(next.mode).isEqualTo(FocusMode.SHORT_BREAK)
        assertThat(next.endsAt).isEqualTo(at(30))
        // Breaks don't auto-start focus unless that is on too.
        assertThat(FocusEngine.finish(next, auto, at(30)).timer).isEqualTo(FocusTimer.Idle(FocusMode.FOCUS, 1))
    }

    @Test fun aLateFinishIsRecordedAtTheDeadlineAndTheNextPhaseStartsNow() {
        // The phone was asleep; the alarm is handled 40 minutes after the deadline.
        val auto = settings.copy(autoStartBreaks = true)
        val running = FocusEngine.start(FocusTimer.Idle(FocusMode.FOCUS, 0), auto, t0).timer
        val t = FocusEngine.reconcile(running, auto, at(65))
        assertThat(t.record!!.endedAt).isEqualTo(at(25))
        assertThat((t.timer as FocusTimer.Running).endsAt).isEqualTo(at(70))
    }

    @Test fun reconcileLeavesARunningTimerBeforeItsDeadlineAlone() {
        val running = FocusEngine.start(FocusTimer.Idle(FocusMode.FOCUS, 0), settings, t0).timer
        val t = FocusEngine.reconcile(running, settings, at(10))
        assertThat(t.timer).isEqualTo(running)
        assertThat(t.record).isNull()
    }

    @Test fun pausingAfterTheDeadlineFinishesInstead() {
        val running = FocusEngine.start(FocusTimer.Idle(FocusMode.FOCUS, 0), settings, t0).timer
        val t = FocusEngine.pause(running, at(26))
        assertThat(t.record!!.completed).isTrue()
        assertThat(t.timer).isEqualTo(FocusTimer.Idle(FocusMode.SHORT_BREAK, 1))
    }

    @Test fun resetStopsWithoutCreditAndRecordsTheTimeSpent() {
        val running = FocusEngine.start(FocusTimer.Idle(FocusMode.FOCUS, 1), settings, t0).timer
        val t = FocusEngine.reset(running, at(12))
        assertThat(t.timer).isEqualTo(FocusTimer.Idle(FocusMode.FOCUS, 1))
        assertThat(t.record!!.completed).isFalse()
        assertThat(t.record!!.focusedMs).isEqualTo(Duration.ofMinutes(12).toMillis())
        assertThat(t.ended).isFalse()
    }

    @Test fun aResetWithinTheFirstMinuteLeavesNoRecord() {
        val running = FocusEngine.start(FocusTimer.Idle(FocusMode.FOCUS, 0), settings, t0).timer
        assertThat(FocusEngine.reset(running, at(0, 40)).record).isNull()
    }

    @Test fun skipMovesToTheNextPhaseWithoutCountingItDone() {
        val running = FocusEngine.start(FocusTimer.Idle(FocusMode.FOCUS, 0), settings, t0).timer
        val t = FocusEngine.skip(running, settings, at(3))
        assertThat(t.timer).isEqualTo(FocusTimer.Idle(FocusMode.SHORT_BREAK, 1))
        assertThat(t.record!!.completed).isFalse()
        // Skipping from idle (e.g. not wanting a break) works too.
        assertThat(FocusEngine.skip(t.timer, settings, at(4)).timer).isEqualTo(FocusTimer.Idle(FocusMode.FOCUS, 1))
    }

    @Test fun choosingAModeOnlyWorksWhileIdle() {
        val idle = FocusTimer.Idle(FocusMode.FOCUS, 2)
        assertThat(FocusEngine.select(idle, FocusMode.LONG_BREAK)).isEqualTo(FocusTimer.Idle(FocusMode.LONG_BREAK, 2))
        val running = FocusEngine.start(idle, settings, t0).timer
        assertThat(FocusEngine.select(running, FocusMode.SHORT_BREAK)).isEqualTo(running)
    }

    @Test fun invalidActionsChangeNothing() {
        val idle = FocusTimer.Idle(FocusMode.FOCUS, 0)
        assertThat(FocusEngine.pause(idle, t0).timer).isEqualTo(idle)
        assertThat(FocusEngine.resume(idle, t0).timer).isEqualTo(idle)
        assertThat(FocusEngine.reset(idle, t0).timer).isEqualTo(idle)
        val running = FocusEngine.start(idle, settings, t0).timer
        assertThat(FocusEngine.start(running, settings, at(1)).timer).isEqualTo(running)
    }

    @Test fun settingsAreClampedToSensibleRanges() {
        val s = FocusSettings(focusMin = 0, shortBreakMin = 500, longBreakMin = -3, roundsUntilLongBreak = 0, dailyGoal = 99).sanitized()
        assertThat(s.focusMin).isEqualTo(1)
        assertThat(s.shortBreakMin).isEqualTo(FocusSettings.MAX_MINUTES)
        assertThat(s.longBreakMin).isEqualTo(1)
        assertThat(s.roundsUntilLongBreak).isEqualTo(1)
        assertThat(s.dailyGoal).isEqualTo(FocusSettings.MAX_GOAL)
    }

    @Test fun labelsBelongToFocusSessionsOnly() {
        val br = FocusEngine.start(FocusTimer.Idle(FocusMode.SHORT_BREAK, 1), settings, t0, label = "Thesis").timer as FocusTimer.Running
        assertThat(br.label).isNull()
    }
}
