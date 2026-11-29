package uz.sakina.alarm.ui

import android.app.Application
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.nio.file.Files
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmMiniApp
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.MathLevel
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.platform.AlarmController
import uz.sakina.alarm.platform.RingData
import uz.sakina.alarm.platform.RingFile
import uz.sakina.alarm.platform.RingPlatform
import uz.sakina.testing.TestEnv
import uz.sakina.testing.await

/** It is Tuesday 13 October 2026, 23:11 in Tashkent. */
@RunWith(AndroidJUnit4::class)
class AlarmViewModelsTest {
    private val env = TestEnv()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val dir: File = Files.createTempDirectory("ring").toFile()
    private val file = RingFile(File(dir, "ring.json"))
    private val platform = object : RingPlatform {
        override fun channels(language: String) {}
        override fun startRinging() = true
        override suspend fun showQuiet(data: RingData) {}
        override fun showMissed(alarm: Alarm, at: Instant, language: String) {}
    }
    private val controller = AlarmController(app, file, { env.alarms }, { env.settings }, env.clock, platform)
    private val messages = AlarmMessages()
    private val list by lazy { env.vm { AlarmListViewModel(env.alarms, controller, file, env.dayState, env.clock, messages) } }
    private fun edit(id: Long = 0, saved: SavedStateHandle = SavedStateHandle(mapOf("id" to id))) =
        env.vm { AlarmEditViewModel(saved, env.alarms, controller, file, env.settings, env.clock, messages) }

    @After fun tearDown() { env.close(); dir.deleteRecursively() }

    private fun test(block: suspend () -> Unit): Unit = runBlocking { block() }
    private fun at(text: String): Instant = LocalDateTime.parse(text).atZone(env.zone).toInstant()
    private val daily = (1..7).toSet()
    private val work = Alarm(time = AlarmTime.Fixed(450), days = daily, label = "Work")
    private val fajr = Alarm(time = AlarmTime.AtPrayer(AlarmAnchor.FAJR, -20), days = daily)
    private val hard = work.copy(hard = true, tasks = listOf(AlarmTask.Shake()))
    private suspend fun save(a: Alarm) = env.alarms.save(a)!!.also { controller.sync() }
    private suspend fun ring(id: Long) {
        val alarm = env.alarms.get(id)!!
        file.update { it.copy(state = RingEngine.fire(it.state, alarm, emptyMap(), env.now, env.now)) }
    }

    // --- List -------------------------------------------------------------------------------------------------

    @Test fun prayerAlarmsComeFirstEachByTime() = test {
        save(work)
        save(work.copy(time = AlarmTime.Fixed(300)))
        save(Alarm(time = AlarmTime.AtPrayer(AlarmAnchor.ISHA, 0), days = daily))
        save(fajr)
        val ui = list.ui.await { it.prayer.size == 2 && it.other.size == 2 }
        assertThat(ui.prayer.map { (it.alarm.time as AlarmTime.AtPrayer).anchor }).containsExactly(AlarmAnchor.FAJR, AlarmAnchor.ISHA).inOrder()
        assertThat(ui.other.map { it.time }).containsExactly("05:00", "07:30").inOrder()
        assertThat(ui.prayer.first().time).matches("0[4-5]:\\d\\d")
    }

    /** An alarm that is off still shows what time it would be. */
    @Test fun anAlarmThatIsOffKeepsItsTime() = test {
        save(fajr.copy(enabled = false))
        val row = list.ui.await { it.prayer.size == 1 }.prayer.single()
        assertThat(row.time).matches("0[4-5]:\\d\\d")
        // Also one that rings only once and already has.
        save(fajr.copy(enabled = false, days = emptySet(), since = at("2026-10-01T09:00")))
        assertThat(list.ui.await { it.prayer.size == 2 }.prayer.map { it.time }).containsExactly(row.time, row.time)
    }

    @Test fun withoutACityAPrayerAlarmHasNoTime() = test {
        env.settings.update { it.copy(latitude = null, longitude = null) }
        save(fajr)
        val ui = list.ui.await { it.prayer.size == 1 && !it.hasCity }
        assertThat(ui.prayer.single().time).isNull()
    }

    @Test fun switchingOnSaysWhenItRingsAndArmsIt() = test {
        val id = save(work.copy(enabled = false))
        list.toggle(id, true)
        assertThat(messages.current.await { it != null }).isEqualTo(AlarmMessage.RingsIn(Duration.ofMinutes(8 * 60 + 19)))
        assertThat(env.alarms.get(id)!!.enabled).isTrue()
        assertThat(file.data.await { it.alarms.size == 1 }.alarms.single().upcoming.first().at).isEqualTo(at("2026-10-14T07:30"))
    }

    @Test fun switchingOffDisarmsIt() = test {
        val id = save(work)
        list.toggle(id, false)
        assertThat(file.data.await { it.alarms.isEmpty() }.alarms).isEmpty()
        assertThat(env.alarms.get(id)!!.enabled).isFalse()
        assertThat(messages.current.value).isNull()
    }

    @Test fun switchingOnWithoutACitySaysWhy() = test {
        env.settings.update { it.copy(latitude = null, longitude = null) }
        val id = save(fajr.copy(enabled = false))
        list.toggle(id, true)
        assertThat(messages.current.await { it != null }).isEqualTo(AlarmMessage.NoCity)
    }

    @Test fun deletingCanBeUndone() = test {
        val id = save(work)
        val before = env.alarms.get(id)
        list.delete(id)
        val message = messages.current.await { it != null }
        assertThat(env.alarms.all()).isEmpty()
        assertThat(message).isEqualTo(AlarmMessage.Deleted(before!!))
        list.undo(before)
        file.data.await { it.alarms.size == 1 }
        assertThat(env.alarms.get(id)).isEqualTo(before)
    }

    @Test fun aHardAlarmThatIsActiveRefusesEverything() = test {
        val id = save(hard)
        ring(id)
        val row = list.ui.await { it.other.singleOrNull()?.locked == true }.other.single()
        assertThat(row.locked).isTrue()
        list.toggle(id, false)
        assertThat(messages.current.await { it != null }).isEqualTo(AlarmMessage.Locked)
        messages.shown()
        list.delete(id)
        assertThat(messages.current.await { it != null }).isEqualTo(AlarmMessage.Locked)
        assertThat(env.alarms.get(id)!!.enabled).isTrue()
        assertThat(file.data.value.state.sessions).hasSize(1)
    }

    @Test fun switchingOffAnOrdinaryOneThatRingsEndsIt() = test {
        val id = save(work)
        ring(id)
        list.toggle(id, false)
        file.data.await { it.state.sessions.isEmpty() && it.alarms.isEmpty() }
    }

    @Test fun theSuggestionAddsAFajrAlarm() = test {
        list.addFajr()
        val a = env.alarms.alarms.await { it.size == 1 }.single()
        assertThat(a.time).isEqualTo(AlarmTime.AtPrayer(AlarmAnchor.FAJR, -20))
        assertThat(a.days).isEqualTo(daily)
        assertThat(a.isHard).isFalse()
        assertThat(a.since).isEqualTo(env.now)
        assertThat(messages.current.await { it != null }).isInstanceOf(AlarmMessage.RingsIn::class.java)
    }

    // --- Editor -----------------------------------------------------------------------------------------------

    @Test fun aNewAlarmStartsAtTheNextWholeMinuteAndRingsOnce() = test {
        val d = edit().draft.await { true }
        assertThat(d.time).isEqualTo(AlarmTime.Fixed(23 * 60 + 11))
        assertThat(d.days).isEmpty()
        assertThat(d.enabled).isTrue()
    }

    @Test fun savingTurnsItOnFromNow() = test {
        val vm = edit()
        vm.update { it.copy(time = AlarmTime.Fixed(300), label = "Gym") }
        var closed = 0
        vm.save { closed++ }
        val a = env.alarms.alarms.await { it.size == 1 }.single()
        assertThat(a.label).isEqualTo("Gym")
        assertThat(a.since).isEqualTo(env.now)
        assertThat(messages.current.await { it != null }).isEqualTo(AlarmMessage.RingsIn(Duration.ofMinutes(5 * 60 + 49)))
        assertThat(closed).isEqualTo(1)
    }

    @Test fun editingAnAlarmThatIsOffTurnsItOn() = test {
        val id = save(work.copy(enabled = false))
        val vm = edit(id)
        vm.draft.await { it.label == "Work" }
        vm.save {}
        assertThat(env.alarms.alarms.await { it.single().enabled }.single().id).isEqualTo(id)
    }

    @Test fun switchingHardOnAddsMath() = test {
        val vm = edit()
        vm.setHard(true)
        assertThat(vm.draft.value.tasks).containsExactly(AlarmTask.Math(MathLevel.MEDIUM, 3))
        vm.setHard(false)
        assertThat(vm.draft.value.hard).isFalse()
        assertThat(vm.draft.value.tasks).hasSize(1) // kept for next time
        vm.setHard(true)
        assertThat(vm.draft.value.tasks).hasSize(1)
    }

    @Test fun atMostThreeTasks() = test {
        val vm = edit()
        vm.setHard(true)
        assertThat(vm.addTask(AlarmTask.Shake())).isEqualTo(1)
        assertThat(vm.addTask(AlarmTask.Steps())).isEqualTo(2)
        assertThat(vm.addTask(AlarmTask.Memory())).isNull()
        assertThat(vm.draft.value.tasks).hasSize(3)
        vm.setTask(1, AlarmTask.Shake(50))
        assertThat(vm.draft.value.tasks[1]).isEqualTo(AlarmTask.Shake(50))
        vm.removeTask(0)
        assertThat(vm.draft.value.tasks).containsExactly(AlarmTask.Shake(50), AlarmTask.Steps()).inOrder()
    }

    /** A hard alarm with no task would be an ordinary one that says it is hard. */
    @Test fun removingTheLastTaskTurnsHardOff() = test {
        val vm = edit()
        vm.setHard(true)
        vm.removeTask(0)
        assertThat(vm.draft.value.hard).isFalse()
        assertThat(vm.draft.value.tasks).isEmpty()
    }

    /** A typing task whose phrase was emptied would end at the first key. */
    @Test fun anEmptyPhraseIsNotSaved() = test {
        val vm = edit()
        vm.setHard(true)
        vm.setTask(0, AlarmTask.Typing("   "))
        vm.save("Prayer is better than sleep") {}
        assertThat(env.alarms.alarms.await { it.size == 1 }.single().tasks).containsExactly(AlarmTask.Typing("Prayer is better than sleep"))
    }

    @Test fun theNextRingIsShownAsItIsSet() = test {
        val vm = edit()
        vm.update { it.copy(time = AlarmTime.AtPrayer(AlarmAnchor.ISHA, 0), days = daily) }
        val isha = vm.next.await { it != null && it != at("2026-10-13T23:11") }!!
        assertThat(isha.atZone(env.zone).toLocalDate().toString()).isEqualTo("2026-10-14")
        vm.update { it.copy(time = AlarmTime.Fixed(5)) }
        assertThat(vm.next.await { it == at("2026-10-14T00:05") }).isEqualTo(at("2026-10-14T00:05"))
    }

    @Test fun theDraftSurvivesTheProcess() = test {
        val saved = SavedStateHandle(mapOf("id" to 0L))
        edit(saved = saved).update { it.copy(label = "Half done") }
        assertThat(edit(saved = saved).draft.await { it.label.isNotEmpty() }.label).isEqualTo("Half done")
    }

    @Test fun theFiftyFirstIsRefused() = test {
        repeat(50) { env.alarms.save(work) }
        var closed = 0
        edit().save { closed++ }
        assertThat(messages.current.await { it != null }).isEqualTo(AlarmMessage.TooMany)
        assertThat(closed).isEqualTo(0)
    }

    @Test fun anAlarmThatBecameActiveWhileBeingEditedIsNotChanged() = test {
        val id = save(hard)
        val vm = edit(id)
        vm.draft.await { it.hard }
        ring(id)
        vm.update { it.copy(hard = false) }
        var closed = 0
        vm.save { closed++ }
        assertThat(messages.current.await { it != null }).isEqualTo(AlarmMessage.Locked)
        assertThat(env.alarms.get(id)!!.hard).isTrue()
        vm.delete { closed++ }
        assertThat(env.alarms.get(id)).isNotNull()
        assertThat(closed).isEqualTo(0)
    }

    @Test fun deletingFromTheEditorCanBeUndone() = test {
        val id = save(work)
        val vm = edit(id)
        vm.draft.await { it.label == "Work" }
        vm.delete {}
        assertThat(messages.current.await { it != null }).isInstanceOf(AlarmMessage.Deleted::class.java)
        assertThat(env.alarms.all()).isEmpty()
    }

    @Test fun aTestUsesTheDraft() = test {
        val vm = edit()
        vm.update { it.copy(label = "Trying") }
        vm.test()
        assertThat(file.data.await { it.test != null }.test!!.alarm.label).isEqualTo("Trying")
        assertThat(messages.current.await { it != null }).isEqualTo(AlarmMessage.TestSoon)
        assertThat(env.alarms.all()).isEmpty()
    }

    @Test fun aScannedCodeIsSavedAndPicked() = test {
        val vm = edit()
        vm.setHard(true)
        vm.setTask(0, AlarmTask.Code())
        vm.addCode(0, "Soap", "478")
        val code = vm.codes.await { it.size == 1 }.single()
        assertThat((vm.draft.await { (it.tasks.single() as AlarmTask.Code).codeIds.isNotEmpty() }.tasks.single() as AlarmTask.Code).codeIds).containsExactly(code.id)
        vm.deleteCode(code.id)
        vm.codes.await { it.isEmpty() }
        assertThat((vm.draft.await { (it.tasks.single() as AlarmTask.Code).codeIds.isEmpty() }.tasks.single() as AlarmTask.Code).codeIds).isEmpty()
    }

    // --- More card --------------------------------------------------------------------------------------------

    @Test fun theCardShowsTheNextAlarm() = test {
        val mini = AlarmMiniApp(app, file, env.dayState)
        assertThat(mini.status().first { it != null }!!.text).isEqualTo(uz.sakina.R.string.alarm_status_none)
        save(work)
        val s = mini.status().first { it!!.text == uz.sakina.R.string.alarm_status_next }!!
        assertThat(s.args).containsExactly("07:30", "tomorrow").inOrder()
        assertThat(mini.id).isEqualTo("alarm")
        assertThat(mini.order).isGreaterThan(30) // after Notes
    }
}
