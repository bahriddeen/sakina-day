package so.mindful.data.backup

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.focus.FocusBackup
import so.mindful.focus.FocusEngine
import so.mindful.focus.platform.FocusController
import so.mindful.qazo.QazoBackup
import so.mindful.qazo.QazoBackupData
import so.mindful.qazo.data.QazoLogEntity
import so.mindful.qazo.data.QazoLogKind
import so.mindful.util.MindfulJson
import so.mindful.qazo.QazoPrayer
import so.mindful.qazo.notify.QazoReminders
import so.mindful.testing.TestEnv

@RunWith(AndroidJUnit4::class)
class MiniAppBackupTest {
    private val env = TestEnv()
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val reminders = QazoReminders(context, env.qazo, env.clock)
    private val controller = FocusController(context, env.focus, env.clock)
    private val backup = BackupManager(
        env.db, env.settings, File.createTempFile("snap", ".json").apply { delete() }, env.clock,
        setOf(QazoBackup(env.db, reminders), FocusBackup(env.db, controller)),
    )

    @After fun tearDown() = env.close()

    private suspend fun fajr() = env.qazo.observe().first().counts.single { it.prayer == QazoPrayer.FAJR }

    @Test fun qazoAndPomodoroDataTravelInTheBackupFile() = runBlocking {
        env.qazo.startManual()
        env.qazo.setRemaining(QazoPrayer.FAJR, 40)
        env.qazo.madeUp(QazoPrayer.FAJR, env.now)
        env.qazo.addReminder(21 * 60)
        env.focus.update { t, s -> FocusEngine.start(t, s, env.now, "Read") }
        env.focus.update { t, s -> FocusEngine.finish(t, s, env.now.plus(Duration.ofMinutes(25))) }
        val json = backup.exportJson()

        backup.resetAll()
        assertThat(env.qazo.observe().first().started).isFalse()
        assertThat(env.focus.sessionsSince(env.now.minusSeconds(60)).first()).isEmpty()

        val parsed = backup.parse(json) as BackupParseResult.Valid
        backup.import(parsed.file)
        assertThat(fajr().remaining).isEqualTo(39)
        assertThat(fajr().madeUp).isEqualTo(1)
        assertThat(env.qazo.observeReminders().first().map { it.minuteOfDay }).containsExactly(21 * 60)
        assertThat(env.focus.sessionsSince(env.now.minusSeconds(60)).first().single().label).isEqualTo("Read")
    }

    @Test fun importingAnOlderBackupKeepsTheQazoTracker() = runBlocking {
        val old = (backup.parse(backup.exportJson()) as BackupParseResult.Valid).file.copy(extras = emptyMap())
        env.qazo.startManual()
        env.qazo.setRemaining(QazoPrayer.FAJR, 40)
        backup.import(old)
        assertThat(fajr().remaining).isEqualTo(40)
    }

    @Test fun aDamagedMiniAppSectionIsRejectedBeforeAnythingChanges() = runBlocking {
        env.qazo.startManual()
        val file = (backup.parse(backup.exportJson()) as BackupParseResult.Valid).file
        val qazo = MindfulJson.decodeFromJsonElement(QazoBackupData.serializer(), file.extras.getValue("qazo"))
        val bad = qazo.copy(log = listOf(QazoLogEntity(1, QazoPrayer.FAJR, QazoLogKind.MADE_UP, -5, env.now)))
        val damaged = file.copy(extras = file.extras + ("qazo" to MindfulJson.encodeToJsonElement(QazoBackupData.serializer(), bad)))
        val json = MindfulJson.encodeToString(BackupFile.serializer(), damaged)
        assertThat(backup.parse(json)).isEqualTo(BackupParseResult.Invalid(BackupError.CORRUPT_DATA))
        // The same file with a sound count is accepted, so the rejection above is about the count.
        val sound = file.copy(extras = file.extras + ("qazo" to MindfulJson.encodeToJsonElement(QazoBackupData.serializer(), bad.copy(log = listOf(bad.log.single().copy(count = 1))))))
        assertThat(backup.parse(MindfulJson.encodeToString(BackupFile.serializer(), sound))).isInstanceOf(BackupParseResult.Valid::class.java)
    }
}
