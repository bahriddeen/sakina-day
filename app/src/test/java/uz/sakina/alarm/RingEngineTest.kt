package uz.sakina.alarm

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import org.junit.Test
import uz.sakina.alarm.RingPhase.CHECKING
import uz.sakina.alarm.RingPhase.PAUSED
import uz.sakina.alarm.RingPhase.QUEUED
import uz.sakina.alarm.RingPhase.RINGING
import uz.sakina.alarm.RingPhase.SNOOZED
import uz.sakina.alarm.RingPhase.WAITING

/** The rules of ringing from the design, one test each. */
class RingEngineTest {
    private val t0: Instant = Instant.parse("2026-10-14T00:00:00Z")
    private fun min(m: Long): Instant = t0.plus(Duration.ofMinutes(m))
    private fun sec(s: Long): Instant = t0.plusSeconds(s)

    private val shake = AlarmTask.Shake(30)
    private val code = AlarmTask.Code(listOf(1))
    private val ordinary = Alarm(id = 1, time = AlarmTime.Fixed(300))
    private val hard = Alarm(id = 2, time = AlarmTime.Fixed(300), hard = true, tasks = listOf(shake, code))
    private val codes = mapOf(1L to "4780000000017")

    private fun ring(a: Alarm, at: Instant = t0, state: RingState = RingState()) = RingEngine.fire(state, a, codes, at, at)
    private fun RingState.of(alarmId: Long) = sessions.single { it.alarm.id == alarmId }
    private fun RingState.only() = sessions.single()
    /** Time passes with the service running, which says so every half minute. */
    private fun RingState.tick(now: Instant) = RingEngine.tick(RingEngine.alive(this, now), now)

    // --- Ordinary ---------------------------------------------------------------------------------------------

    @Test fun firingRings() {
        val s = ring(ordinary).only()
        assertThat(s.phase).isEqualTo(RINGING)
        assertThat(s.at).isEqualTo(t0)
        assertThat(s.until).isEqualTo(min(15))
        assertThat(ring(ordinary).front).isEqualTo(s)
    }

    @Test fun stoppingAnOrdinaryAlarmEndsIt() {
        assertThat(RingEngine.stop(ring(ordinary), 1, min(1)).sessions).isEmpty()
    }

    @Test fun snoozingRingsAgainAfterItsLength() {
        val s = RingEngine.snooze(ring(ordinary), 1, min(1))
        assertThat(s.only().phase).isEqualTo(SNOOZED)
        assertThat(s.only().until).isEqualTo(min(10))
        assertThat(s.front).isNull()
        assertThat(s.nextWake).isEqualTo(min(10))
        assertThat(s.tick(min(9)).state.only().phase).isEqualTo(SNOOZED)
        assertThat(s.tick(min(10)).state.only().phase).isEqualTo(RINGING)
    }

    @Test fun anOrdinaryAlarmCanBeSnoozedAnyNumberOfTimes() {
        var s = ring(ordinary)
        repeat(20) { i ->
            s = RingEngine.snooze(s, 1, min(i * 10L))
            assertThat(s.only().phase).isEqualTo(SNOOZED)
            s = s.tick(min(i * 10L + 9)).state
            assertThat(s.only().phase).isEqualTo(RINGING)
        }
    }

    /** Each snooze is someone answering, so the hour of ringing starts over. */
    @Test fun snoozingByHandStartsAnOrdinaryAlarmsHourOver() {
        var s = ring(ordinary)
        var now = t0
        repeat(10) {
            val answered = now.plus(Duration.ofMinutes(14))
            s = RingEngine.snooze(s.tick(answered).state, 1, answered)
            assertThat(s.only().phase).isEqualTo(SNOOZED)
            assertThat(s.only().since).isEqualTo(answered)
            now = s.only().until!!
            s = s.tick(now).state
            assertThat(s.only().phase).isEqualTo(RINGING)
        }
    }

    @Test fun withSnoozeOffItCannotBeSnoozed() {
        val s = ring(ordinary.copy(snooze = false))
        assertThat(RingEngine.canSnooze(s.only())).isFalse()
        assertThat(RingEngine.snooze(s, 1, min(1))).isEqualTo(s)
    }

    @Test fun leftAloneForFifteenMinutesItSnoozes() {
        val o = ring(ordinary).tick(min(15))
        assertThat(o.missed).isEmpty()
        assertThat(o.state.only().phase).isEqualTo(SNOOZED)
        assertThat(o.state.only().until).isEqualTo(min(24))
    }

    @Test fun leftAloneWithSnoozeOffItIsMissed() {
        val o = ring(ordinary.copy(snooze = false)).tick(min(15))
        assertThat(o.state.sessions).isEmpty()
        assertThat(o.missed.map { it.alarm.id }).containsExactly(1L)
    }

    /** An ordinary alarm nobody answers must not ring and snooze for days. */
    @Test fun anOrdinaryAlarmNobodyAnswersEndsAsMissedAfterAnHourOfRinging() {
        var s = ring(ordinary)
        var now = t0
        val missed = mutableListOf<RingSession>()
        repeat(200) {
            now = s.nextWake ?: return@repeat
            val o = s.tick(now)
            s = o.state
            missed += o.missed
        }
        assertThat(s.sessions).isEmpty()
        assertThat(missed).hasSize(1)
        assertThat(Duration.between(t0, now)).isLessThan(Duration.ofHours(2))
    }

    // --- Hard -------------------------------------------------------------------------------------------------

    @Test fun aHardAlarmCannotBeStoppedWithTasksLeft() {
        val s = ring(hard)
        assertThat(RingEngine.stop(s, 2, min(1))).isEqualTo(s)
        val one = RingEngine.finishTask(s, 2, min(1))
        assertThat(one.only().pending).containsExactly(code)
        assertThat(RingEngine.stop(one, 2, min(1))).isEqualTo(one)
    }

    @Test fun finishingTheLastTaskWaitsToAsk() {
        val s = RingEngine.finishTask(RingEngine.finishTask(ring(hard), 2, min(1)), 2, min(2)).only()
        assertThat(s.phase).isEqualTo(WAITING)
        assertThat(s.until).isEqualTo(min(7))
    }

    @Test fun withTheCheckOffFinishingEndsIt() {
        val s = ring(hard.copy(checkMin = 0))
        assertThat(RingEngine.finishTask(RingEngine.finishTask(s, 2, min(1)), 2, min(2)).sessions).isEmpty()
    }

    @Test fun aHardAlarmWithoutTasksIsOrdinary() {
        assertThat(RingEngine.stop(ring(hard.copy(tasks = emptyList())), 2, min(1)).sessions).isEmpty()
    }

    @Test fun snoozeIsLimitedOnAHardAlarm() {
        val s = RingEngine.snooze(ring(hard), 2, min(1)).tick(min(10)).state
        assertThat(s.only().phase).isEqualTo(RINGING)
        assertThat(RingEngine.canSnooze(s.only())).isFalse()
        assertThat(RingEngine.snooze(s, 2, min(11))).isEqualTo(s)
        val three = ring(hard.copy(snoozeLimit = 3)).only()
        assertThat(RingEngine.snoozesLeft(three)).isEqualTo(3)
        assertThat(RingEngine.snoozesLeft(ring(ordinary).only())).isNull()
    }

    @Test fun finishedTasksStayFinishedThroughSnooze() {
        val s = RingEngine.snooze(RingEngine.finishTask(ring(hard), 2, min(1)), 2, min(2)).tick(min(11)).state
        assertThat(s.only().pending).containsExactly(code)
    }

    @Test fun ringsTwentyMinutesPausesFiveAndRingsAgain() {
        var o = ring(hard).tick(min(20))
        assertThat(o.state.only().phase).isEqualTo(PAUSED)
        assertThat(o.state.only().until).isEqualTo(min(25))
        o = o.state.tick(min(25))
        assertThat(o.state.only().phase).isEqualTo(RINGING)
    }

    @Test fun afterSixtyMinutesOfRingingItIsMissed() {
        var s = ring(hard)
        val missed = mutableListOf<RingSession>()
        var now = t0
        while (s.sessions.isNotEmpty()) {
            now = s.nextWake!!
            val o = s.tick(now)
            s = o.state
            missed += o.missed
        }
        assertThat(missed).hasSize(1)
        assertThat(now).isEqualTo(min(70)) // 20 + 5 + 20 + 5 + 20
    }

    @Test fun snoozingDoesNotCountAsRinging() {
        val s = RingEngine.snooze(ring(hard), 2, min(10)).tick(min(19)).state
        assertThat(s.only().rungMs).isEqualTo(Duration.ofMinutes(10).toMillis())
    }

    /** Ten minutes before a snooze leave fifty: 20, 20 and then only 10. */
    @Test fun theLastRingIsOnlyAsLongAsTheHourLeaves() {
        var s = RingEngine.snooze(ring(hard), 2, min(10))
        var rung = Duration.ofMinutes(10)
        var missed = 0
        while (s.sessions.isNotEmpty()) {
            val before = s.only()
            val now = s.nextWake!!
            if (before.phase == RINGING) rung += Duration.between(before.since, now)
            val o = s.tick(now)
            s = o.state
            missed += o.missed.size
        }
        assertThat(rung).isEqualTo(Duration.ofMinutes(60))
        assertThat(missed).isEqualTo(1)
    }

    // --- Are you up? ------------------------------------------------------------------------------------------

    private fun waiting(a: Alarm = hard) = RingEngine.finishTask(RingEngine.finishTask(ring(a), 2, min(1)), 2, min(2))

    @Test fun itAsksAfterTheWaitForAHundredSeconds() {
        val s = waiting().tick(min(7)).state
        assertThat(s.only().phase).isEqualTo(CHECKING)
        assertThat(s.only().until).isEqualTo(min(7).plusSeconds(100))
        assertThat(s.front).isEqualTo(s.only())
    }

    @Test fun answeringEndsIt() {
        assertThat(RingEngine.confirmUp(waiting().tick(min(7)).state, 2, min(8)).sessions).isEmpty()
    }

    @Test fun itCannotBeAnsweredBeforeItAsks() {
        val s = waiting()
        assertThat(RingEngine.confirmUp(s, 2, min(3))).isEqualTo(s)
    }

    @Test fun noAnswerRingsAgainWithEveryTask() {
        val s = waiting().tick(min(7)).state.tick(min(7).plusSeconds(100)).state
        assertThat(s.only().phase).isEqualTo(RINGING)
        assertThat(s.only().pending).containsExactly(shake, code).inOrder()
        assertThat(s.only().taskOpenedAt).isNull()
    }

    @Test fun snoozesUsedAreNotGivenBackByTheCheck() {
        var s = RingEngine.snooze(ring(hard), 2, min(1)).tick(min(10)).state
        s = RingEngine.finishTask(RingEngine.finishTask(s, 2, min(11)), 2, min(12))
        s = s.tick(min(17)).state.tick(min(20)).state
        assertThat(s.only().phase).isEqualTo(RINGING)
        assertThat(RingEngine.canSnooze(s.only())).isFalse()
    }

    /** Doing the tasks and then ignoring the question again and again still ends within the hour of ringing. */
    @Test fun aDueCheckWaitsForAnotherAlarmThatIsRinging() {
        val s = RingEngine.fire(waiting(), ordinary, codes, min(6), min(6)).tick(min(8)).state
        assertThat(s.of(2).phase).isEqualTo(WAITING)
        assertThat(s.of(1).phase).isEqualTo(RINGING)
        val after = RingEngine.stop(s, 1, min(9))
        assertThat(after.of(2).phase).isEqualTo(CHECKING)
        assertThat(after.of(2).until).isEqualTo(min(9).plusSeconds(100))
    }

    /** Otherwise the due check would wake the phone over and over while the other one rings. */
    @Test fun aDueCheckBehindAnotherAlarmDoesNotWakeThePhone() {
        val s = RingEngine.fire(waiting(), ordinary, codes, min(6), min(6)).tick(min(8)).state
        assertThat(s.nextWake).isEqualTo(min(21))
    }

    /** "Are you up?" is on the screen when another alarm is due: it gets its hundred seconds first. */
    @Test fun anAlarmDueWhileItAsksWaitsForTheAnswer() {
        val asking = waiting().tick(min(7)).state
        val s = RingEngine.fire(asking, ordinary, codes, min(8), min(8))
        assertThat(s.of(1).phase).isEqualTo(QUEUED)
        assertThat(RingEngine.confirmUp(s, 2, min(8)).of(1).phase).isEqualTo(RINGING)
        val unanswered = s.tick(min(7).plusSeconds(100)).state
        assertThat(unanswered.of(2).phase).isEqualTo(RINGING)
        assertThat(unanswered.of(1).phase).isEqualTo(QUEUED)
    }

    // --- The way out ------------------------------------------------------------------------------------------

    @Test fun theWayOutOpensTwoMinutesAfterTheFirstTaskPage() {
        val s = RingEngine.openTask(ring(hard), 2, sec(30))
        assertThat(RingEngine.wayOutOpen(s.only(), sec(149))).isFalse()
        assertThat(RingEngine.wayOutOpen(s.only(), sec(150))).isTrue()
        assertThat(RingEngine.takeWayOut(s, 2, sec(149))).isEqualTo(s)
        assertThat(RingEngine.wayOutOpen(ring(hard).only(), min(10))).isFalse() // no page opened yet
    }

    @Test fun openingThePageAgainDoesNotRestartTheCount() {
        val s = RingEngine.openTask(RingEngine.openTask(ring(hard), 2, sec(30)), 2, sec(100))
        assertThat(s.only().taskOpenedAt).isEqualTo(sec(30))
    }

    @Test fun itReplacesEverythingLeftWithTheChosenNumberOfProblems() {
        val s = RingEngine.takeWayOut(RingEngine.openTask(ring(hard.copy(wayOut = 4)), 2, t0), 2, min(2))
        assertThat(s.only().pending).containsExactly(AlarmTask.Math(MathLevel.MEDIUM, 4))
        assertThat(RingEngine.finishTask(s, 2, min(3)).only().phase).isEqualTo(WAITING)
    }

    @Test fun itIsNotOfferedOnEasyOrMediumMathButIsOnHard() {
        fun open(task: AlarmTask) = RingEngine.wayOutOpen(RingEngine.openTask(ring(hard.copy(tasks = listOf(task))), 2, t0).only(), min(5))
        assertThat(open(AlarmTask.Math(MathLevel.EASY, 10))).isFalse()
        assertThat(open(AlarmTask.Math(MathLevel.MEDIUM, 10))).isFalse()
        assertThat(open(AlarmTask.Math(MathLevel.HARD, 1))).isTrue()
        assertThat(open(shake)).isTrue()
    }

    @Test fun aNewRingStartsTheCountAgain() {
        val opened = RingEngine.openTask(ring(hard), 2, t0)
        assertThat(RingEngine.snooze(opened, 2, min(1)).tick(min(10)).state.only().taskOpenedAt).isNull()
        assertThat(opened.tick(min(20)).state.tick(min(25)).state.only().taskOpenedAt).isNull()
    }

    @Test fun aTaskThatCannotRunBecomesTheSameMathAndTheRestStay() {
        val s = RingEngine.replaceTask(ring(hard), 2, shake, min(1))
        assertThat(s.only().pending).containsExactly(AlarmTask.Math(MathLevel.MEDIUM, 6), code).inOrder()
    }

    /** The camera fails as the last task is being finished: a late call must not replace the next one. */
    @Test fun replacingATaskThatIsNoLongerCurrentDoesNothing() {
        val s = RingEngine.finishTask(ring(hard), 2, min(1))
        assertThat(RingEngine.replaceTask(s, 2, shake, min(1))).isEqualTo(s)
    }

    // --- Two at once ------------------------------------------------------------------------------------------

    @Test fun aSecondAlarmWaitsAndRingsWhenTheFirstEnds() {
        val both = ring(hard.copy(id = 3), at = min(1), state = ring(ordinary))
        assertThat(both.of(1).phase).isEqualTo(RINGING)
        assertThat(both.of(3).phase).isEqualTo(QUEUED)
        val after = RingEngine.stop(both, 1, min(2))
        assertThat(after.only().phase).isEqualTo(RINGING)
        assertThat(after.only().until).isEqualTo(min(22)) // its own twenty minutes, from now
    }

    @Test fun itAlsoRingsWhenTheFirstIsSnoozed() {
        val both = ring(hard, at = min(1), state = ring(ordinary))
        val after = RingEngine.snooze(both, 1, min(2))
        assertThat(after.of(1).phase).isEqualTo(SNOOZED)
        assertThat(after.of(2).phase).isEqualTo(RINGING)
    }

    /** Review Focus 3: neither ends the other, whichever comes first. */
    @Test fun aHardAndAnOrdinaryAlarmAtTheSameMinuteBothRing() {
        val both = ring(ordinary, state = ring(hard.copy(checkMin = 0)))
        assertThat(both.of(2).phase).isEqualTo(RINGING)
        val next = RingEngine.finishTask(RingEngine.finishTask(both, 2, min(1)), 2, min(2))
        assertThat(next.only().alarm.id).isEqualTo(1)
        assertThat(next.only().phase).isEqualTo(RINGING)
        assertThat(RingEngine.stop(next, 1, min(3)).sessions).isEmpty()
    }

    @Test fun aSnoozeThatEndsWhileAnotherRingsWaitsItsTurn() {
        val s = ring(hard, at = min(5), state = RingEngine.snooze(ring(ordinary), 1, t0))
        val due = s.tick(min(9)).state
        assertThat(due.of(1).phase).isEqualTo(QUEUED)
        assertThat(due.of(2).phase).isEqualTo(RINGING)
    }

    /** The same alarm again (a daily alarm still snoozed or asking from before): the running one stays. */
    @Test fun theSameAlarmFiringAgainDoesNotAddASecond() {
        val s = RingEngine.snooze(ring(hard), 2, min(1))
        assertThat(ring(hard, at = min(2), state = s)).isEqualTo(s)
    }

    // --- Power-off, restart, clock ----------------------------------------------------------------------------

    @Test fun ringingCarriesOnAfterARestartWithinTheHour() {
        val s = RingEngine.alive(RingEngine.finishTask(ring(hard), 2, min(1)), min(5))
        val o = RingEngine.resume(s, min(64))
        assertThat(o.state.only().phase).isEqualTo(RINGING)
        assertThat(o.state.only().pending).containsExactly(code)
        assertThat(o.state.only().until).isEqualTo(min(84))
        assertThat(o.state.only().rungMs).isEqualTo(Duration.ofMinutes(5).toMillis())
        assertThat(o.missed).isEmpty()
    }

    @Test fun afterAnHourOffItIsMissed() {
        val o = RingEngine.resume(RingEngine.alive(ring(hard), min(5)), min(66))
        assertThat(o.state.sessions).isEmpty()
        assertThat(o.missed).hasSize(1)
    }

    @Test fun aSnoozeCarriesOnAfterARestart() {
        val s = RingEngine.snooze(ring(hard), 2, min(1)) // until min 10
        assertThat(RingEngine.resume(s, min(5)).state.only().phase).isEqualTo(SNOOZED)
        assertThat(RingEngine.resume(s, min(70)).state.only().phase).isEqualTo(RINGING)
        assertThat(RingEngine.resume(s, min(71)).missed).hasSize(1)
    }

    @Test fun aWaitAndACheckCarryOnAfterARestart() {
        assertThat(RingEngine.resume(waiting(), min(5)).state.only().phase).isEqualTo(WAITING)
        assertThat(RingEngine.resume(waiting(), min(30)).state.only().phase).isEqualTo(CHECKING)
        val checking = waiting().tick(min(7)).state
        val o = RingEngine.resume(checking, min(40)).state.only()
        assertThat(o.phase).isEqualTo(RINGING) // it wasn't answered
        assertThat(o.pending).containsExactly(shake, code).inOrder()
        assertThat(RingEngine.resume(waiting(), min(68)).missed).hasSize(1)
    }

    @Test fun onlyOneRingsAfterARestart() {
        val s = RingEngine.alive(ring(hard, at = min(1), state = ring(ordinary)), min(2))
        val o = RingEngine.resume(s, min(10)).state
        assertThat(o.sessions.count { it.phase == RINGING }).isEqualTo(1)
        assertThat(o.sessions.count { it.phase == QUEUED }).isEqualTo(1)
    }

    @Test fun movingTheClockBackCannotStretchASnooze() {
        val s = RingEngine.snooze(ring(hard), 2, min(1)) // until min 10
        val back = RingEngine.clockChanged(s, min(-120))
        assertThat(back.only().until).isEqualTo(min(-111))
        assertThat(RingEngine.clockChanged(s, min(5))).isEqualTo(s)
    }

    @Test fun movingTheClockBackCannotStretchARingOrAWait() {
        assertThat(RingEngine.clockChanged(ring(hard), min(-120)).only().until).isEqualTo(min(-100))
        assertThat(RingEngine.clockChanged(waiting(), min(-120)).only().until).isEqualTo(min(-115))
    }

    /** Moving it forward must not count the jump as ringing and end a hard alarm as missed. */
    @Test fun movingTheClockForwardDoesNotUseUpTheRinging() {
        val s = RingEngine.alive(ring(hard), min(1))
        val forward = RingEngine.clockChanged(s, min(300))
        assertThat(forward.only().phase).isEqualTo(RINGING)
        assertThat(forward.only().rungMs).isEqualTo(Duration.ofMinutes(1).toMillis())
        assertThat(forward.only().until).isEqualTo(min(320))
        assertThat(forward.tick(min(301)).state.only().phase).isEqualTo(RINGING)
    }

    /** The sound's loop looks twice a second and can see the jump before Android announces it. */
    @Test fun aJumpSeenBeforeItIsAnnouncedDoesNotEndAHardAlarm() {
        val s = RingEngine.alive(ring(hard), min(1))
        for (jump in listOf(min(21), min(120), min(-120))) {
            val o = RingEngine.tick(s, jump)
            assertThat(o.missed).isEmpty()
            assertThat(o.state.only().phase).isEqualTo(RINGING)
            assertThat(o.state.only().pending).containsExactly(shake, code).inOrder()
            assertThat(o.state.only().rungMs).isEqualTo(Duration.ofMinutes(1).toMillis())
            assertThat(o.state.only().until).isEqualTo(jump.plus(Duration.ofMinutes(20)))
        }
    }

    /** Nor is moving the clock a quick way to the way out, or a way to lose it. */
    @Test fun theWayOutsTwoMinutesGoOnAfterAJump() {
        val s = RingEngine.alive(RingEngine.openTask(ring(hard), 2, sec(30)), sec(60))
        for (jump in listOf(min(120), min(-120))) {
            val o = RingEngine.tick(s, jump).state.only()
            assertThat(RingEngine.wayOutOpen(o, jump.plusSeconds(89))).isFalse()
            assertThat(RingEngine.wayOutOpen(o, jump.plusSeconds(90))).isTrue()
        }
    }

    /** Announced afterwards, it isn't counted twice. */
    @Test fun aJumpThatIsThenAnnouncedChangesNothingMore() {
        val seen = RingEngine.tick(RingEngine.alive(ring(hard), min(1)), min(120)).state
        assertThat(RingEngine.clockChanged(seen, min(120))).isEqualTo(seen)
    }

    /** Both of two alarms that are waiting their turn are untouched by it. */
    @Test fun aJumpLeavesTheQueueAlone() {
        val both = RingEngine.alive(ring(hard, at = min(1), state = ring(ordinary)), min(2))
        val o = RingEngine.tick(both, min(120))
        assertThat(o.state.of(1).phase).isEqualTo(RINGING)
        assertThat(o.state.of(2).phase).isEqualTo(QUEUED)
        assertThat(o.missed).isEmpty()
    }

    @Test fun movingTheClockForwardKeepsAnHardAlarmsSnooze() {
        val s = RingEngine.snooze(ring(hard), 2, min(1))
        val o = RingEngine.clockChanged(s, min(300)).tick(min(300))
        assertThat(o.state.only().phase).isEqualTo(RINGING)
    }

    // --- Switching off, starting early, tests -----------------------------------------------------------------

    @Test fun switchingOffEndsAnOrdinaryAlarmAndNotAHardOne() {
        assertThat(RingEngine.endAlarm(ring(ordinary), 1, min(1)).sessions).isEmpty()
        assertThat(RingEngine.endAlarm(RingEngine.snooze(ring(ordinary), 1, min(1)), 1, min(2)).sessions).isEmpty()
        assertThat(RingEngine.endAlarm(ring(hard), 2, min(1))).isEqualTo(ring(hard))
    }

    @Test fun onlyAnActiveHardAlarmIsLocked() {
        assertThat(RingEngine.locked(ring(hard), 2)).isTrue()
        assertThat(RingEngine.locked(RingEngine.snooze(ring(hard), 2, min(1)), 2)).isTrue()
        assertThat(RingEngine.locked(waiting(), 2)).isTrue()
        assertThat(RingEngine.locked(ring(ordinary), 1)).isFalse()
        assertThat(RingEngine.locked(RingState(), 2)).isFalse()
        assertThat(RingEngine.locked(RingEngine.fire(RingState(), hard, codes, t0, t0, test = true), 2)).isFalse()
    }

    @Test fun aSnoozedHardAlarmCanBeStartedEarly() {
        val s = RingEngine.startEarly(RingEngine.snooze(ring(hard), 2, min(1)), 2, min(3))
        assertThat(s.only().phase).isEqualTo(RINGING)
        val paused = ring(hard).tick(min(20)).state
        assertThat(RingEngine.startEarly(paused, 2, min(22)).only().phase).isEqualTo(RINGING)
        assertThat(RingEngine.startEarly(waiting(), 2, min(3))).isEqualTo(waiting())
    }

    @Test fun aTestEndsAnyTimeAndOnlyATest() {
        val s = RingEngine.fire(RingState(), hard, codes, t0, t0, test = true)
        assertThat(RingEngine.endTest(s, 2, min(1)).sessions).isEmpty()
        assertThat(RingEngine.endTest(ring(hard), 2, min(1))).isEqualTo(ring(hard))
    }

    /** Nobody wants a "Missed alarm" notice for a test left running. */
    @Test fun aTestLeftAloneJustEnds() {
        val o = RingEngine.fire(RingState(), hard, codes, t0, t0, test = true).tick(min(20))
        assertThat(o.state.sessions).isEmpty()
        assertThat(o.missed).isEmpty()
        assertThat(RingEngine.resume(RingEngine.fire(RingState(), hard, codes, t0, t0, test = true), min(5)).state.sessions).isEmpty()
    }

    @Test fun anAlarmThatRingsForRealReplacesItsTest() {
        val s = RingEngine.fire(RingEngine.fire(RingState(), hard, codes, t0, t0, test = true), hard, codes, min(1), min(1))
        assertThat(s.only().test).isFalse()
        assertThat(s.only().phase).isEqualTo(RINGING)
    }

    @Test fun aTestDoesNotReplaceARunningAlarm() {
        val s = ring(hard)
        assertThat(RingEngine.fire(s, hard, codes, min(1), min(1), test = true)).isEqualTo(s)
    }

    @Test fun callsForAnAlarmThatIsNotRunningChangeNothing() {
        val s = ring(ordinary)
        for (f in listOf<(RingState) -> RingState>(
            { RingEngine.stop(it, 9, t0) }, { RingEngine.snooze(it, 9, t0) }, { RingEngine.finishTask(it, 9, t0) }, { RingEngine.confirmUp(it, 9, t0) },
            { RingEngine.takeWayOut(it, 9, t0) }, { RingEngine.startEarly(it, 9, t0) }, { RingEngine.openTask(it, 9, t0) }, { RingEngine.endTest(it, 9, t0) },
        )) assertThat(f(s)).isEqualTo(s)
        assertThat(RingState().nextWake).isNull()
    }

    /** The camera can report the same code twice before the page has gone. */
    @Test fun aTaskFinishedTwiceCountsOnce() {
        val s = RingEngine.finishTask(ring(hard), 2, min(1), left = 2)
        assertThat(RingEngine.finishTask(s, 2, min(1), left = 2)).isEqualTo(s)
        assertThat(s.only().pending).containsExactly(code)
    }

    @Test fun theStateSurvivesSaving() {
        val s = RingEngine.openTask(ring(ordinary, at = min(1), state = ring(hard)), 2, min(1))
        val json = uz.sakina.util.MindfulJson.encodeToString(RingState.serializer(), s)
        assertThat(uz.sakina.util.MindfulJson.decodeFromString(RingState.serializer(), json)).isEqualTo(s)
    }
}
