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
        val backup = BackupManager(env.db, env.settings, File.createTempFile("snap", ".json").apply { delete() }, env.clock)
        val parsed = backup.parse(json)
        assertThat(parsed).isInstanceOf(BackupParseResult.Valid::class.java)
        backup.import((parsed as BackupParseResult.Valid).file)
        assertThat(env.planner.observeActivities().first()).hasSize(21)
        assertThat(env.books.observeBooks().first()).hasSize(5)
        assertThat(env.settings.current().city).isEqualTo("Andijon")
    }
}
