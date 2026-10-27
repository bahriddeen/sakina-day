package uz.sakina.data.backup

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
import uz.sakina.focus.FocusBackup
import uz.sakina.focus.FocusEngine
import uz.sakina.focus.platform.FocusController
import uz.sakina.qazo.QazoBackup
import uz.sakina.qazo.QazoBackupData
import uz.sakina.qazo.data.QazoLogEntity
import uz.sakina.qazo.data.QazoLogKind
import uz.sakina.util.MindfulJson
import uz.sakina.qazo.QazoPrayer
import uz.sakina.qazo.notify.QazoReminders
import uz.sakina.testing.TestEnv

@RunWith(AndroidJUnit4::class)
class MiniAppBackupTest {
    private val env = TestEnv()
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val reminders = QazoReminders(context, env.qazo, env.clock, env.dayState, env.settings)
    private val controller = FocusController(context, env.focus, env.clock, env.dayState, env.settings)
    private val backup = BackupManager(
        env.db, env.settings, File.createTempFile("snap", ".json").apply { delete() }, env.clock,
        setOf(QazoBackup(env.db, reminders), FocusBackup(env.db, controller), uz.sakina.notes.NotesBackup(env.db, env.notebook.files)),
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

    @Test fun goalsAndLengthsFromAFileStayInTheRangesTheAppAllows(): Unit = runBlocking {
        env.qazo.startManual()
        env.focus.saveSettings(uz.sakina.focus.FocusSettings())
        val file = (backup.parse(backup.exportJson()) as BackupParseResult.Valid).file
        val qazo = MindfulJson.decodeFromJsonElement(QazoBackupData.serializer(), file.extras.getValue("qazo"))
        val focus = MindfulJson.decodeFromJsonElement(uz.sakina.focus.FocusBackupData.serializer(), file.extras.getValue("focus"))
        // Values the app never saves (its steppers stop at 1); a goal of 0 made the More cards divide by zero.
        val odd = file.copy(
            extras = file.extras +
                ("qazo" to MindfulJson.encodeToJsonElement(QazoBackupData.serializer(), qazo.copy(profile = qazo.profile!!.copy(dailyGoal = 0)))) +
                ("focus" to MindfulJson.encodeToJsonElement(
                    uz.sakina.focus.FocusBackupData.serializer(),
                    focus.copy(settings = focus.settings!!.copy(focusMin = 0, shortBreakMin = 0, longBreakMin = 999, roundsUntilLongBreak = 0, dailyGoal = 0)),
                )),
        )
        backup.import((backup.parse(MindfulJson.encodeToString(BackupFile.serializer(), odd)) as BackupParseResult.Valid).file)
        assertThat(env.qazo.observe().first().profile.dailyGoal).isEqualTo(1)
        assertThat(env.focus.currentSettings())
            .isEqualTo(uz.sakina.focus.FocusSettings(focusMin = 1, shortBreakMin = 1, longBreakMin = 180, roundsUntilLongBreak = 1, dailyGoal = 1))
    }

    @Test fun notesTheirFoldersFilesAndLockedNotesTravelInTheBackupFile(): Unit = runBlocking {
        val repo = env.notebook
        val folder = repo.createFolder("Trips", null, "emoji:✈️", "sky")
        val pic = repo.files.file(repo.files.newId("jpg")).apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val doc = uz.sakina.notes.doc.NoteDoc(listOf(
            uz.sakina.notes.doc.Block(1, uz.sakina.notes.doc.BlockType.TITLE, "Samarkand"),
            uz.sakina.notes.doc.Block(2, uz.sakina.notes.doc.BlockType.IMAGE, attachment = uz.sakina.notes.doc.Attachment(pic.name, uz.sakina.notes.doc.AttachmentKind.IMAGE)),
        ))
        repo.createNote(doc, folder)
        val secret = repo.createNote(uz.sakina.notes.doc.NoteDoc.ofText("Diary\ndear diary"), null)
        // A note locked in an early build comes back from a backup as an ordinary note.
        env.db.notesDao().updateNote(repo.note(secret)!!.copy(locked = true, preview = "", plain = ""))
        val json = backup.exportJson()

        backup.resetAll()
        assertThat(repo.rows.first()).isEmpty()
        assertThat(pic.exists()).isFalse()

        backup.import((backup.parse(json) as BackupParseResult.Valid).file)
        assertThat(repo.folders.first().single().iconKey).isEqualTo("emoji:✈️")
        assertThat(repo.rows.first().map { it.title }).containsExactly("Samarkand", "Diary")
        assertThat(pic.readBytes()).isEqualTo(byteArrayOf(1, 2, 3))
        assertThat(repo.note(secret)!!.locked).isFalse()
        assertThat(repo.note(secret)!!.preview).isEqualTo("dear diary")
    }

    @Test fun aNotesSectionWithAPathForAFileNameIsRejected(): Unit = runBlocking {
        val file = (backup.parse(backup.exportJson()) as BackupParseResult.Valid).file
        val bad = uz.sakina.notes.NotesBackupData(files = mapOf("../../databases/mindful.db" to "AAAA"))
        val damaged = file.copy(extras = file.extras + ("notes" to MindfulJson.encodeToJsonElement(uz.sakina.notes.NotesBackupData.serializer(), bad)))
        assertThat(backup.parse(MindfulJson.encodeToString(BackupFile.serializer(), damaged))).isEqualTo(BackupParseResult.Invalid(BackupError.CORRUPT_DATA))
    }
}
