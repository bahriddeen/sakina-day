package uz.sakina.alarm

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Test
import uz.sakina.util.MindfulJson

class AlarmModelTest {
    @Test fun defaultsAreTheOnesInTheDesign() {
        val a = Alarm(time = AlarmTime.Fixed(300))
        assertThat(a.snooze).isTrue()
        assertThat(a.snoozeMin).isEqualTo(9)
        assertThat(a.snoozeLimit).isEqualTo(1)
        assertThat(a.hard).isFalse()
        assertThat(a.checkMin).isEqualTo(5)
        assertThat(a.wayOut).isEqualTo(6)
        assertThat(a.volume).isEqualTo(80)
        assertThat(a.riseSec).isEqualTo(30)
        assertThat(a.vibrate).isTrue()
        assertThat(AlarmTask.Math()).isEqualTo(AlarmTask.Math(MathLevel.MEDIUM, 3))
        assertThat(AlarmTask.Shake()).isEqualTo(AlarmTask.Shake(30, ShakeStrength.NORMAL))
        assertThat(AlarmTask.Steps()).isEqualTo(AlarmTask.Steps(20))
        assertThat(AlarmTask.Memory()).isEqualTo(AlarmTask.Memory(4, 2))
        assertThat(AlarmTask.Typing("x")).isEqualTo(AlarmTask.Typing("x", 1))
    }

    @Test fun hardOnlyWithTasks() {
        val a = Alarm(time = AlarmTime.Fixed(300), hard = true)
        assertThat(a.isHard).isFalse()
        assertThat(a.copy(tasks = listOf(AlarmTask.Shake())).isHard).isTrue()
        assertThat(a.copy(hard = false, tasks = listOf(AlarmTask.Shake())).isHard).isFalse()
    }

    @Test fun valuesOutsideTheLimitsAreBroughtWithinThem() {
        val wild = Alarm(
            time = AlarmTime.AtPrayer(AlarmAnchor.FAJR, -500), days = setOf(0, 1, 8), label = "x".repeat(200), snoozeMin = 99, snoozeLimit = 9,
            checkMin = 4, wayOut = 15, volume = 0, riseSec = 45,
            tasks = listOf(
                AlarmTask.Math(MathLevel.HARD, 50), AlarmTask.Shake(1, ShakeStrength.STRONG), AlarmTask.Steps(5_000), AlarmTask.Memory(9, 9),
            ),
        ).sanitized()
        assertThat(wild.time).isEqualTo(AlarmTime.AtPrayer(AlarmAnchor.FAJR, -120))
        assertThat(wild.days).containsExactly(1)
        assertThat(wild.label).hasLength(60)
        assertThat(wild.snoozeMin).isEqualTo(15)
        assertThat(wild.snoozeLimit).isEqualTo(3)
        assertThat(wild.checkMin).isEqualTo(5)
        assertThat(wild.wayOut).isEqualTo(10)
        assertThat(wild.volume).isEqualTo(10)
        assertThat(wild.riseSec).isEqualTo(30)
        assertThat(wild.tasks).containsExactly(
            AlarmTask.Math(MathLevel.HARD, 10), AlarmTask.Shake(10, ShakeStrength.STRONG), AlarmTask.Steps(100),
        ).inOrder()
        assertThat(wild.copy(wayOut = 1, time = AlarmTime.Fixed(5_000), tasks = listOf(AlarmTask.Memory(9, 9), AlarmTask.Typing("y".repeat(99), 9))).sanitized().run {
            listOf(wayOut, time, tasks)
        }).containsExactly(4, AlarmTime.Fixed(1439), listOf(AlarmTask.Memory(5, 5), AlarmTask.Typing("y".repeat(80), 5))).inOrder()
    }

    @Test fun goodValuesStayAsTheyAre() {
        val a = Alarm(time = AlarmTime.AtPrayer(AlarmAnchor.ISHA, 45), days = setOf(1, 7), label = "Gym", checkMin = 0, wayOut = 4, riseSec = 300)
        assertThat(a.sanitized()).isEqualTo(a)
    }

    @Test fun everyTaskAndTimeSurvivesSaving() {
        val tasks = listOf(
            AlarmTask.Math(MathLevel.EASY, 2), AlarmTask.Shake(40, ShakeStrength.GENTLE), AlarmTask.Code(listOf(3, 4)), AlarmTask.Steps(50),
            AlarmTask.Memory(5, 3), AlarmTask.Typing("Namoz uyqudan yaxşiroq", 2),
        )
        val json = MindfulJson.encodeToString(ListSerializer(AlarmTask.serializer()), tasks)
        assertThat(MindfulJson.decodeFromString(ListSerializer(AlarmTask.serializer()), json)).isEqualTo(tasks)
        for (time in listOf(AlarmTime.Fixed(300), AlarmTime.AtPrayer(AlarmAnchor.LAST_THIRD, -15))) {
            val a = Alarm(id = 7, time = time, tasks = tasks, hard = true, days = setOf(1, 5))
            assertThat(MindfulJson.decodeFromString(Alarm.serializer(), MindfulJson.encodeToString(Alarm.serializer(), a))).isEqualTo(a)
        }
    }

    /** These names are in databases, backups and the copy on people's phones. */
    @Test fun storedNamesNeverChange() {
        assertThat(MindfulJson.encodeToString(AlarmTask.serializer(), AlarmTask.Math())).isEqualTo("""{"type":"math","level":"MEDIUM","count":3}""")
        assertThat(MindfulJson.encodeToString(AlarmTask.serializer(), AlarmTask.Shake())).isEqualTo("""{"type":"shake","count":30,"strength":"NORMAL"}""")
        assertThat(MindfulJson.encodeToString(AlarmTask.serializer(), AlarmTask.Code(listOf(1)))).isEqualTo("""{"type":"code","codeIds":[1]}""")
        assertThat(MindfulJson.encodeToString(AlarmTask.serializer(), AlarmTask.Steps())).isEqualTo("""{"type":"steps","count":20}""")
        assertThat(MindfulJson.encodeToString(AlarmTask.serializer(), AlarmTask.Memory())).isEqualTo("""{"type":"memory","size":4,"rounds":2}""")
        assertThat(MindfulJson.encodeToString(AlarmTask.serializer(), AlarmTask.Typing("a"))).isEqualTo("""{"type":"typing","phrase":"a","times":1}""")
        assertThat(MindfulJson.encodeToString(AlarmTime.serializer(), AlarmTime.Fixed(1))).isEqualTo("""{"type":"fixed","minuteOfDay":1}""")
        assertThat(MindfulJson.encodeToString(AlarmTime.serializer(), AlarmTime.AtPrayer(AlarmAnchor.FAJR, -20)))
            .isEqualTo("""{"type":"prayer","anchor":"FAJR","offsetMin":-20}""")
        assertThat(AlarmAnchor.entries.map { it.name }).containsExactly("FAJR", "SUNRISE", "DHUHR", "ASR", "MAGHRIB", "ISHA", "LAST_THIRD").inOrder()
    }
}
