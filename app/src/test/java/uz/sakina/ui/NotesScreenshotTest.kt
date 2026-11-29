package uz.sakina.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.notes.NoteLists
import uz.sakina.notes.NoteScope
import uz.sakina.notes.data.NoteRow
import uz.sakina.notes.data.NoteSort
import uz.sakina.notes.data.NotesFolderEntity
import uz.sakina.notes.data.NotesSettingsEntity
import uz.sakina.notes.doc.NoteText
import uz.sakina.notes.doc.WelcomeNote
import uz.sakina.notes.ui.NotesColors
import uz.sakina.notes.ui.editor.TextBlock
import uz.sakina.notes.ui.welcomeTexts
import uz.sakina.notes.ui.FoldersContent
import uz.sakina.notes.ui.FoldersUi
import uz.sakina.notes.ui.NoteListContent
import uz.sakina.notes.ui.NoteListUi
import uz.sakina.notes.ui.NotesSettingsContent

/** The Notes mini-app's lists and settings, tall enough to show whole screens. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1100dp-xxhdpi")
open class NotesScreenshotTest : ScreenshotTestBase() {
    private val zone = ZoneId.of("Asia/Tashkent")
    private val today = LocalDate.of(2026, 10, 14)
    private val now: Instant = LocalDateTime.parse("2026-10-14T11:00").atZone(zone).toInstant()
    private fun at(day: String, time: String = "09:30"): Instant = LocalDateTime.parse("${day}T$time").atZone(zone).toInstant()

    private val folders = listOf(
        NotesFolderEntity(1, null, "Travel", "emoji:✈️", "sky", createdAt = now),
        NotesFolderEntity(2, null, "Work", null, null, createdAt = now),
        NotesFolderEntity(3, 2, "Meetings", null, "violet", createdAt = now),
        NotesFolderEntity(4, null, "Recipes", "material:meal", "orange", createdAt = now),
    )
    private fun row(id: Long, title: String, preview: String, edited: Instant, folder: Long? = null, pinned: Boolean = false, locked: Boolean = false) =
        NoteRow(id, folder, false, title, preview, null, pinned, locked, edited, edited, null, null)
    private val rows = listOf(
        row(1, "Samarkand trip", "Registan at sunrise, then Shah-i-Zinda", at("2026-10-14", "10:42"), 1, pinned = true),
        row(2, "Groceries", "Milk, bread, eggs", at("2026-10-14", "08:15")),
        row(3, "Standup notes", "Ship the Notes mini-app", at("2026-10-13"), 3),
        row(4, "Bank", "Open on weekdays until 17:00", at("2026-10-12")),
        row(5, "Plov", "Rice 1 kg, carrots 1 kg, lamb", at("2026-10-02"), 4),
        row(6, "Books to read", "The Forty Rules of Love", at("2026-08-20")),
    )

    @Test fun folders() = snap("notes_folders") {
        FoldersContent(
            ui = FoldersUi(
                all = rows.size, pinned = 1, quick = 2, trash = 3,
                lines = NoteLists.folderLines(folders, rows, setOf(2L)), folders = folders,
            ),
            query = "", results = null, zone = zone, today = today, fileFor = { null },
            onQuery = {}, onBack = {}, onOpenList = { _, _ -> }, onOpenNote = {}, onNewNote = {}, onNewFolder = {},
            onOpenSettings = {}, onToggle = {}, onFolderMenu = {},
        )
    }

    @Test fun allNotes() = snap("notes_all") {
        NoteListContent(
            ui = NoteListUi(
                scope = NoteScope.ALL,
                sections = NoteLists.sections(rows, NoteSort.EDITED, true, zone, today),
                count = rows.size, folders = folders, folderNames = folders.associate { it.id to it.name }, loaded = true,
            ),
            query = "", zone = zone, today = today, now = now, fileFor = { null },
            onQuery = {}, onBack = {}, onOpen = {}, onLongPress = {}, onPin = {}, onDelete = {}, onMove = {}, onShare = {}, onRecover = {},
            onOpenFolder = {}, onDeletedFolder = {}, onNewNote = {}, onSelect = {}, onDoneSelecting = {}, onSort = { _, _ -> },
            onDefaultSort = {}, onAddFolder = {}, onEditFolder = {}, onDeleteFolder = {}, onEmptyTrash = {}, onRecoverAll = {},
            onMoveSelected = {}, onDeleteSelected = {}, onRecoverSelected = {},
        )
    }

    @Test fun settings() = snap("notes_settings") {
        NotesSettingsContent(NotesSettingsEntity(), onBack = {}, onUpdate = {}, onOpenMathGuide = {})
    }

    /** The welcome note's lines as the editor draws them (without its photo, which loads off the main thread). */
    @Test @Config(qualifiers = "w360dp-h1600dp-xxhdpi") fun welcomeNote() = snap("notes_welcome") {
        val doc = WelcomeNote.build(welcomeTexts(LocalContext.current.resources), null)
        val numbers = NoteText.listNumbers(doc)
        Column(Modifier.fillMaxSize().background(NotesColors.Page).padding(horizontal = 20.dp)) {
            for (b in doc.blocks) TextBlock(
                block = b, value = TextFieldValue(b.text), number = numbers[b.id], scale = 1f, serif = false,
                readOnly = true, hits = emptyList(), current = null, ghost = null, focusRequester = remember { FocusRequester() },
                onValueChange = {}, onFocus = {}, onToggleCheck = {},
            )
        }
    }

}
