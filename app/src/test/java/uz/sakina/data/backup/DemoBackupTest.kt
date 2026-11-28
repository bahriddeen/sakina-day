package uz.sakina.data.backup

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.testing.TestEnv
import uz.sakina.util.MindfulJson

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
        val done = env.planner.observeAllDone().first().map { uz.sakina.planner.DoneOccurrence(it.activityId, it.date, it.doneMinutes) }
        val today = java.time.LocalDate.of(2026, 10, 13)
        val m30 = uz.sakina.planner.StatsCalculator.compute(uz.sakina.planner.StatsWindow.MONTH, today, activities, done)
        assertThat(m30.sessions).isEqualTo(217)
        assertThat(m30.minutes).isEqualTo(9625)
        assertThat(m30.dailyAverage).isEqualTo(320)
        val q90 = uz.sakina.planner.StatsCalculator.compute(uz.sakina.planner.StatsWindow.QUARTER, today, activities, done)
        assertThat(q90.sessions).isEqualTo(451)
        assertThat(q90.minutes).isEqualTo(19085)
        assertThat(q90.dailyAverage).isEqualTo(19085 / 61) // tracking began 61 days ago, not 90
    }

    /** docs/demo/sakina-day-demo.json (made by DemoDataGenerator) imports with every mini-app's data. */
    @Test fun sakinaDayDemoImportsWithMiniApps(): Unit = runBlocking {
        val json = listOf(File("../docs/demo/sakina-day-demo.json"), File("docs/demo/sakina-day-demo.json")).first { it.exists() }.readText()
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val miniApps = setOf(
            uz.sakina.qazo.QazoBackup(env.db, uz.sakina.qazo.notify.QazoReminders(context, env.qazo, env.clock, env.dayState, env.settings)),
            uz.sakina.focus.FocusBackup(env.db, uz.sakina.focus.platform.FocusController(context, env.focus, env.clock, env.dayState, env.settings)),
            uz.sakina.notes.NotesBackup(env.db, env.notebook.files),
        )
        val backup = BackupManager(env.db, env.settings, File.createTempFile("snap", ".json").apply { delete() }, env.clock, miniApps)
        val parsed = backup.parse(json)
        assertThat(parsed).isInstanceOf(BackupParseResult.Valid::class.java)
        backup.import((parsed as BackupParseResult.Valid).file)
        assertThat(env.planner.observeActivities().first()).hasSize(21)
        assertThat(env.books.observeBooks().first()).hasSize(4)
        assertThat(env.settings.current().city).isEqualTo("Andijon")
        assertThat(env.notebook.rows.first()).hasSize(7)
        assertThat(env.qazo.observe().first().started).isTrue()
    }

    /** Every table and every mini-app section of the demo comes back out of an export as it went in. */
    @Test fun sakinaDayDemoSurvivesExportAndImportFieldByField(): Unit = runBlocking {
        val json = listOf(File("../docs/demo/sakina-day-demo.json"), File("docs/demo/sakina-day-demo.json")).first { it.exists() }.readText()
        val first = withMiniApps(env)
        first.import((first.parse(json) as BackupParseResult.Valid).file)
        val exported = first.exportJson()

        val differences = mutableListOf<String>()
        compare("", MindfulJson.parseToJsonElement(json), MindfulJson.parseToJsonElement(exported), differences)
        assertThat(differences).isEmpty()

        // And again from the export into a fresh phone: byte for byte.
        val other = TestEnv()
        try {
            val second = withMiniApps(other)
            second.import((second.parse(exported) as BackupParseResult.Valid).file)
            assertThat(second.exportJson()).isEqualTo(exported)
        } finally {
            other.close()
        }
    }

    private fun withMiniApps(env: TestEnv): BackupManager {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val miniApps = setOf(
            uz.sakina.qazo.QazoBackup(env.db, uz.sakina.qazo.notify.QazoReminders(context, env.qazo, env.clock, env.dayState, env.settings)),
            uz.sakina.focus.FocusBackup(env.db, uz.sakina.focus.platform.FocusController(context, env.focus, env.clock, env.dayState, env.settings)),
            uz.sakina.notes.NotesBackup(env.db, env.notebook.files),
        )
        return BackupManager(env.db, env.settings, File.createTempFile("snap", ".json").apply { delete() }, env.clock, miniApps)
    }

    /** Fields added after the demo was made; an export writes them with their defaults. */
    private val addedSince = setOf("trackHabit", "todayShortcuts", "appIcon", "onboardingDone", "duha", "tahajjud")

    private fun compare(path: String, want: JsonElement?, got: JsonElement?, out: MutableList<String>) {
        when {
            path == ".exportedAt" -> Unit
            want is JsonObject && got is JsonObject -> {
                for (k in want.keys) compare("$path.$k", want[k], got[k], out)
                for (k in got.keys - want.keys) if (k !in addedSince) out += "$path.$k only in the export"
            }
            want is JsonArray && got is JsonArray -> {
                if (want.size != got.size) out += "$path: ${want.size} items, export has ${got.size}"
                for (i in 0 until minOf(want.size, got.size)) compare("$path[$i]", want[i], got[i], out)
            }
            want != got -> out += "$path: $want, export has $got"
        }
    }
}
