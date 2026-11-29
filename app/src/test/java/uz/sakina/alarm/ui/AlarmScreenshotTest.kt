package uz.sakina.alarm.ui

import androidx.compose.runtime.Composable
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingState
import uz.sakina.alarm.data.AlarmCode
import uz.sakina.ui.ScreenshotTestBase
import uz.sakina.ui.theme.ThemeCatalog

/** The alarms, the editor and its pages, tall enough to show whole screens. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h780dp-xxhdpi")
open class AlarmScreenshotTest : ScreenshotTestBase() {
    private val zone = ZoneId.of("Asia/Tashkent")
    private val now: Instant = Instant.parse("2026-10-13T18:11:00Z")
    private val daily = (1..7).toSet()
    private val fajr = Alarm(id = 1, time = AlarmTime.AtPrayer(AlarmAnchor.FAJR, -20), days = daily, hard = true, tasks = listOf(AlarmTask.Shake(), AlarmTask.Code(listOf(7))))
    private val tahajjud = Alarm(id = 2, enabled = false, time = AlarmTime.AtPrayer(AlarmAnchor.LAST_THIRD, 0), days = setOf(5, 1), label = "Tahajjud")
    private val work = Alarm(id = 3, time = AlarmTime.Fixed(450), days = (1..5).toSet(), label = "Work")
    private val nap = Alarm(id = 4, enabled = false, time = AlarmTime.Fixed(860))
    private val snoozed = RingEngine.snooze(RingEngine.fire(RingState(), work, emptyMap(), now, now), 3, now).sessions.single()
    private val ui = AlarmListUi(
        prayer = listOf(AlarmRow(tahajjud, "01:42", null, false), AlarmRow(fajr, "05:06", null, false)),
        other = listOf(AlarmRow(work, "07:30", snoozed, false), AlarmRow(nap, "14:20", null, false)),
        loaded = true,
    )

    /** Scenes in another language run in a context of their own, which has no activity to ask for a permission. */
    @Composable private fun WithResults(content: @Composable () -> Unit) {
        val registry = object : androidx.activity.result.ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: androidx.activity.result.contract.ActivityResultContract<I, O>, input: I, options: androidx.core.app.ActivityOptionsCompat?) {}
        }
        val owner = object : androidx.activity.result.ActivityResultRegistryOwner { override val activityResultRegistry = registry }
        androidx.compose.runtime.CompositionLocalProvider(androidx.activity.compose.LocalActivityResultRegistryOwner provides owner, content = content)
    }

    @Composable private fun list(ui: AlarmListUi, blocked: Boolean = false) = AlarmListContent(ui, blocked, {}, {}, {}, { _, _ -> }, {}, {}, {}, zone)

    @Test fun alarms() = snap("alarm-list") { list(ui, blocked = true) }
    @Test fun none() = snap("alarm-none") { list(AlarmListUi(loaded = true)) }
    @Test fun noCity() = snap("alarm-no-city") { list(AlarmListUi(prayer = listOf(AlarmRow(fajr, null, null, false)), hasCity = false, loaded = true)) }

    @Composable private fun edit(a: Alarm, isNew: Boolean, next: Instant?, hasCity: Boolean = true) =
        AlarmEditContent(a, isNew, mapOf(7L to "Bathroom soap"), hasCity, next, {}, {}, {}, {}, {}, {}, {}, zone, now)

    @Test fun editTime() = snap("alarm-edit-time") { edit(work, isNew = true, next = now.plusSeconds(29_940), hasCity = false) }
    @Config(qualifiers = "w360dp-h1560dp-xxhdpi")
    @Test fun editHard() = snap("alarm-edit-hard") { edit(fajr, isNew = false, next = now.plusSeconds(21_300)) }
    @Test fun repeat() = snap("alarm-repeat") { AlarmRepeatPage(setOf(1, 5), {}, {}) }
    @Config(qualifiers = "w360dp-h1700dp-xxhdpi")
    @Test fun sounds() = snap("alarm-sounds") { AlarmSoundContent("tone:dawn", listOf(SoundItem("phone:content://a/1", "Carbon"), SoundItem("phone:content://a/2", "Osmium")), "tone:bell", {}, {}, {}) }
    @Test fun addTask() = snap("alarm-add-task") { AlarmAddTaskPage({}, {}) }

    @Composable private fun task(t: AlarmTask) = AlarmTaskPage(t, listOf(AlarmCode(7, "Bathroom soap", "1"), AlarmCode(8, "Front door", "2")), {}, {}, {}, {}, {}, { 0 }, {})
    @Test fun taskMath() = snap("alarm-edit-math") { task(AlarmTask.Math()) }
    @Test fun taskCode() = snap("alarm-edit-code") { task(AlarmTask.Code(listOf(7))) }
    @Test fun taskTyping() = snap("alarm-edit-typing") { task(AlarmTask.Typing("Prayer is better than sleep", 2)) }
    @Test fun scan() = snap("alarm-scan") { WithResults { AlarmScanPage(emptyList(), { _, _ -> }, {}, GreyCamera, allowedAlready = true) } }
    @Test fun scanAsk() = snap("alarm-scan-ask") { WithResults { AlarmScanPage(emptyList(), { _, _ -> }, {}, GreyCamera, allowedAlready = false) } }
    @Config(qualifiers = "w360dp-h1300dp-xxhdpi")
    @Test fun health() = snap("alarm-health") { AlarmHealthContent(AlarmBlock.entries, {}, {}, {}) }
}

@RunWith(AndroidJUnit4::class)
class AlarmDarkScreenshotTest : AlarmScreenshotTest() {
    override val prefix = "dark-"
    override val colors = ThemeCatalog.colors(ThemeCatalog.Ink, dark = true)
}

@RunWith(AndroidJUnit4::class)
class AlarmKaleScreenshotTest : AlarmScreenshotTest() {
    override val prefix = "kale-"
    override val colors = ThemeCatalog.colors(ThemeCatalog.byKey("kale"), dark = false)
}

@RunWith(AndroidJUnit4::class)
class AlarmUzScreenshotTest : AlarmScreenshotTest() {
    override val prefix = "uz-"
    override val locale: Locale = Locale.forLanguageTag("uz")
}

/** A small phone at twice the text size, in the longest language. */
@RunWith(AndroidJUnit4::class)
@Config(fontScale = 2f)
class AlarmLargeTextRuScreenshotTest : AlarmScreenshotTest() {
    override val prefix = "large-ru-"
    override val locale: Locale = Locale.forLanguageTag("ru")
}
