package so.mindful.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.testing.TestEnv

/** docs/demo/mindful-demo-backup.json must stay importable by the app. */
@RunWith(AndroidJUnit4::class)
class DemoBackupTest {
    private val env = TestEnv()

    @After fun tearDown() = env.close()

    @Test fun demoFileImportsCleanly() = runBlocking {
        val json = listOf(File("../docs/demo/mindful-demo-backup.json"), File("docs/demo/mindful-demo-backup.json")).first { it.exists() }.readText()
        val backup = BackupManager(env.db, env.settings, File.createTempFile("snap", ".json").apply { delete() }, env.clock, emptySet())
        val parsed = backup.parse(json)
        assertThat(parsed).isInstanceOf(BackupParseResult.Valid::class.java)
        backup.import((parsed as BackupParseResult.Valid).file)
        assertThat(env.planner.observeActivities().first()).hasSize(21)
        assertThat(env.books.observeBooks().first()).hasSize(5)
        assertThat(env.settings.current().city).isEqualTo("Andijon")

        // Statistics on the demo data match an independent recomputation (scripted in Python).
        val activities = env.planner.observeActivities().first().associateBy { it.id }
        val done = env.planner.observeAllDone().first().map { so.mindful.planner.DoneOccurrence(it.activityId, it.date, it.doneMinutes) }
        val today = java.time.LocalDate.of(2026, 10, 13)
        val m30 = so.mindful.planner.StatsCalculator.compute(so.mindful.planner.StatsWindow.MONTH, today, activities, done)
        assertThat(m30.sessions).isEqualTo(217)
        assertThat(m30.minutes).isEqualTo(9625)
        assertThat(m30.dailyAverage).isEqualTo(320)
        val q90 = so.mindful.planner.StatsCalculator.compute(so.mindful.planner.StatsWindow.QUARTER, today, activities, done)
        assertThat(q90.sessions).isEqualTo(451)
        assertThat(q90.minutes).isEqualTo(19085)
        assertThat(q90.dailyAverage).isEqualTo(19085 / 61) // tracking began 61 days ago, not 90
    }
}
