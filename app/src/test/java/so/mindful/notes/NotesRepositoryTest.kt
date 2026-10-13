package so.mindful.notes

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.time.Duration
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.notes.data.LockError
import so.mindful.notes.data.LockException
import so.mindful.notes.data.NotesRepository
import so.mindful.notes.doc.Attachment
import so.mindful.notes.doc.AttachmentKind
import so.mindful.notes.doc.Block
import so.mindful.notes.doc.BlockType
import so.mindful.notes.doc.NoteDoc
import so.mindful.testing.TestEnv

@RunWith(AndroidJUnit4::class)
class NotesRepositoryTest {
    private val env = TestEnv()
    private val repo = env.notebook

    @After fun tearDown() = env.close()

    private fun doc(vararg lines: String) = NoteDoc.ofText(lines.joinToString("\n"))

    @Test fun savingKeepsTitlePreviewAndSearchText(): Unit = runBlocking {
        val id = repo.createNote(doc("Groceries", "Milk", "Bread"), folderId = null)
        val row = repo.rows.first().single()
        assertThat(row.title).isEqualTo("Groceries")
        assertThat(row.preview).isEqualTo("Milk")
        repo.saveNote(id, doc("Groceries", "Eggs"))
        assertThat(repo.rows.first().single().preview).isEqualTo("Eggs")
        assertThat(repo.search("egg").first().map { it.id }).containsExactly(id)
        assertThat(repo.search("100%").first()).isEmpty()
    }

    @Test fun savingTheSameContentDoesNotTouchTheEditDate(): Unit = runBlocking {
        val id = repo.createNote(doc("A"), folderId = null)
        val before = repo.note(id)!!
        repo.saveNote(id, doc("A"))
        assertThat(repo.note(id)).isEqualTo(before)
    }

    @Test fun siblingFolderNamesMustDiffer(): Unit = runBlocking {
        val work = repo.createFolder("Work", null, null, null)
        assertThat(repo.nameTaken(" work ", null)).isTrue()
        assertThat(repo.nameTaken("Work", work)).isFalse() // a subfolder may share its parent's name
        assertThat(repo.nameTaken("Work", null, exceptId = work)).isFalse()
    }

    @Test fun aFolderCannotMoveIntoItsOwnSubfolder(): Unit = runBlocking {
        val a = repo.createFolder("A", null, null, null)
        val b = repo.createFolder("B", a, null, null)
        assertThat(repo.moveFolder(a, b)).isFalse()
        assertThat(repo.moveFolder(a, a)).isFalse()
        val c = repo.createFolder("C", null, null, null)
        assertThat(repo.moveFolder(c, b)).isTrue()
        assertThat(repo.folders.first().single { it.id == c }.parentId).isEqualTo(b)
    }

    @Test fun deletingAFolderTrashesItsSubfoldersAndNotesAndRecoveringBringsThemBack(): Unit = runBlocking {
        val a = repo.createFolder("A", null, null, null)
        val b = repo.createFolder("B", a, null, null)
        val inA = repo.createNote(doc("in a"), a)
        val inB = repo.createNote(doc("in b"), b)
        val loose = repo.createNote(doc("loose"), null)
        repo.trash(listOf(inA)) // already deleted on its own before the folder: stays deleted
        repo.deleteFolder(a)
        assertThat(repo.folders.first()).isEmpty()
        assertThat(repo.rows.first().map { it.id }).containsExactly(loose)
        repo.recoverFolder(a)
        assertThat(repo.folders.first().map { it.id }).containsExactly(a, b)
        assertThat(repo.rows.first().map { it.id }).containsExactly(loose, inB)
    }

    @Test fun aRecoveredNoteWhoseFolderIsGoneHasNoFolder(): Unit = runBlocking {
        val a = repo.createFolder("A", null, null, null)
        val n = repo.createNote(doc("x"), a)
        repo.trash(listOf(n))
        repo.deleteFolderForever(a)
        // The note was trashed before the folder, so it survives; recovered, it has nowhere to go but the top.
        repo.recover(listOf(n))
        assertThat(repo.rows.first().single().folderId).isNull()
    }

    @Test fun recentlyDeletedEmptiesAfterThirtyDays(): Unit = runBlocking {
        val n = repo.createNote(doc("old"), null)
        repo.trash(listOf(n))
        val later = so.mindful.notes.data.NotesRepository(env.db, java.time.Clock.offset(env.clock, Duration.ofDays(31)), repo.files)
        later.purgeExpired()
        assertThat(repo.deletedRows.first()).isEmpty()
    }

    @Test fun deletingForeverRemovesTheAttachmentFiles(): Unit = runBlocking {
        val file = repo.files.file(repo.files.newId("jpg")).apply { writeText("x") }
        val d = NoteDoc(listOf(Block(1, BlockType.TITLE, "Pic"), Block(2, BlockType.IMAGE, attachment = Attachment(file.name, AttachmentKind.IMAGE))))
        val n = repo.createNote(d, null)
        assertThat(repo.rows.first().single().thumb).isEqualTo(file.name)
        repo.trash(listOf(n))
        assertThat(file.exists()).isTrue()
        repo.emptyTrash()
        assertThat(file.exists()).isFalse()
    }

    @Test fun duplicateCopiesTheContentAndItsFiles(): Unit = runBlocking {
        val file = repo.files.file(repo.files.newId("m4a")).apply { writeText("audio") }
        val d = NoteDoc(listOf(Block(1, BlockType.TITLE, "Talk"), Block(2, BlockType.AUDIO, attachment = Attachment(file.name, AttachmentKind.AUDIO, "Rec"))))
        val n = repo.createNote(d, null)
        repo.setPinned(listOf(n), true)
        val copy = repo.duplicate(n)!!
        val copied = repo.docOf(repo.note(copy)!!)!!
        val copiedFile = copied.attachments.single().id
        assertThat(copiedFile).isNotEqualTo(file.name)
        assertThat(repo.files.file(copiedFile).readText()).isEqualTo("audio")
        assertThat(repo.note(copy)!!.pinned).isFalse()
    }

    @Test fun movingAQuickNoteIntoAFolderMakesItAnOrdinaryNote(): Unit = runBlocking {
        val n = repo.createNote(doc("Quick"), null, quick = true)
        assertThat(repo.note(n)!!.quick).isTrue()
        val f = repo.createFolder("F", null, null, null)
        repo.moveNotes(listOf(n), f)
        assertThat(repo.note(n)!!.quick).isFalse()
        assertThat(repo.note(n)!!.folderId).isEqualTo(f)
    }

    @Test fun aLockedNoteKeepsOnlyItsTitleReadable(): Unit = runBlocking {
        val key = repo.setPassword("secret1").getOrThrow()
        val n = repo.createNote(doc("Bank", "PIN 4321"), null)
        repo.lockNote(n, key)
        val stored = repo.note(n)!!
        assertThat(stored.title).isEqualTo("Bank")
        assertThat(stored.body + stored.plain + stored.preview).doesNotContain("4321")
        assertThat(stored.sealed).doesNotContain("4321")
        assertThat(repo.search("4321").first()).isEmpty()
        assertThat(repo.docOf(stored)).isNull()
        assertThat(repo.docOf(stored, key)!!.blocks[1].text).isEqualTo("PIN 4321")
        // Edits stay sealed.
        repo.saveNote(n, doc("Bank", "PIN 9999"), key)
        assertThat(repo.note(n)!!.sealed).doesNotContain("9999")
        assertThat(repo.docOf(repo.note(n)!!, key)!!.blocks[1].text).isEqualTo("PIN 9999")
    }

    @Test fun passwordRulesChangeAndRemoval(): Unit = runBlocking {
        assertThat((repo.setPassword("12345").exceptionOrNull() as LockException).error).isEqualTo(LockError.TOO_SHORT)
        val key = repo.setPassword("secret1").getOrThrow()
        assertThat(repo.unlock("wrong!!")).isNull()
        assertThat(repo.unlock("secret1")).isNotNull()
        val n = repo.createNote(doc("Diary", "dear diary"), null)
        repo.lockNote(n, key)
        assertThat((repo.changePassword("nope123", "another1").exceptionOrNull() as LockException).error).isEqualTo(LockError.WRONG_PASSWORD)
        val newKey = repo.changePassword("secret1", "another1").getOrThrow()
        assertThat(repo.unlock("secret1")).isNull()
        assertThat(repo.docOf(repo.note(n)!!, newKey)!!.blocks[1].text).isEqualTo("dear diary")
        repo.removePassword("another1").getOrThrow()
        val open = repo.note(n)!!
        assertThat(open.locked).isFalse()
        assertThat(open.preview).isEqualTo("dear diary")
        assertThat(repo.currentSettings().hasPassword).isFalse()
    }

    @Test fun backupIdsThatAreNotPlainFileNamesAreRefused() {
        assertThat(so.mindful.notes.data.NoteFiles.isValidId("../../databases/mindful.db")).isFalse()
        assertThat(so.mindful.notes.data.NoteFiles.isValidId("ab-12.jpg")).isTrue()
        assertThat(File("x").exists()).isFalse()
    }
}
