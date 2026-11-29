package uz.sakina.alarm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlin.random.Random
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.MathLevel
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingSession
import uz.sakina.alarm.RingState
import uz.sakina.alarm.ui.ring.Motion
import uz.sakina.alarm.ui.ring.RingActions
import uz.sakina.alarm.ui.ring.RingContent
import uz.sakina.alarm.ui.ring.Scanner
import uz.sakina.ui.ScreenshotTestBase
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage

object NoActions : RingActions {
    override fun stop(alarmId: Long) {}
    override fun snooze(alarmId: Long) {}
    override fun openTask(alarmId: Long) {}
    override fun closeTask() {}
    override fun progress() {}
    override fun finishTask(alarmId: Long, left: Int) {}
    override fun replaceTask(alarmId: Long, task: AlarmTask) {}
    override fun wayOut(alarmId: Long) {}
    override fun confirmUp(alarmId: Long) {}
    override fun endTest(alarmId: Long) {}
}

object StillMotion : Motion {
    override fun listen(onSample: (Float, Float, Float, Long) -> Unit) = true
    override fun stop() {}
}

val GreyCamera = Scanner { _, _, _, modifier -> Box(modifier.background(Color(0xFF4A4A4C))) }

/** The ringing page and each task, as they open at Fajr. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
open class RingScreenshotTest : ScreenshotTestBase() {
    private val now: Instant = Instant.parse("2026-10-14T00:22:00Z")
    private val fajr = Alarm(
        id = 1, time = AlarmTime.AtPrayer(AlarmAnchor.FAJR, -20), hard = true,
        tasks = listOf(AlarmTask.Shake(30), AlarmTask.Code(listOf(7L)), AlarmTask.Math()),
    )
    private fun ring(a: Alarm, test: Boolean = false) = RingEngine.fire(RingState(), a, mapOf(7L to "478"), now, now, test)

    private fun page(name: String, s: RingSession, at: Instant = now) = snap(name) {
        RingContent(s, at, ZoneId.of("Asia/Tashkent"), mapOf(7L to "Bathroom soap"), NoActions, StillMotion, GreyCamera, Random(1))
    }

    /** Opens the first task by its Start button, then takes the picture. */
    private fun task(name: String, task: AlarmTask, late: Boolean = false, then: () -> Unit = {}) {
        val state = ring(fajr.copy(tasks = listOf(task, AlarmTask.Steps(20))))
        val s = (if (late) RingEngine.openTask(state, 1, now.minusSeconds(130)) else state).front!!
        page("$name-start", s)
        compose.onNodeWithText(startLabel(task), substring = true).performClick()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
        then()
        compose.onRoot().captureRoboImage("screenshots/$prefix$name.png")
    }

    private fun startLabel(task: AlarmTask): String {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val context = locale?.let { l -> app.createConfigurationContext(android.content.res.Configuration(app.resources.configuration).apply { setLocale(l) }) } ?: app
        return AlarmText(context).taskName(task)
    }

    @Test fun ringing() = page("alarm-ring", ring(Alarm(id = 1, time = AlarmTime.Fixed(322), label = "Work")).front!!)
    @Test fun ringingHard() = page("alarm-ring-hard", ring(fajr, test = true).front!!)
    @Test fun checking() = page("alarm-ring-check", RingEngine.tick(RingEngine.finishTask(ring(fajr.copy(tasks = listOf(AlarmTask.Shake()))), 1, now), now.plusSeconds(300)).state.front!!, now.plusSeconds(312))
    @Test fun math() = task("alarm-task-math", AlarmTask.Math(MathLevel.MEDIUM, 3))
    @Test fun shake() = task("alarm-task-shake", AlarmTask.Shake(30), late = true)
    @Test fun code() = task("alarm-task-code", AlarmTask.Code(listOf(7L)))
    @Test fun typing() = task("alarm-task-typing", AlarmTask.Typing("Prayer is better than sleep", 2))
    @Test fun memory() {
        compose.mainClock.autoAdvance = false
        task("alarm-task-memory", AlarmTask.Memory(4, 2))
    }
}

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "ru-w320dp-h640dp-xhdpi", fontScale = 2f)
class RingLargeTextRuScreenshotTest : RingScreenshotTest() {
    override val prefix = "large-ru-"
    override val locale: Locale = Locale.forLanguageTag("ru")
}

@RunWith(AndroidJUnit4::class)
class RingUzScreenshotTest : RingScreenshotTest() {
    override val prefix = "uz-"
    override val locale: Locale = Locale.forLanguageTag("uz")
}
