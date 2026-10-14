@file:UseSerializers(InstantSerializer::class)

package so.mindful.notes.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import so.mindful.notes.doc.BlockType
import so.mindful.notes.doc.MathMode
import so.mindful.util.InstantSerializer

enum class NoteSort { EDITED, CREATED, TITLE }

/** A folder; [parentId] makes it a subfolder. Deleted folders wait in Recently Deleted ([deletedAt]). */
@Serializable
@Entity(tableName = "notes_folder", indices = [Index("parentId")])
data class NotesFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val parentId: Long? = null,
    val name: String,
    val iconKey: String? = null,
    val colorKey: String? = null,
    /** This folder's own sort ("Sort By" in its menu); null follows Settings. */
    val sortBy: NoteSort? = null,
    val sortDescending: Boolean? = null,
    val createdAt: Instant,
    val deletedAt: Instant? = null,
)

/**
 * A note. [body] is the [so.mindful.notes.doc.NoteDoc] as JSON; [title], [preview], [plain] and [thumb] are kept
 * from it for lists and search. A locked note (opened with the phone's screen lock) keeps its preview, search text and
 * thumbnail empty. [sealed] is unused; it held password-encrypted content in an early build. [files] lists its attachment ids, so their files can be
 * cleaned up even while the note is locked.
 */
@Serializable
@Entity(tableName = "notes_note", indices = [Index("folderId"), Index("deletedAt")])
data class NotesNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val folderId: Long? = null,
    /** Made from the Quick Note tile or shared in; listed under Quick Notes until moved to a folder. */
    val quick: Boolean = false,
    val title: String = "",
    val preview: String = "",
    val plain: String = "",
    val body: String = "",
    val thumb: String? = null,
    val files: String = "",
    val pinned: Boolean = false,
    val locked: Boolean = false,
    val sealed: String? = null,
    val createdAt: Instant,
    val editedAt: Instant,
    val deletedAt: Instant? = null,
    /** Deleted together with this folder: recovering the folder brings the note back with it. */
    val deletedWithFolder: Long? = null,
    /** Note Options: a palette key for the page colour, read-only, and this note's own Math Results mode. */
    val background: String? = null,
    val readOnly: Boolean = false,
    val math: MathMode? = null,
)

/** What a note list needs, without the body. */
data class NoteRow(
    val id: Long,
    val folderId: Long?,
    val quick: Boolean,
    val title: String,
    val preview: String,
    val thumb: String?,
    val pinned: Boolean,
    val locked: Boolean,
    val createdAt: Instant,
    val editedAt: Instant,
    val deletedAt: Instant?,
    val deletedWithFolder: Long?,
)

/** Notes settings (one row, id 1), including the notes password's salt and check value. */
@Serializable
@Entity(tableName = "notes_settings")
data class NotesSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val startWith: BlockType = BlockType.TITLE,
    val sortBy: NoteSort = NoteSort.EDITED,
    val sortDescending: Boolean = true,
    val sortChecked: Boolean = false,
    val mathMode: MathMode = MathMode.SUGGEST,
    val serif: Boolean = false,
    val textScale: Float = 1f,
    /** Unused (an early build's notes password); kept so the table doesn't change. */
    val lockSalt: String? = null,
    val lockCheck: String? = null,
    /** Seconds the app may stay in the background before unlocked notes lock again. */
    val lockTimeoutSec: Int = 0,
) {
}

private const val ROW = "id, folderId, quick, title, preview, thumb, pinned, locked, createdAt, editedAt, deletedAt, deletedWithFolder"

@Dao
interface NotesDao {
    @Query("SELECT * FROM notes_folder WHERE deletedAt IS NULL")
    fun observeFolders(): Flow<List<NotesFolderEntity>>

    @Query("SELECT * FROM notes_folder WHERE deletedAt IS NOT NULL")
    fun observeDeletedFolders(): Flow<List<NotesFolderEntity>>

    @Query("SELECT * FROM notes_folder")
    suspend fun getFolders(): List<NotesFolderEntity>

    @Query("SELECT * FROM notes_folder WHERE id = :id")
    suspend fun getFolder(id: Long): NotesFolderEntity?

    @Insert suspend fun insertFolder(folder: NotesFolderEntity): Long
    @Update suspend fun updateFolder(folder: NotesFolderEntity)
    @Update suspend fun updateFolders(folders: List<NotesFolderEntity>)

    @Query("DELETE FROM notes_folder WHERE id IN (:ids)")
    suspend fun deleteFolders(ids: Collection<Long>)

    @Query("SELECT $ROW FROM notes_note WHERE deletedAt IS NULL")
    fun observeRows(): Flow<List<NoteRow>>

    @Query("SELECT $ROW FROM notes_note WHERE deletedAt IS NOT NULL")
    fun observeDeletedRows(): Flow<List<NoteRow>>

    /** [query] is a LIKE pattern; locked notes match on their title only (their text is empty). */
    @Query("SELECT $ROW FROM notes_note WHERE deletedAt IS NULL AND (title LIKE :query ESCAPE '\\' OR plain LIKE :query ESCAPE '\\')")
    fun search(query: String): Flow<List<NoteRow>>

    @Query("SELECT * FROM notes_note WHERE id = :id")
    suspend fun getNote(id: Long): NotesNoteEntity?

    @Query("SELECT * FROM notes_note WHERE id = :id")
    fun observeNote(id: Long): Flow<NotesNoteEntity?>

    @Query("SELECT * FROM notes_note WHERE id IN (:ids)")
    suspend fun getNotes(ids: Collection<Long>): List<NotesNoteEntity>

    @Query("SELECT * FROM notes_note")
    suspend fun getAllNotes(): List<NotesNoteEntity>

    @Query("SELECT * FROM notes_note WHERE locked = 1")
    suspend fun getLockedNotes(): List<NotesNoteEntity>

    @Query("SELECT * FROM notes_note WHERE folderId IN (:folderIds)")
    suspend fun getNotesIn(folderIds: Collection<Long>): List<NotesNoteEntity>

    @Query("SELECT id, title FROM notes_note WHERE deletedAt IS NULL")
    fun observeTitles(): Flow<List<NoteTitle>>

    @Query("SELECT files FROM notes_note")
    suspend fun allFiles(): List<String>

    @Insert suspend fun insertNote(note: NotesNoteEntity): Long
    @Insert suspend fun insertNotes(notes: List<NotesNoteEntity>)
    @Update suspend fun updateNote(note: NotesNoteEntity)
    @Update suspend fun updateNotes(notes: List<NotesNoteEntity>)

    @Query("DELETE FROM notes_note WHERE id IN (:ids)")
    suspend fun deleteNotes(ids: Collection<Long>)

    @Query("SELECT * FROM notes_settings WHERE id = 1")
    fun observeSettings(): Flow<NotesSettingsEntity?>

    @Query("SELECT * FROM notes_settings WHERE id = 1")
    suspend fun getSettings(): NotesSettingsEntity?

    @Upsert suspend fun upsertSettings(settings: NotesSettingsEntity)

    @Query("DELETE FROM notes_note") suspend fun clearNotes()
    @Query("DELETE FROM notes_folder") suspend fun clearFolders()
    @Query("DELETE FROM notes_settings") suspend fun clearSettings()
}

data class NoteTitle(@ColumnInfo(name = "id") val id: Long, @ColumnInfo(name = "title") val title: String)
