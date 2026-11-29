package uz.sakina.alarm.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlin.random.Random
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.MathLevel
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingState
import uz.sakina.alarm.ShakeStrength
import uz.sakina.alarm.task.MathProblem
import uz.sakina.alarm.task.MathProblems
import uz.sakina.alarm.ui.ring.Motion
import uz.sakina.alarm.ui.ring.RingActions
import uz.sakina.alarm.ui.ring.RingContent
import uz.sakina.alarm.ui.ring.Scanner

/** The ringing page and its tasks, driven as a person would. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class RingScreensTest {
    @get:Rule val compose = createComposeRule()

    private val t0: Instant = Instant.parse("2026-10-14T00:22:00Z")
    private var now by mutableStateOf(t0)
    private var state by mutableStateOf(RingState())
    private var progress = 0
    private var working = false
    private var brokenCamera = false
    private var onCode: ((String) -> Unit)? = null

    /** The page talks to the real engine, as RingActivity does. */
    private val actions = object : RingActions {
        override fun stop(alarmId: Long) { state = RingEngine.stop(state, alarmId, now) }
        override fun snooze(alarmId: Long) { state = RingEngine.snooze(state, alarmId, now) }
        override fun openTask(alarmId: Long) { working = true; state = RingEngine.openTask(state, alarmId, now) }
        override fun closeTask() { working = false }
        override fun progress() { progress++ }
        override fun finishTask(alarmId: Long, left: Int) { state = RingEngine.finishTask(state, alarmId, now, left) }
        override fun replaceTask(alarmId: Long, task: AlarmTask) { state = RingEngine.replaceTask(state, alarmId, task, now) }
        override fun wayOut(alarmId: Long) { state = RingEngine.takeWayOut(state, alarmId, now) }
        override fun confirmUp(alarmId: Long) { state = RingEngine.confirmUp(state, alarmId, now) }
        override fun endTest(alarmId: Long) { state = RingEngine.endTest(state, alarmId, now) }
    }

    private class FakeMotion(private val available: Boolean = true) : Motion {
        var listener: ((Float, Float, Float, Long) -> Unit)? = null
        override fun listen(onSample: (x: Float, y: Float, z: Float, atMs: Long) -> Unit): Boolean { listener = onSample; return available }
        override fun stop() { listener = null }
    }
    private var motion = FakeMotion()

    private val scanner = Scanner { _, found, broken, modifier ->
        onCode = found
        Box(modifier.size(10.dp).testTag("camera"))
        if (brokenCamera) androidx.compose.runtime.LaunchedEffect(Unit) { broken() }
    }

    private val ordinary = Alarm(id = 1, time = AlarmTime.Fixed(322), label = "Work")
    private fun hard(vararg tasks: AlarmTask) = Alarm(id = 1, time = AlarmTime.AtPrayer(AlarmAnchor.FAJR, -20), hard = true, tasks = tasks.toList())

    private val codes = mapOf(7L to "4780000000014", 8L to "door")
    private val codeNames = mapOf(7L to "Bathroom soap", 8L to "Front door")

    private fun show(alarm: Alarm, test: Boolean = false, seed: Int = 1) {
        state = RingEngine.fire(RingState(), alarm, codes, now, now, test)
        compose.setContent {
            state.front?.let { RingContent(it, now, ZoneId.of("Asia/Tashkent"), codeNames, actions, motion, scanner, Random(seed)) } ?: BasicText("gone")
        }
    }

    private fun node(text: String) = compose.onNodeWithText(text)
    private fun gone(text: String) = compose.onAllNodesWithText(text).assertCountEquals(0)
    private val front get() = state.front!!

    // --- Ringing ----------------------------------------------------------------------------------------------

    @Test fun itShowsTheTimeAndWhatItIsFor() {
        show(ordinary)
        node("Work").assertIsDisplayed()
        node("05:22").assertIsDisplayed()
        node("Snooze 9 min").assertIsDisplayed()
    }

    @Test fun slidingAllTheWayStopsIt() {
        show(ordinary)
        compose.onNodeWithTag("slide").performTouchInput { swipe(centerLeft.copy(x = 40f), centerRight, 400) }
        compose.waitForIdle()
        assertThat(state.sessions).isEmpty()
    }

    /** Near the edge Android would take the swipe as "back" and the knob wouldn't move. */
    @Test fun theSlideIsKeptFromTheBackGesture() {
        show(ordinary)
        compose.waitForIdle()
        val view = (compose.onNodeWithTag("slide").fetchSemanticsNode().root as androidx.compose.ui.platform.ViewRootForTest).view
        val slide = compose.onNodeWithTag("slide").fetchSemanticsNode().boundsInRoot
        val rects = view.systemGestureExclusionRects
        assertThat(rects.any { it.left <= slide.left && it.right >= slide.right && it.top <= slide.top + 1 && it.bottom >= slide.bottom - 1 }).isTrue()
    }

    @Test fun aShortSlideDoesNot() {
        show(ordinary)
        compose.onNodeWithTag("slide").performTouchInput { swipe(centerLeft.copy(x = 40f), center, 400) }
        compose.waitForIdle()
        assertThat(state.sessions).hasSize(1)
    }

    /** A pocket or a sleepy hand: touching it, however often, isn't sliding. */
    @Test fun tappingTheSlideDoesNothing() {
        show(ordinary)
        repeat(10) { compose.onNodeWithTag("slide").performTouchInput { down(center); up() } }
        assertThat(state.sessions).hasSize(1)
    }

    @Test fun talkBackHasAStopButton() {
        show(ordinary)
        compose.onNodeWithTag("slide").performSemanticsAction(SemanticsActions.OnClick)
        assertThat(state.sessions).isEmpty()
    }

    @Test fun snoozing() {
        show(ordinary)
        node("Snooze 9 min").performClick()
        assertThat(state.front).isNull()
    }

    @Test fun withSnoozeOffThereIsNoSnooze() {
        show(ordinary.copy(snooze = false))
        gone("Snooze 9 min")
    }

    @Test fun aHardAlarmStartsItsTasksAndCannotBeSlidAway() {
        show(hard(AlarmTask.Shake(10), AlarmTask.Steps(10)))
        node("Fajr, 20 min before").assertIsDisplayed()
        compose.onAllNodesWithTagCount("slide", 0)
        node("Snooze · 1 left").assertIsDisplayed()
        node("Start: Shake").performClick()
        assertThat(working).isTrue()
        assertThat(front.taskOpenedAt).isEqualTo(now)
        node("Task 1 of 2").assertIsDisplayed()
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithTagCount(tag: String, n: Int) =
        onAllNodes(androidx.compose.ui.test.hasTestTag(tag)).assertCountEquals(n)

    @Test fun withNoSnoozesLeftTheButtonIsGone() {
        show(hard(AlarmTask.Shake(10)))
        state = RingEngine.tick(RingEngine.snooze(state, 1, now), now.plus(Duration.ofMinutes(9))).state
        compose.waitForIdle()
        compose.onAllNodes(hasText("Snooze", substring = true)).assertCountEquals(0)
    }

    @Test fun aTestCanBeEndedFromEveryPage() {
        show(hard(AlarmTask.Shake(10)), test = true)
        node("End test").assertIsDisplayed()
        node("Start: Shake").performClick()
        node("End test").performClick()
        assertThat(state.sessions).isEmpty()
    }

    @Test fun onlyATestHasThatButton() {
        show(hard(AlarmTask.Shake(10)))
        gone("End test")
    }

    /** A phone on its side, or the top half of a split screen: everything can still be reached. */
    @Config(qualifiers = "w740dp-h300dp-land-xxhdpi")
    @Test fun onALowScreenEveryButtonCanBeReached() {
        show(hard(AlarmTask.Shake(10), AlarmTask.Steps(10)), test = true)
        for (button in listOf("Start: Shake", "Snooze · 1 left", "End test")) node(button).performScrollTo().assertIsDisplayed()
        state = RingEngine.endTest(state, 1, now)
        compose.waitForIdle()
        state = RingEngine.fire(RingState(), ordinary, codes, now, now, test = true)
        compose.waitForIdle()
        compose.onNodeWithTag("slide").performScrollTo().assertIsDisplayed()
        node("End test").performScrollTo().assertIsDisplayed()
    }

    @Config(qualifiers = "w740dp-h300dp-land-xxhdpi")
    @Test fun onALowScreenAreYouUpCanBeAnswered() {
        show(hard(AlarmTask.Shake(10)))
        state = RingEngine.tick(RingEngine.finishTask(state, 1, now), now.plus(Duration.ofMinutes(5))).state
        now = now.plus(Duration.ofMinutes(5))
        compose.waitForIdle()
        node("I’m up").performScrollTo().performClick()
        assertThat(state.sessions).isEmpty()
    }

    // --- Math -------------------------------------------------------------------------------------------------

    private fun open(alarm: Alarm, task: String) { show(alarm); node("Start: $task").performClick(); compose.waitForIdle() }
    private fun key(label: String) = compose.onNode(hasText(label).and(SemanticsMatcher.keyIsDefined(SemanticsActions.OnClick))).performClick()
    private fun type(n: Int) { n.toString().forEach { key(it.toString()) } }

    @Test fun solvingEveryProblemFinishesIt() {
        val r = Random(1)
        var last: MathProblem? = null
        open(hard(AlarmTask.Math(MathLevel.MEDIUM, 3)), "Math")
        for (i in 1..3) {
            val p = MathProblems.next(MathLevel.MEDIUM, r, last).also { last = it }
            node("Problem $i of 3").assertIsDisplayed()
            node(p.text).assertIsDisplayed()
            type(p.answer)
            key("OK")
            compose.waitForIdle()
        }
        assertThat(state.sessions.single().pending).isEmpty()
    }

    @Test fun aWrongAnswerKeepsTheSameProblemAndClearsTheField() {
        val p = MathProblems.next(MathLevel.MEDIUM, Random(1))
        open(hard(AlarmTask.Math(MathLevel.MEDIUM, 1)), "Math")
        type(p.answer + 1)
        key("OK")
        compose.waitForIdle()
        node(p.text).assertIsDisplayed()
        node("Not quite. Try again.").assertIsDisplayed()
        assertThat(front.pending).hasSize(1)
        type(p.answer)
        key("OK")
        compose.waitForIdle()
        assertThat(state.sessions.single().pending).isEmpty()
    }

    @Test fun deletingADigit() {
        val p = MathProblems.next(MathLevel.EASY, Random(1))
        open(hard(AlarmTask.Math(MathLevel.EASY, 1)), "Math")
        type(p.answer)
        key("1")
        compose.onNodeWithContentDescription("Delete").performClick()
        key("OK")
        compose.waitForIdle()
        assertThat(state.sessions.single().pending).isEmpty()
    }

    @Test fun anEmptyAnswerIsNotWrong() {
        open(hard(AlarmTask.Math(MathLevel.EASY, 1)), "Math")
        key("OK")
        gone("Not quite. Try again.")
        assertThat(front.pending).hasSize(1)
    }

    @Test fun typingIsProgress() {
        open(hard(AlarmTask.Math(MathLevel.EASY, 1)), "Math")
        val before = progress
        key("5")
        assertThat(progress).isGreaterThan(before)
    }

    // --- Motion -----------------------------------------------------------------------------------------------

    private var uptime = 0L
    private fun shakeOnce() = compose.runOnIdle {
        motion.listener!!(0f, 9.81f, 0f, uptime)
        motion.listener!!(30f, 9.81f, 0f, uptime + 200)
        uptime += 400
    }

    @Test fun shakingCountsDownToTheEnd() {
        open(hard(AlarmTask.Shake(10)), "Shake")
        node("10").assertIsDisplayed()
        repeat(4) { shakeOnce() }
        compose.waitForIdle()
        node("6").assertIsDisplayed()
        assertThat(progress).isAtLeast(4)
        repeat(6) { shakeOnce() }
        compose.waitForIdle()
        assertThat(state.sessions.single().pending).isEmpty()
    }

    /** Shakes that arrive after the last one must not finish the next task too. */
    @Test fun extraShakesDoNotCountForTheNextTask() {
        open(hard(AlarmTask.Shake(10), AlarmTask.Shake(10, ShakeStrength.GENTLE)), "Shake")
        val old = motion.listener!!
        repeat(10) { shakeOnce() }
        compose.waitForIdle()
        assertThat(front.pending).hasSize(1)
        compose.runOnIdle { repeat(20) { i -> old(0f, 9.81f, 0f, 90_000L + i * 400); old(40f, 9.81f, 0f, 90_200L + i * 400) } }
        compose.waitForIdle()
        assertThat(front.pending).hasSize(1)
        node("Task 2 of 2").assertIsDisplayed()
        node("10").assertIsDisplayed()
    }

    @Test fun withoutAMotionSensorItBecomesMath() {
        motion = FakeMotion(available = false)
        open(hard(AlarmTask.Shake(10)), "Shake")
        assertThat(front.pending).containsExactly(AlarmTask.Math(MathLevel.MEDIUM, 6))
        node("This task can’t run now, so here is math instead.").assertIsDisplayed()
        node("Problem 1 of 6").assertIsDisplayed()
    }

    @Test fun leavingThePageStopsTheSensor() {
        open(hard(AlarmTask.Shake(10)), "Shake")
        assertThat(motion.listener).isNotNull()
        state = RingState()
        compose.waitForIdle()
        assertThat(motion.listener).isNull()
    }

    // --- Memory -----------------------------------------------------------------------------------------------

    /** Lets time pass on the frozen clock, with what happened before and after it drawn. */
    private fun pass(ms: Long) {
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(ms)
        compose.waitForIdle()
    }

    private fun litTiles() = compose.onAllNodes(hasContentDescription(", lit", substring = true)).fetchSemanticsNodes()
        .map { it.config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription].single().substringAfter("Tile ").substringBefore(",").toInt() }

    @Test fun theTilesAreShownThenHiddenAndTappedFromMemory() {
        compose.mainClock.autoAdvance = false
        show(hard(AlarmTask.Memory(3, 1)))
        pass(500)
        node("Start: Memory").performClick()
        pass(500)
        node("Remember these tiles").assertIsDisplayed()
        val lit = litTiles()
        assertThat(lit).hasSize(3)
        pass(3_200)
        node("Now tap them").assertIsDisplayed()
        assertThat(litTiles()).isEmpty()
        for (tile in lit) { compose.onNodeWithContentDescription("Tile $tile").performClick(); pass(100) }
        pass(1_000)
        assertThat(state.sessions.single().pending).isEmpty()
    }

    @Test fun tappingWhileTheyAreShownDoesNothing() {
        compose.mainClock.autoAdvance = false
        show(hard(AlarmTask.Memory(3, 1)))
        pass(500)
        node("Start: Memory").performClick()
        pass(500)
        val lit = litTiles()
        assertThat(lit).hasSize(3)
        for (tile in lit) compose.onNodeWithContentDescription("Tile $tile, lit").performClick()
        pass(500)
        assertThat(front.pending).hasSize(1)
    }

    @Test fun aMistakeShowsThemAgain() {
        compose.mainClock.autoAdvance = false
        show(hard(AlarmTask.Memory(3, 1)))
        pass(500)
        node("Start: Memory").performClick()
        pass(500)
        val lit = litTiles()
        pass(3_200)
        val wrong = (1..9).first { it !in lit }
        compose.onNodeWithContentDescription("Tile $wrong").performClick()
        pass(1_200)
        node("Not that one. Look again.").assertIsDisplayed()
        assertThat(litTiles()).hasSize(3)
        assertThat(front.pending).hasSize(1)
    }

    // --- Typing -----------------------------------------------------------------------------------------------

    @Test fun typingThePhraseEachTime() {
        open(hard(AlarmTask.Typing("Prayer is better than sleep", 2)), "Typing")
        node("Prayer is better than sleep").assertIsDisplayed()
        node("1 of 2").assertIsDisplayed()
        val field = compose.onNode(hasSetTextAction())
        field.performTextInput("prayer is better than sheep")
        node("1 of 2").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.SetText) { it(androidx.compose.ui.text.AnnotatedString("prayer is better than sleep")) }
        compose.waitForIdle()
        node("2 of 2").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("Prayer is better than sleep")
        compose.waitForIdle()
        assertThat(state.sessions.single().pending).isEmpty()
    }

    // --- Codes ------------------------------------------------------------------------------------------------

    @Test fun scanningOneOfItsCodesFinishesIt() {
        open(hard(AlarmTask.Code(listOf(7, 8))), "Barcode")
        compose.onNodeWithTag("camera").assertIsDisplayed()
        compose.onNode(hasText("Bathroom soap, Front door", substring = true)).assertIsDisplayed()
        compose.runOnIdle { onCode!!("something else") }
        compose.waitForIdle()
        node("Not this code").assertIsDisplayed()
        assertThat(front.pending).hasSize(1)
        compose.runOnIdle { onCode!!("door") }
        compose.waitForIdle()
        assertThat(state.sessions.single().pending).isEmpty()
    }

    @Test fun aCodeOfAnotherTaskDoesNotCount() {
        open(hard(AlarmTask.Code(listOf(7))), "Barcode")
        compose.runOnIdle { onCode!!("door") }
        compose.waitForIdle()
        assertThat(front.pending).hasSize(1)
    }

    @Test fun aCameraThatCannotOpenBecomesMath() {
        brokenCamera = true
        open(hard(AlarmTask.Code(listOf(7)), AlarmTask.Shake(10)), "Barcode")
        compose.waitForIdle()
        assertThat(front.pending).containsExactly(AlarmTask.Math(MathLevel.MEDIUM, 6), AlarmTask.Shake(10)).inOrder()
        node("Task 1 of 2").assertIsDisplayed()
    }

    @Test fun aTaskWithNoCodeLeftBecomesMath() {
        open(hard(AlarmTask.Code(listOf(99))), "Barcode")
        assertThat(front.pending).containsExactly(AlarmTask.Math(MathLevel.MEDIUM, 6))
    }

    // --- The way out ------------------------------------------------------------------------------------------

    @Test fun afterTwoMinutesThereIsAWayOut() {
        open(hard(AlarmTask.Code(listOf(7)), AlarmTask.Shake(10)), "Barcode")
        gone("I can’t do this")
        now = now.plusSeconds(120)
        compose.waitForIdle()
        node("I can’t do this").performClick()
        node("Do 6 math problems instead?").assertIsDisplayed()
        node("They replace every task that is left.").assertIsDisplayed()
        node("Do math").performClick()
        compose.waitForIdle()
        assertThat(front.pending).containsExactly(AlarmTask.Math(MathLevel.MEDIUM, 6))
        node("Problem 1 of 6").assertIsDisplayed()
        gone("I can’t do this")
    }

    /** One task left: the number of tasks stays the same, the task doesn't. */
    @Test fun theWayOutFromTheLastTaskOpensTheMath() {
        open(hard(AlarmTask.Shake(10)), "Shake")
        now = now.plusSeconds(120)
        compose.waitForIdle()
        node("I can’t do this").performClick()
        node("Do math").performClick()
        compose.waitForIdle()
        node("Problem 1 of 6").assertIsDisplayed()
        gone("Do 6 math problems instead?")
    }

    @Test fun changingYourMindGoesBackToTheTask() {
        open(hard(AlarmTask.Code(listOf(7))), "Barcode")
        now = now.plusSeconds(120)
        compose.waitForIdle()
        node("I can’t do this").performClick()
        node("Cancel").performClick()
        compose.waitForIdle()
        assertThat(front.pending).containsExactly(AlarmTask.Code(listOf(7)))
        node("I can’t do this").assertIsDisplayed()
    }

    // --- Are you up? ------------------------------------------------------------------------------------------

    @Test fun areYouUpCountsDownAndIsAnswered() {
        show(hard(AlarmTask.Shake(10)))
        state = RingEngine.finishTask(state, 1, now)
        now = now.plus(Duration.ofMinutes(5))
        state = RingEngine.tick(state, now).state
        compose.waitForIdle()
        node("Are you up?").assertIsDisplayed()
        node("100 seconds").assertIsDisplayed()
        now = now.plusSeconds(58)
        compose.waitForIdle()
        node("42 seconds").assertIsDisplayed()
        node("I’m up").performClick()
        assertThat(state.sessions).isEmpty()
    }

    /** It rings again while the page is open: it must be the ringing page, not the task it was on before. */
    @Test fun aNewRingStartsOnTheRingingPage() {
        open(hard(AlarmTask.Shake(10)), "Shake")
        state = RingEngine.tick(RingEngine.tick(state, now.plus(Duration.ofMinutes(20))).state, now.plus(Duration.ofMinutes(25))).state
        compose.waitForIdle()
        node("Start: Shake").assertIsDisplayed()
    }
}
