package uz.sakina.alarm.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.testing.TestEnv
import uz.sakina.util.MindfulJson

@RunWith(AndroidJUnit4::class)
class AlarmBackupTest {
    private val env = TestEnv()
    private var rearmed = 0
    private val backup = AlarmBackup(env.db, env.alarms) { rearmed++ }

    @After fun tearDown() = env.close()

    private val fajr = Alarm(time = AlarmTime.AtPrayer(AlarmAnchor.FAJR, -20), days = (1..7).toSet(), label = "Fajr", hard = true)

    private fun json(text: String) = MindfulJson.parseToJsonElement(text)

    @Test fun theKeyNeverChanges() = assertThat(backup.key).isEqualTo("alarm")

    @Test fun alarmsAndCodesComeBack() = runBlocking {
        val soap = env.alarms.addCode("Soap", "4780000000014")!!
        val id = env.alarms.save(fajr.copy(tasks = listOf(AlarmTask.Code(listOf(soap)))))!!
        val before = env.alarms.get(id)
        val file = backup.export()
        assertThat(backup.isValid(file)).isTrue()

        env.alarms.delete(id)
        env.alarms.deleteCode(soap)
        env.alarms.save(fajr.copy(label = "made after the backup"))
        backup.restore(file)
        backup.afterRestore()

        assertThat(env.alarms.all()).containsExactly(before)
        assertThat(env.alarms.codes.first().single()).isEqualTo(AlarmCode(soap, "Soap", "4780000000014"))
        assertThat(rearmed).isEqualTo(1)
    }

    @Test fun nullClearsEverything() = runBlocking {
        env.alarms.addCode("Soap", "1")
        env.alarms.save(fajr)
        backup.restore(null)
        assertThat(env.alarms.all()).isEmpty()
        assertThat(env.alarms.codes.first()).isEmpty()
    }

    @Test fun damagedFilesAreRefused() {
        for (bad in listOf(
            """{"alarms":[{"id":1}]}""",
            """{"alarms":[{"id":1,"time":{"type":"fixed","minuteOfDay":1500}}]}""",
            """{"alarms":[{"id":1,"time":{"type":"prayer","anchor":"NOON","offsetMin":0}}]}""",
            """{"alarms":[{"id":1,"time":{"type":"fixed","minuteOfDay":1}},{"id":1,"time":{"type":"fixed","minuteOfDay":2}}]}""",
            """{"codes":[{"id":1,"name":"a","value":""}]}""",
            """{"codes":[{"id":1,"name":"a","value":"1"},{"id":1,"name":"b","value":"2"}]}""",
            """{"codes":[{"id":1,"name":"a","value":"1"},{"id":2,"name":"b","value":"1"}]}""",
            """[]""",
        )) assertThat(backup.isValid(json(bad))).isFalse()
    }

    @Test fun anEmptyOrNewerFileIsFine() = runBlocking {
        assertThat(backup.isValid(json("{}"))).isTrue()
        val newer = json("""{"alarms":[{"id":1,"time":{"type":"fixed","minuteOfDay":300},"colour":"red","wayOut":15}],"wakes":[]}""")
        assertThat(backup.isValid(newer)).isTrue()
        backup.restore(newer)
        assertThat(env.alarms.all().single().wayOut).isEqualTo(10)
    }

    @Test fun onlyTheFirstFiftyOfATamperedFile() = runBlocking {
        val many = (1..60).joinToString(",") { """{"id":$it,"time":{"type":"fixed","minuteOfDay":$it}}""" }
        backup.restore(json("""{"alarms":[$many]}"""))
        assertThat(env.alarms.all()).hasSize(50)
    }

    // --- Through Settings › Export, Import and Reset -----------------------------------------------------------

    private val manager = uz.sakina.data.backup.BackupManager(
        env.db, env.settings, java.io.File.createTempFile("snap", ".json").apply { delete() }, env.clock, setOf(backup),
    )
    private fun parsed(json: String) = (manager.parse(json) as uz.sakina.data.backup.BackupParseResult.Valid).file

    @Test fun resetClearsThemAndUndoBringsThemBack() = runBlocking {
        val id = env.alarms.save(fajr)!!
        manager.resetAll()
        assertThat(env.alarms.all()).isEmpty()
        assertThat(manager.undoLast()).isTrue()
        assertThat(env.alarms.get(id)!!.label).isEqualTo("Fajr")
    }

    /** Files from before the Alarm existed. */
    @Test fun importingAnOlderFileKeepsTheAlarms() = runBlocking {
        val old = parsed(manager.exportJson()).copy(extras = emptyMap())
        val id = env.alarms.save(fajr)!!
        manager.import(old)
        assertThat(env.alarms.get(id)).isNotNull()
        assertThat(rearmed).isEqualTo(1)
    }
}
