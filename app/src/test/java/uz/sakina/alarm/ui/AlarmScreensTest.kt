package uz.sakina.alarm.ui

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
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
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.data.AlarmCode

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
class AlarmScreensTest {
    @get:Rule val compose = createComposeRule()

    private fun node(text: String) = compose.onNodeWithText(text)

    // --- Wheel ------------------------------------------------------------------------------------------------

    private var hour by mutableIntStateOf(7)
    private fun wheel(endless: Boolean = true, n: Int = 24) = compose.setContent {
        WheelPicker((0 until n).map { "%02d".format(it) }, hour, { hour = it }, "Hours", Modifier.width(160.dp), endless)
    }
    private fun roll(rows: Float) = compose.onNodeWithTag("wheel:Hours").performTouchInput {
        val row = height / 5f
        swipe(center, center - Offset(0f, row * rows), 600)
    }

    @Test fun rollingTheWheelPicksTheRowItStopsAt() {
        wheel()
        roll(3f)
        compose.waitForIdle()
        assertThat(hour).isGreaterThan(8)
        val before = hour
        roll(-2f)
        compose.waitForIdle()
        assertThat(hour).isLessThan(before)
    }

    @Test fun anEndlessWheelGoesRound() {
        hour = 23
        wheel()
        roll(2f)
        compose.waitForIdle()
        assertThat(hour).isLessThan(12)
    }

    @Test fun anOrdinaryWheelStopsAtItsEnd() {
        hour = 5
        wheel(endless = false, n = 7)
        roll(4f)
        compose.waitForIdle()
        assertThat(hour).isEqualTo(6)
    }

    @Test fun talkBackReadsAndSetsIt() {
        wheel()
        val node = compose.onNodeWithContentDescription("Hours")
        assertThat(node.fetchSemanticsNode().config[SemanticsProperties.StateDescription]).isEqualTo("07")
        node.performSemanticsAction(SemanticsActions.SetProgress) { it(9f) }
        compose.waitForIdle()
        assertThat(hour).isEqualTo(9)
        assertThat(node.fetchSemanticsNode().config[SemanticsProperties.StateDescription]).isEqualTo("09")
    }

    /** The alarm being read from the database a moment after the screen opened. */
    @Test fun aValueSetFromOutsideStays() {
        wheel()
        hour = 20
        compose.waitForIdle()
        assertThat(hour).isEqualTo(20)
        roll(1f)
        compose.waitForIdle()
        assertThat(hour).isIn(21..23)
    }

    // --- List -------------------------------------------------------------------------------------------------

    private val work = Alarm(id = 3, time = AlarmTime.Fixed(450), label = "Work")
    private val deleted = mutableListOf<Long>()
    private val opened = mutableListOf<Long>()
    private val toggled = mutableListOf<Pair<Long, Boolean>>()
    private fun list(locked: Boolean = false) = compose.setContent {
        AlarmListContent(
            AlarmListUi(other = listOf(AlarmRow(work, "07:30", null, locked)), loaded = true), false, {}, { opened += 0L }, { opened += it },
            { id, on -> toggled += id to on }, { deleted += it }, {}, {},
        )
    }

    @Test fun theSwitchTogglesAndTheRowOpens() {
        list()
        compose.onNodeWithContentDescription("Work").performClick()
        assertThat(toggled).containsExactly(3L to false)
        node("07:30").performClick()
        compose.onNodeWithContentDescription("Add alarm").performClick()
        assertThat(opened).containsExactly(3L, 0L).inOrder()
    }

    @Test fun swipingLeftDeletes() {
        list()
        node("07:30").performTouchInput { swipeLeft(startX = right, endX = left - 900f, durationMillis = 300) }
        compose.waitForIdle()
        assertThat(deleted).containsExactly(3L)
    }

    @Test fun editShowsAMinusForEach() {
        list()
        node("Edit").performClick()
        compose.onNodeWithContentDescription("Delete Work").performClick()
        assertThat(deleted).containsExactly(3L)
        node("Done").performClick()
        node("Edit").assertIsDisplayed()
    }

    @Test fun anActiveHardAlarmCannotBeSwipedOrSwitched() {
        list(locked = true)
        compose.onNodeWithContentDescription("Work").assertIsNotEnabled()
        node("07:30").performTouchInput { swipeLeft(startX = right, endX = left - 900f, durationMillis = 300) }
        compose.waitForIdle()
        assertThat(deleted).isEmpty()
    }

    // --- Editor -----------------------------------------------------------------------------------------------

    private var draft by mutableStateOf(work)
    private var saved = 0
    private val pages = mutableListOf<EditPage>()
    private fun edit(hasCity: Boolean = true) = compose.setContent {
        AlarmEditContent(
            draft, false, emptyMap(), hasCity, Instant.parse("2026-10-14T00:06:00Z"), { draft = it(draft) },
            { draft = draft.copy(hard = it, tasks = listOf(AlarmTask.Math())) }, { pages += it }, {}, {}, {}, { saved++ }, ZoneId.of("Asia/Tashkent"), Instant.parse("2026-10-13T18:11:00Z"),
        )
    }

    @Test fun switchingToPrayerStartsTwentyMinutesBeforeFajr() {
        edit()
        node("Prayer").performClick()
        compose.waitForIdle()
        assertThat(draft.time).isEqualTo(AlarmTime.AtPrayer(AlarmAnchor.FAJR, -20))
        node("05:06, tomorrow").assertIsDisplayed()
        compose.onNodeWithContentDescription("Minutes").performSemanticsAction(SemanticsActions.SetProgress) { it(48f) }
        compose.waitForIdle()
        assertThat(draft.time).isEqualTo(AlarmTime.AtPrayer(AlarmAnchor.FAJR, 120))
        node("Time").performClick()
        compose.waitForIdle()
        assertThat(draft.time).isEqualTo(AlarmTime.Fixed(306))
    }

    @Test fun withoutACityPrayerIsDimmedAndExplained() {
        edit(hasCity = false)
        node("Prayer").assertIsNotEnabled()
        node("Set your city in Settings").assertIsDisplayed()
        compose.onNodeWithContentDescription("Save").assertIsEnabled()
    }

    /** It could be saved, but it would never ring. */
    @Test fun aPrayerAlarmWithoutACityCannotBeSaved() {
        draft = Alarm(time = AlarmTime.AtPrayer(AlarmAnchor.FAJR, 0))
        edit(hasCity = false)
        compose.onNodeWithContentDescription("Save").assertIsNotEnabled()
    }

    @Test fun hardShowsItsOptions() {
        edit()
        compose.onAllNodesWithText("Way out").assertCountEquals(0)
        node("Hard alarm").performScrollTo().performClick()
        compose.waitForIdle()
        node("Way out").performScrollTo().assertIsDisplayed()
        node("1. Math").performScrollTo().performClick()
        assertThat(pages).containsExactly(EditPage(EditPage.Kind.TASK, 0))
        node("Add a task").performScrollTo().performClick()
        assertThat(pages.last()).isEqualTo(EditPage(EditPage.Kind.ADD_TASK))
    }

    @Test fun theLabelIsTyped() {
        draft = work.copy(label = "")
        edit()
        compose.onNode(hasSetTextAction()).performTextInput("Suhoor")
        compose.waitForIdle()
        assertThat(draft.label).isEqualTo("Suhoor")
    }

    // --- Scanning a new code ----------------------------------------------------------------------------------

    private var onCode: ((String) -> Unit)? = null
    private val found = mutableListOf<Pair<String, String>>()
    private fun scan(codes: List<AlarmCode> = emptyList()) = compose.setContent {
        AlarmScanPage(codes, { n, v -> found += n to v }, {}, { _, code, _, _ -> onCode = code }, allowedAlready = true)
    }
    private fun read(code: String) { compose.runOnIdle { onCode!!(code) }; compose.waitForIdle() }

    /** Stripes in a curtain can look like a code once. */
    @Test fun aCodeHasToBeReadTwiceAlike() {
        scan()
        read("478")
        read("999")
        compose.onAllNodesWithText("Name this code").assertCountEquals(0)
        read("999")
        node("Name this code").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("Soap")
        node("Save").performClick()
        assertThat(found).containsExactly("Soap" to "999")
    }

    @Test fun withoutANameItGetsOne() {
        scan()
        read("1"); read("1")
        node("Save").performClick()
        assertThat(found).containsExactly("Bathroom soap" to "1")
    }

    @Test fun refusedTheCameraIsExplained() {
        compose.setContent { AlarmScanPage(emptyList(), { _, _ -> }, {}, { _, _, _, _ -> }, allowedAlready = false) }
        node("Allow the camera").assertIsDisplayed()
        node("The camera is used only to read codes. Nothing is saved or sent.").assertIsDisplayed()
    }
}
