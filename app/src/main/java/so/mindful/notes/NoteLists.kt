package so.mindful.notes

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import so.mindful.notes.data.NoteRow
import so.mindful.notes.data.NoteSort
import so.mindful.notes.data.NotesFolderEntity

/** Which notes a list shows. */
enum class NoteScope { ALL, PINNED, QUICK, FOLDER, TRASH }

/** Date headings of a note list sorted by date, as in the reference app. */
sealed interface DateGroup {
    data object Today : DateGroup
    data object Yesterday : DateGroup
    data object Previous7 : DateGroup
    data object Previous30 : DateGroup
    data class Month(val month: YearMonth) : DateGroup
    data class Year(val year: Int) : DateGroup
}

/** A list section: pinned notes on top, then date groups (none when sorted by title). */
data class NoteSection(val pinned: Boolean, val group: DateGroup?, val notes: List<NoteRow>) {
    val key: String get() = if (pinned) "pinned" else group?.toString() ?: "all"
}

/** One line of the Folders screen's tree. */
data class FolderLine(val folder: NotesFolderEntity, val depth: Int, val count: Int, val hasChildren: Boolean, val expanded: Boolean)

object NoteLists {

    fun inScope(rows: List<NoteRow>, scope: NoteScope, folderId: Long?): List<NoteRow> = when (scope) {
        NoteScope.ALL -> rows
        NoteScope.PINNED -> rows.filter { it.pinned }
        NoteScope.QUICK -> rows.filter { it.quick }
        NoteScope.FOLDER -> rows.filter { it.folderId == folderId }
        NoteScope.TRASH -> rows
    }

    fun sorted(rows: List<NoteRow>, sort: NoteSort, descending: Boolean): List<NoteRow> {
        val cmp: Comparator<NoteRow> = when (sort) {
            NoteSort.EDITED -> compareBy { it.editedAt }
            NoteSort.CREATED -> compareBy { it.createdAt }
            NoteSort.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title.ifBlank { "￿" } }
        }
        return rows.sortedWith((if (descending) cmp.reversed() else cmp).thenByDescending { it.id })
    }

    fun group(date: LocalDate, today: LocalDate): DateGroup {
        val days = ChronoUnit.DAYS.between(date, today)
        return when {
            days <= 0 -> DateGroup.Today
            days == 1L -> DateGroup.Yesterday
            days <= 7 -> DateGroup.Previous7
            days <= 30 -> DateGroup.Previous30
            date.year == today.year -> DateGroup.Month(YearMonth.from(date))
            else -> DateGroup.Year(date.year)
        }
    }

    /**
     * Pinned notes first (not in [NoteScope.PINNED], where every note is pinned), then the rest grouped by the date
     * they're sorted on. [pinnedFirst] is off in Recently Deleted.
     */
    fun sections(rows: List<NoteRow>, sort: NoteSort, descending: Boolean, zone: ZoneId, today: LocalDate, pinnedFirst: Boolean = true): List<NoteSection> {
        val sortedRows = sorted(rows, sort, descending)
        val (pinned, rest) = if (pinnedFirst) sortedRows.partition { it.pinned } else emptyList<NoteRow>() to sortedRows
        val out = ArrayList<NoteSection>()
        if (pinned.isNotEmpty()) out += NoteSection(true, null, pinned)
        if (sort == NoteSort.TITLE) {
            if (rest.isNotEmpty()) out += NoteSection(false, null, rest)
        } else {
            // Groups keep the order of the notes in them, so "Oldest First" lists oldest groups first.
            val groups = LinkedHashMap<DateGroup, MutableList<NoteRow>>()
            for (r in rest) {
                val at = if (sort == NoteSort.CREATED) r.createdAt else r.editedAt
                groups.getOrPut(group(at.atZone(zone).toLocalDate(), today)) { ArrayList() } += r
            }
            groups.forEach { (g, list) -> out += NoteSection(false, g, list) }
        }
        return out
    }

    /** The folder tree in name order, with each folder's own note count; children only under expanded folders. */
    fun folderLines(folders: List<NotesFolderEntity>, rows: List<NoteRow>, expanded: Set<Long>): List<FolderLine> {
        val counts = rows.groupingBy { it.folderId }.eachCount()
        val byParent = folders.groupBy { it.parentId }
        val ids = folders.map { it.id }.toSet()
        val out = ArrayList<FolderLine>()
        fun add(parent: Long?, depth: Int) {
            for (f in byParent[parent].orEmpty().sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })) {
                val kids = byParent[f.id].orEmpty().isNotEmpty()
                val open = f.id in expanded
                out += FolderLine(f, depth, counts[f.id] ?: 0, kids, open)
                if (kids && open) add(f.id, depth + 1)
            }
        }
        add(null, 0)
        // A folder whose parent is missing still shows, at the top level.
        folders.filter { it.parentId != null && it.parentId !in ids }.forEach { f ->
            out += FolderLine(f, 0, counts[f.id] ?: 0, byParent[f.id].orEmpty().isNotEmpty(), f.id in expanded)
        }
        return out
    }

    /** All folders as a flat tree for pickers, leaving out [exclude] and everything inside it. */
    fun pickerLines(folders: List<NotesFolderEntity>, exclude: Long? = null): List<Pair<NotesFolderEntity, Int>> {
        val byParent = folders.groupBy { it.parentId }
        val out = ArrayList<Pair<NotesFolderEntity, Int>>()
        fun add(parent: Long?, depth: Int) {
            for (f in byParent[parent].orEmpty().sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })) {
                if (f.id == exclude) continue
                out += f to depth
                add(f.id, depth + 1)
            }
        }
        add(null, 0)
        return out
    }

    /** Days a deleted note has left before it's removed for good (at least 1 while it's still there). */
    fun daysLeft(deletedAt: Instant, now: Instant, keepDays: Long): Int =
        (keepDays - ChronoUnit.DAYS.between(deletedAt, now)).toInt().coerceAtLeast(1)
}
