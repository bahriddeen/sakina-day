package uz.sakina.alarm.platform

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.Occurrence
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingState

@RunWith(AndroidJUnit4::class)
class RingFileTest {
    private val dir: File = Files.createTempDirectory("ring").toFile()
    private val path = File(dir, "alarm/ring.json")
    private val now: Instant = Instant.ofEpochMilli(1_790_000_000_000)

    @After fun tearDown() { dir.deleteRecursively() }

    private val alarm = Alarm(id = 3, time = AlarmTime.Fixed(300), hard = true, tasks = listOf(AlarmTask.Code(listOf(7)), AlarmTask.Typing("a b")), since = now)
    private val full = RingData(
        alarms = listOf(RingAlarm(alarm, mapOf(7L to "478"), listOf(Occurrence(LocalDate.parse("2026-10-14"), now)))),
        state = RingEngine.fire(RingState(), alarm, mapOf(7L to "478"), now, now),
        handled = mapOf(3L to Occurrence(LocalDate.parse("2026-10-13"), now)),
        turnOff = setOf(4L), language = "uz", codeNames = mapOf(7L to "Soap"), savedVolume = 5, boot = 12, armed = setOf(1, 2), test = RingAlarm(alarm),
    )

    @Test fun startsEmpty() = assertThat(RingFile(path).data.value).isEqualTo(RingData())

    @Test fun everythingIsThereAfterARestart() = runBlocking {
        RingFile(path).update { full }
        assertThat(RingFile(path).data.value).isEqualTo(full)
    }

    @Test fun aDamagedFileStartsEmptyAndCanBeWrittenAgain() = runBlocking {
        for (bad in listOf("", "{", "[]", "null", "{\"alarms\":5}", "\u0000\u0000")) {
            path.parentFile!!.mkdirs()
            path.writeText(bad)
            val file = RingFile(path)
            assertThat(file.data.value).isEqualTo(RingData())
            file.update { full }
            assertThat(RingFile(path).data.value).isEqualTo(full)
        }
    }

    /** One alarm this version can't read (a task or anchor from a newer one) must not silence the others. */
    @Test fun oneUnreadableAlarmDoesNotLoseTheOthers() = runBlocking {
        RingFile(path).update { full.copy(alarms = full.alarms + RingAlarm(alarm.copy(id = 9))) }
        path.writeText(path.readText().replaceFirst("\"type\":\"typing\"", "\"type\":\"juggle\""))
        val read = RingFile(path).data.value
        assertThat(read.alarms.map { it.alarm.id }).containsExactly(9L)
        assertThat(read.language).isEqualTo("uz")
        assertThat(read.handled).isEqualTo(full.handled)
    }

    @Test fun anUnreadableRunningAlarmDoesNotLoseTheRest() = runBlocking {
        RingFile(path).update { full }
        path.writeText(path.readText().replace("\"phase\":\"RINGING\"", "\"phase\":\"DANCING\""))
        val read = RingFile(path).data.value
        assertThat(read.state.sessions).isEmpty()
        assertThat(read.alarms).isEqualTo(full.alarms)
    }

    @Test fun nothingIsWrittenWhenNothingChanges() = runBlocking {
        val file = RingFile(path)
        file.update { full }
        path.setLastModified(1_000)
        file.update { it.copy() }
        assertThat(path.lastModified()).isEqualTo(1_000)
    }

    /** A power-off while writing leaves the version before. */
    @Test fun aHalfWrittenFileIsNotUsed() = runBlocking {
        RingFile(path).update { full }
        File(path.parentFile, "ring.json.new").writeText("{\"alarms\":[")
        assertThat(RingFile(path).data.value).isEqualTo(full)
    }
}
