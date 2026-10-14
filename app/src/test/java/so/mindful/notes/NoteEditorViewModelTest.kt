package so.mindful.notes

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.notes.doc.BlockType
import so.mindful.notes.doc.MathMode
import so.mindful.notes.doc.NoteDoc
import so.mindful.notes.ui.editor.NoteEditorViewModel
import so.mindful.notes.ui.editor.SENTINEL
import so.mindful.testing.TestEnv
import so.mindful.testing.await

@RunWith(AndroidJUnit4::class)
class NoteEditorViewModelTest {
    private val env = TestEnv()
    private val repo = env.notebook
    private val writer = NotesWriter()

    @After fun tearDown() = env.close()

    private fun editor(noteId: Long? = null, folderId: Long? = null, quick: Boolean = false, store: ViewModelStore? = null): NoteEditorViewModel {
        val handle = SavedStateHandle(mapOf("noteId" to noteId, "folderId" to folderId, "quick" to quick))
        val make = { NoteEditorViewModel(handle, repo, writer, ApplicationProvider.getApplicationContext()) }
        val vm = if (store != null) make().also { store.put("e", it) } else env.vm(make)
        waitUntil { vm.loaded }
        return vm
    }

    /** Compose state written outside a composition isn't announced, so poll it (up to 5 s). */
    private fun waitUntil(check: () -> Boolean) = runBlocking {
        kotlinx.coroutines.withTimeout(5_000) { while (!check()) kotlinx.coroutines.delay(10) }
    }

    /** What the keyboard does: the field's new text (after the hidden first character) and caret. */
    private fun NoteEditorViewModel.type(blockId: Long, text: String, caret: Int = text.length) =
        onFieldChange(blockId, TextFieldValue(SENTINEL + text, TextRange(caret + 1)))

    private val NoteEditorViewModel.texts get() = doc.blocks.map { it.text }

    @Test fun aNewNoteIsSavedOnItsFirstWordsWithTheFirstLineAsTitle(): Unit = runBlocking {
        val vm = editor(folderId = null)
        val first = vm.doc.blocks.single()
        assertThat(first.type).isEqualTo(BlockType.TITLE)
        vm.type(first.id, "Groceries")
        vm.saveNow()
        val row = repo.rows.first().single()
        assertThat(row.title).isEqualTo("Groceries")
        assertThat(vm.currentId).isEqualTo(row.id)
    }

    @Test fun enterSplitsTheLineAndMovesTheCaretToTheNewOne() {
        val vm = editor()
        val id = vm.doc.blocks.single().id
        vm.type(id, "Trip")
        vm.type(id, "Trip\n")
        assertThat(vm.texts).containsExactly("Trip", "").inOrder()
        val second = vm.doc.blocks[1]
        assertThat(second.type).isEqualTo(BlockType.BODY)
        assertThat(vm.focusRequest?.blockId).isEqualTo(second.id)
        assertThat(vm.fields[second.id]?.text).isEqualTo(SENTINEL.toString())
    }

    @Test fun aNewLineReportingNoFocusBeforeItGetsFocusKeepsTheEditorInEditingMode() {
        val vm = editor()
        val id = vm.doc.blocks.single().id
        vm.onFocus(id, true)
        vm.type(id, "Trip")
        vm.type(id, "Trip\n")
        val second = vm.doc.blocks[1].id
        // A field says "not focused" when it first appears, a frame before the screen moves focus to it.
        vm.onFocus(id, false)
        vm.onFocus(second, false)
        assertThat(vm.focused).isEqualTo(second)
        vm.onFocus(second, true)
        assertThat(vm.focused).isEqualTo(second)
    }

    @Test fun aLineThatHadFocusAndLosesItEndsEditing() {
        val vm = editor()
        val id = vm.doc.blocks.single().id
        vm.onFocus(id, true)
        assertThat(vm.focused).isEqualTo(id)
        vm.onFocus(id, false)
        assertThat(vm.focused).isNull()
    }

    @Test fun deletingTheHiddenCharacterJoinsTheLineWithTheOneAbove() {
        val vm = editor()
        val id = vm.doc.blocks.single().id
        vm.type(id, "Ab")
        vm.type(id, "Ab\ncd", 3)
        val second = vm.doc.blocks[1].id
        // Backspace at the very start of "cd": the keyboard removes the hidden character.
        vm.onFieldChange(second, TextFieldValue("cd", TextRange(0)))
        assertThat(vm.texts).containsExactly("Abcd")
        assertThat(vm.selection).isEqualTo(TextRange(2))
    }

    @Test fun theCaretNeverStopsBeforeTheHiddenCharacter() {
        val vm = editor()
        val id = vm.doc.blocks.single().id
        vm.type(id, "Hi")
        vm.onFieldChange(id, TextFieldValue(SENTINEL + "Hi", TextRange(0)))
        assertThat(vm.fields[id]?.selection).isEqualTo(TextRange(1))
    }

    @Test fun dashSpaceMakesABulletAndUndoTakesItBack() {
        val vm = editor()
        val id = vm.doc.blocks.single().id
        vm.type(id, "Title\n")
        val line = vm.doc.blocks[1].id
        vm.type(line, "-")
        vm.type(line, "- ")
        assertThat(vm.doc.blocks[1].type).isEqualTo(BlockType.BULLET)
        vm.undo()
        assertThat(vm.doc.blocks[1].type).isEqualTo(BlockType.BODY)
        assertThat(vm.doc.blocks[1].text).isEqualTo("-")
        vm.redo()
        assertThat(vm.doc.blocks[1].type).isEqualTo(BlockType.BULLET)
    }

    @Test fun boldChosenOnTheToolbarAppliesToWhatIsTypedNext() {
        val vm = editor()
        val id = vm.doc.blocks.single().id
        vm.type(id, "a ")
        vm.toggleStyle(so.mindful.notes.doc.SpanKind.BOLD)
        vm.type(id, "a b")
        assertThat(vm.doc.blocks.single().spans).containsExactly(so.mindful.notes.doc.Span(2, 3, so.mindful.notes.doc.SpanKind.BOLD))
    }

    @Test fun enterKeepsTheOfferedSumAnswer(): Unit = runBlocking {
        repo.updateSettings { it.copy(mathMode = MathMode.SUGGEST) }
        val vm = editor()
        vm.settings.await { it.mathMode == MathMode.SUGGEST }
        val id = vm.doc.blocks.single().id
        vm.type(id, "2+3=")
        vm.type(id, "2+3=\n")
        assertThat(vm.texts).containsExactly("2+3=5")
    }

    @Test fun anEmptyNewNoteLeavesNothingBehind(): Unit = runBlocking {
        val store = ViewModelStore()
        val vm = editor(store = store)
        val id = vm.doc.blocks.single().id
        vm.type(id, "x")
        vm.saveNow()
        assertThat(repo.rows.first()).hasSize(1)
        vm.type(id, "")
        store.clear()
        repo.rows.await { it.isEmpty() }
        assertThat(repo.deletedRows.first()).isEmpty()
    }

    @Test fun aQuickNoteIsListedUnderQuickNotes(): Unit = runBlocking {
        val vm = editor(quick = true)
        vm.type(vm.doc.blocks.single().id, "Idea")
        vm.saveNow()
        assertThat(repo.rows.first().single().quick).isTrue()
    }

    @Test fun tickingAChecklistItemWorksInReadOnlyNotes(): Unit = runBlocking {
        val n = repo.createNote(NoteDoc(listOf(so.mindful.notes.doc.Block(1, BlockType.TITLE, "List"), so.mindful.notes.doc.Block(2, BlockType.CHECK, "Milk"))), null)
        repo.setOptions(n) { it.copy(readOnly = true) }
        val vm = editor(noteId = n)
        vm.note.await { it?.readOnly == true }
        vm.type(2, "Milk!") // ignored: read only
        assertThat(vm.doc.block(2)!!.text).isEqualTo("Milk")
        vm.toggleChecked(2)
        assertThat(vm.doc.block(2)!!.checked).isTrue()
    }

    @Test fun keysTypedBeforeTheScreenCatchesUpAfterAShortcutAreNotDoubled() {
        val vm = editor()
        val id = vm.doc.blocks.single().id
        vm.type(id, "T\n")
        val line = vm.doc.blocks[1].id
        vm.type(line, "[")
        vm.type(line, "[]")
        vm.type(line, "[] ") // becomes a checklist item; the field is rewritten to ""
        // The keyboard hasn't seen the new text yet and types on top of "[] ".
        vm.type(line, "[] M")
        vm.type(line, "[] Mi")
        assertThat(vm.doc.blocks[1].type).isEqualTo(BlockType.CHECK)
        assertThat(vm.doc.blocks[1].text).isEqualTo("Mi")
    }

    @Test fun keysTypedRightAfterEnterGoToTheNewLine() {
        val vm = editor()
        val id = vm.doc.blocks.single().id
        vm.type(id, "Bread")
        vm.type(id, "Bread\n")
        // Still typing into the old field's text before focus moved.
        vm.type(id, "Bread\nt")
        vm.type(id, "Bread\ntw")
        assertThat(vm.texts).containsExactly("Bread", "tw").inOrder()
        // Once the screen has caught up, typing in the new line works as usual.
        val second = vm.doc.blocks[1].id
        vm.type(second, "two")
        assertThat(vm.texts).containsExactly("Bread", "two").inOrder()
    }

    @Test fun aWholeChecklistTypedFasterThanTheScreenStillComesOutRight() {
        val vm = editor()
        val title = vm.doc.blocks.single().id
        // Every key below reaches the title field: the keyboard never caught up with the new lines.
        var typed = "Shopping"
        vm.type(title, typed)
        for (k in listOf("\n", "[", "]", " ", "M", "i", "l", "k", "\n", "B", "r", "e", "a", "d", "\n", "\n", "-", " ", "o", "n", "e", "\n", "t", "w", "o")) {
            typed += k
            vm.type(title, typed)
        }
        assertThat(vm.doc.blocks.map { it.type to it.text }).containsExactly(
            BlockType.TITLE to "Shopping",
            BlockType.CHECK to "Milk",
            BlockType.CHECK to "Bread",
            BlockType.BULLET to "one",
            BlockType.BULLET to "two",
        ).inOrder()
    }

    @Test fun withSortCheckedItemsOnItemsTickedEarlierShowBelowTheOthers(): Unit = runBlocking {
        val d = NoteDoc(listOf(
            so.mindful.notes.doc.Block(1, BlockType.TITLE, "List"),
            so.mindful.notes.doc.Block(2, BlockType.CHECK, "done", checked = true),
            so.mindful.notes.doc.Block(3, BlockType.CHECK, "todo"),
        ))
        val n = repo.createNote(d, null)
        repo.updateSettings { it.copy(sortChecked = true) }
        val vm = editor(noteId = n)
        assertThat(vm.texts).containsExactly("List", "todo", "done").inOrder()
    }

    @Test fun theToolbarShowsTheTextColourOfTheSelectionOrTheOneChosenForTyping() {
        val vm = editor()
        val id = vm.doc.blocks.single().id
        vm.type(id, "Hello world")
        assertThat(vm.activeColor()).isNull()
        // Select "world" and colour it.
        vm.onFieldChange(id, TextFieldValue(SENTINEL + "Hello world", TextRange(7, 12)))
        vm.setColor("orange")
        assertThat(vm.activeColor()).isEqualTo("orange")
        vm.setColor(null)
        assertThat(vm.activeColor()).isNull()
        // With just a caret, the colour picked for what's typed next.
        vm.onFieldChange(id, TextFieldValue(SENTINEL + "Hello world", TextRange(12)))
        vm.setColor("green")
        assertThat(vm.activeColor()).isEqualTo("green")
    }

    @Test fun holdingBackspaceKeepsDeletingIntoTheLineAbove() {
        val vm = editor()
        val id = vm.doc.blocks.single().id
        vm.type(id, "Ab")
        vm.type(id, "Ab\n", 3)
        val second = vm.doc.blocks[1].id
        // The held key removes the empty line's hidden character: the lines join into this same field...
        vm.onFieldChange(second, TextFieldValue("", TextRange(0)))
        assertThat(vm.texts).containsExactly("Ab")
        assertThat(vm.doc.blocks.single().id).isEqualTo(second)
        // ...and the next repeat deletes from the joined text, which the field now shows.
        vm.onFieldChange(second, TextFieldValue(SENTINEL + "A", TextRange(2)))
        assertThat(vm.texts).containsExactly("A")
        vm.onFieldChange(second, TextFieldValue(SENTINEL.toString(), TextRange(1)))
        assertThat(vm.texts).containsExactly("")
    }
}
