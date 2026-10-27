package uz.sakina.ui.settings

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.backup.BackupManager
import uz.sakina.data.backup.BackupParseResult
import uz.sakina.data.db.NoteOwner
import uz.sakina.notes.NotesBackup
import uz.sakina.notes.doc.NoteDoc
import uz.sakina.testing.TestEnv
import uz.sakina.ui.theme.MindfulTheme

/** "Replace your data with this backup?" says what the file holds. */
@RunWith(AndroidJUnit4::class)
class ImportDialogTest {
    @get:Rule val compose = createComposeRule()
    private val env = TestEnv()

    @After fun tearDown() = env.close()

    @Test fun dayNotesAndTheNotesAppAreCountedApart() {
        val file = runBlocking {
            env.notes.save(NoteOwner.HABIT, 1, java.time.LocalDate.of(2026, 10, 13), "Felt strong", env.now)
            val repo = env.notebook
            repo.createNote(NoteDoc.ofText("Trip\nSamarkand"), null)
            repo.createNote(NoteDoc.ofText("Shopping\nbread"), null)
            val old = repo.createNote(NoteDoc.ofText("Old\nidea"), null)
            repo.trash(listOf(old))
            val backup = BackupManager(env.db, env.settings, File.createTempFile("snap", ".json").apply { delete() }, env.clock, setOf(NotesBackup(env.db, repo.files)))
            (backup.parse(backup.exportJson()) as BackupParseResult.Valid).file
        }
        compose.setContent { MindfulTheme { ImportConfirmDialog(file, env.zone, {}, {}) } }
        // The habit's day note is a day note; the Notes app's two notes (Recently Deleted left out) are notes.
        compose.onNodeWithText("1 day note", substring = true).assertExists()
        compose.onNodeWithText("2 notes", substring = true).assertExists()
    }
}
