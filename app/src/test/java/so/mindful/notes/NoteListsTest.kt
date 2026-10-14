package so.mindful.notes

import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Test
import so.mindful.notes.data.NoteRow
import so.mindful.notes.data.NoteSort
import so.mindful.notes.data.NotesFolderEntity

class NoteListsTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private val today = LocalDate.of(2026, 10, 13)
    private fun at(date: String): Instant = LocalDateTime.parse("${date}T10:00").atZone(zone).toInstant()
    private fun row(id: Long, edited: String, title: String = "n$id", pinned: Boolean = false, folder: Long? = null, created: String = edited) =
        NoteRow(id, folder, false, title, "", null, pinned, false, at(created), at(edited), null, null)

    @Test fun datesFallIntoTheReferenceAppsGroups() {
        assertThat(NoteLists.group(today, today)).isEqualTo(DateGroup.Today)
        assertThat(NoteLists.group(today.minusDays(1), today)).isEqualTo(DateGroup.Yesterday)
        assertThat(NoteLists.group(today.minusDays(6), today)).isEqualTo(DateGroup.Previous7)
        assertThat(NoteLists.group(today.minusDays(20), today)).isEqualTo(DateGroup.Previous30)
        assertThat(NoteLists.group(LocalDate.of(2026, 3, 1), today)).isEqualTo(DateGroup.Month(YearMonth.of(2026, 3)))
        assertThat(NoteLists.group(LocalDate.of(2024, 3, 1), today)).isEqualTo(DateGroup.Year(2024))
    }

    @Test fun pinnedNotesComeFirstThenDateGroupsNewestFirst() {
        val rows = listOf(row(1, "2026-10-13"), row(2, "2026-10-12", pinned = true), row(3, "2026-10-01"), row(4, "2026-10-13"))
        val s = NoteLists.sections(rows, NoteSort.EDITED, true, zone, today)
        assertThat(s.map { it.pinned to it.group }).containsExactly(true to null, false to DateGroup.Today, false to DateGroup.Previous30).inOrder()
        assertThat(s[1].notes.map { it.id }).containsExactly(4L, 1L).inOrder()
    }

    @Test fun titleSortHasNoDateGroupsAndPutsUntitledLast() {
        val rows = listOf(row(1, "2026-10-13", "beta"), row(2, "2026-10-01", "Alpha"), row(3, "2026-10-02", ""))
        val s = NoteLists.sections(rows, NoteSort.TITLE, false, zone, today)
        assertThat(s.single().group).isNull()
        assertThat(s.single().notes.map { it.id }).containsExactly(2L, 1L, 3L).inOrder()
    }

    @Test fun theFolderTreeShowsChildrenOnlyWhenOpen() {
        val f = { id: Long, name: String, parent: Long? -> NotesFolderEntity(id, parent, name, createdAt = Instant.EPOCH) }
        val folders = listOf(f(1, "Work", null), f(2, "Ideas", null), f(3, "Meetings", 1))
        val rows = listOf(row(1, "2026-10-13", folder = 1), row(2, "2026-10-13", folder = 3))
        val closed = NoteLists.folderLines(folders, rows, emptySet())
        assertThat(closed.map { it.folder.name }).containsExactly("Ideas", "Work").inOrder()
        assertThat(closed.single { it.folder.id == 1L }.hasChildren).isTrue()
        val open = NoteLists.folderLines(folders, rows, setOf(1L))
        assertThat(open.map { it.folder.name to it.depth }).containsExactly("Ideas" to 0, "Work" to 0, "Meetings" to 1).inOrder()
        assertThat(open.single { it.folder.id == 3L }.count).isEqualTo(1)
        // A folder can't be moved into itself or its subfolders.
        assertThat(NoteLists.pickerLines(folders, exclude = 1).map { it.first.id }).containsExactly(2L)
    }

    @Test fun deletedNotesShowTheDaysTheyHaveLeft() {
        assertThat(NoteLists.daysLeft(at("2026-10-01"), at("2026-10-13"), 30)).isEqualTo(18)
        assertThat(NoteLists.daysLeft(at("2026-09-01"), at("2026-10-13"), 30)).isEqualTo(1)
    }
}
