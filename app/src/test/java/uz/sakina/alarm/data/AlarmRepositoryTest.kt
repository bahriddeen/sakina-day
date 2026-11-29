package uz.sakina.alarm.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmLimits
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.MathLevel
import uz.sakina.alarm.ShakeStrength
import uz.sakina.testing.TestEnv

@RunWith(AndroidJUnit4::class)
class AlarmRepositoryTest {
    private val env = TestEnv()
    private val repo = env.alarms

    @After fun tearDown() = env.close()

    private val full = Alarm(
        enabled = false, time = AlarmTime.AtPrayer(AlarmAnchor.LAST_THIRD, -15), days = setOf(1, 5, 7), label = "Tahajjud", sound = "adhan:MISHARI_RASHID",
        snooze = false, snoozeMin = 4, snoozeLimit = 3, hard = true,
        tasks = listOf(AlarmTask.Math(MathLevel.HARD, 2), AlarmTask.Code(listOf(1)), AlarmTask.Shake(50, ShakeStrength.STRONG)),
        checkMin = 10, wayOut = 8, volume = 55, riseSec = 300, vibrate = false, since = Instant.ofEpochMilli(1_700_000_000_123),
    )

    @Test fun everyFieldIsKept() = runBlocking {
        val id = repo.save(full)!!
        assertThat(repo.get(id)).isEqualTo(full.copy(id = id))
        val fixed = full.copy(time = AlarmTime.Fixed(0), days = emptySet(), enabled = true)
        val second = repo.save(fixed)!!
        assertThat(repo.get(second)).isEqualTo(fixed.copy(id = second))
        assertThat(repo.alarms.first().map { it.id }).containsExactly(id, second)
        Unit
    }

    @Test fun savingAgainChangesTheSameAlarm() = runBlocking {
        val id = repo.save(full)!!
        assertThat(repo.save(full.copy(id = id, label = "Night"))).isEqualTo(id)
        assertThat(repo.all().single().label).isEqualTo("Night")
    }

    @Test fun savingBringsValuesWithinTheLimits() = runBlocking {
        val id = repo.save(full.copy(wayOut = 15))!!
        assertThat(repo.get(id)!!.wayOut).isEqualTo(10)
    }

    @Test fun switchingOnStartsFromNow() = runBlocking {
        val id = repo.save(full)!!
        val now = Instant.ofEpochMilli(1_800_000_000_000)
        repo.setEnabled(id, true, now)
        assertThat(repo.get(id)).isEqualTo(full.copy(id = id, enabled = true, since = now))
        repo.setEnabled(id, false, now.plusSeconds(5))
        assertThat(repo.get(id)!!.since).isEqualTo(now) // switching off leaves it
    }

    @Test fun deletingReturnsItSoItCanBePutBack() = runBlocking {
        val id = repo.save(full)!!
        val gone = repo.delete(id)
        assertThat(gone).isEqualTo(full.copy(id = id))
        assertThat(repo.all()).isEmpty()
        assertThat(repo.delete(id)).isNull()
        repo.save(gone!!)
        assertThat(repo.get(id)).isEqualTo(gone)
    }

    @Test fun anUnreadableOrUnknownTaskIsLeftOutAndTheRestStay() = runBlocking {
        val id = repo.save(full)!!
        val db = env.db.openHelper.writableDatabase
        db.execSQL("UPDATE alarm SET tasks = '[{\"type\":\"juggle\",\"balls\":3},{\"type\":\"steps\",\"count\":40}]'")
        assertThat(repo.get(id)!!.tasks).containsExactly(AlarmTask.Steps(40))
        db.execSQL("UPDATE alarm SET tasks = 'not json'")
        assertThat(repo.get(id)!!.tasks).isEmpty()
        assertThat(repo.get(id)!!.isHard).isFalse()
        db.execSQL("UPDATE alarm SET anchor = 'NOON'")
        assertThat(repo.all()).isEmpty() // an alarm for a time this version doesn't know can't ring, and must not crash
    }

    @Test fun aValueOutsideTheLimitsIsBroughtWithinThemOnRead() = runBlocking {
        val id = repo.save(full)!!
        env.db.openHelper.writableDatabase.execSQL("UPDATE alarm SET wayOut = 99")
        assertThat(repo.get(id)!!.wayOut).isEqualTo(10)
    }

    @Test fun atMostFiftyAlarms() = runBlocking {
        repeat(AlarmLimits.ALARMS) { assertThat(repo.save(full)).isNotNull() }
        assertThat(repo.save(full)).isNull()
        assertThat(repo.all()).hasSize(50)
        val first = repo.all().first()
        assertThat(repo.save(first.copy(label = "still editable"))).isEqualTo(first.id)
    }

    @Test fun codes() = runBlocking {
        val soap = repo.addCode("Bathroom soap", "4780000000014")!!
        repo.renameCode(soap, "Soap")
        assertThat(repo.codes.first()).containsExactly(AlarmCode(soap, "Soap", "4780000000014"))
        assertThat(repo.allCodes()).isEqualTo(mapOf(soap to "4780000000014"))
    }

    @Test fun scanningTheSameCodeAgainIsTheSameCode() = runBlocking {
        val soap = repo.addCode("Soap", "4780000000014")
        assertThat(repo.addCode("Other", "4780000000014")).isEqualTo(soap)
        assertThat(repo.codes.first().single().name).isEqualTo("Soap")
    }

    @Test fun deletingACodeTakesItOutOfTheTasksThatUseIt() = runBlocking {
        val soap = repo.addCode("Soap", "1")!!
        val door = repo.addCode("Door", "2")!!
        val both = repo.save(full.copy(tasks = listOf(AlarmTask.Code(listOf(soap, door)))))!!
        val one = repo.save(full.copy(tasks = listOf(AlarmTask.Steps(), AlarmTask.Code(listOf(soap)))))!!
        repo.save(full.copy(tasks = listOf(AlarmTask.Code(listOf(door)))))
        assertThat(repo.alarmsUsing(soap).map { it.id }).containsExactly(both, one)
        repo.deleteCode(soap)
        assertThat(repo.codes.first().map { it.id }).containsExactly(door)
        assertThat(repo.get(both)!!.tasks).containsExactly(AlarmTask.Code(listOf(door)))
        // Left with no code, the task stays: it becomes math when it rings, so the alarm stays hard.
        assertThat(repo.get(one)!!.tasks).containsExactly(AlarmTask.Steps(), AlarmTask.Code(emptyList())).inOrder()
    }

    @Test fun atMostFiftyCodes() = runBlocking {
        repeat(AlarmLimits.CODES) { assertThat(repo.addCode("c$it", "$it")).isNotNull() }
        assertThat(repo.addCode("one more", "x")).isNull()
        assertThat(repo.addCode("known", "3")).isNotNull()
        Unit
    }
}
