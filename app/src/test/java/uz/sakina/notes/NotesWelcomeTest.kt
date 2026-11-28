package uz.sakina.notes

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.settings.AppSettings
import uz.sakina.notes.data.NotesWelcome
import uz.sakina.notes.doc.MathMode
import uz.sakina.notes.doc.NoteDoc
import uz.sakina.notes.ui.FoldersViewModel
import uz.sakina.notes.ui.welcomeTexts
import uz.sakina.testing.TestEnv
import uz.sakina.testing.await

/** The welcome note is added once, and only to someone who has no notes at all. */
@RunWith(AndroidJUnit4::class)
class NotesWelcomeTest {
    private val env = TestEnv()
    private val repo = env.notebook
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val texts = welcomeTexts(context.resources)
    private val welcome = NotesWelcome(repo, env.store, context)

    @After fun tearDown() = env.close()

    @Test fun someoneWithNoNotesGetsOneOrdinaryNote(): Unit = runBlocking {
        welcome.addOnce(texts)
        val row = repo.rows.first().single()
        assertThat(row.title).isEqualTo(texts.title)
        assertThat(row.pinned).isFalse()
        assertThat(row.folderId).isNull()
        val note = repo.note(row.id)!!
        assertThat(note.quick).isFalse()
        assertThat(note.math).isEqualTo(MathMode.SUGGEST)
        val photo = repo.docOf(note)!!.attachments.single()
        assertThat(repo.files.file(photo.id).length()).isGreaterThan(0)
        assertThat(photo.width.toFloat() / photo.height).isWithin(0.01f).of(1.5f)
    }

    @Test fun openingTwiceAtOnceAddsOne(): Unit = runBlocking {
        List(2) { async(Dispatchers.IO) { welcome.addOnce(texts) } }.awaitAll()
        assertThat(repo.rows.first()).hasSize(1)
    }

    @Test fun deletedForGoodItStaysGoneEvenAfterSettingsAreReplaced(): Unit = runBlocking {
        welcome.addOnce(texts)
        repo.deleteForever(listOf(repo.rows.first().single().id))
        env.settings.replace(AppSettings())
        NotesWelcome(repo, env.store, context).addOnce(texts)
        assertThat(repo.rows.first()).isEmpty()
    }

    @Test fun someoneWithANoteNeverGetsIt(): Unit = runBlocking {
        val mine = repo.createNote(NoteDoc.ofText("Mine"), folderId = null)
        welcome.addOnce(texts)
        assertThat(repo.rows.first().map { it.id }).containsExactly(mine)
        repo.deleteForever(listOf(mine))
        welcome.addOnce(texts)
        assertThat(repo.rows.first()).isEmpty()
    }

    @Test fun theNotesFirstScreenAsksForIt() {
        val vm = env.vm { FoldersViewModel(repo, env.clock, env.dayState, welcome) }
        vm.addWelcomeNote(texts)
        assertThat(repo.rows.await { it.isNotEmpty() }.single().title).isEqualTo(texts.title)
    }

    @Test fun aNoteInRecentlyDeletedCounts(): Unit = runBlocking {
        repo.trash(listOf(repo.createNote(NoteDoc.ofText("Old"), folderId = null)))
        welcome.addOnce(texts)
        assertThat(repo.rows.first()).isEmpty()
    }
}
