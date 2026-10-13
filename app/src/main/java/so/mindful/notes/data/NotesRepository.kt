package so.mindful.notes.data

import androidx.room.withTransaction
import java.io.File
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.util.UUID
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import so.mindful.data.db.MindfulDatabase
import so.mindful.notes.doc.NoteCrypto
import so.mindful.notes.doc.NoteDoc
import so.mindful.notes.doc.NoteText
import so.mindful.util.MindfulJson

/** Picture and recording files, one per attachment id, in the app's private storage. */
class NoteFiles(val dir: File) {
    fun file(id: String): File = File(dir, id)

    fun newId(extension: String): String = "${UUID.randomUUID()}.$extension"

    fun delete(ids: Collection<String>) = ids.filter(::isValidId).forEach { File(dir, it).delete() }

    fun all(): List<String> = dir.list()?.filter(::isValidId).orEmpty()

    /** Removes files no note refers to, except ones made in the last day (a recording not saved yet). */
    fun deleteUnused(used: Set<String>, now: Instant) {
        for (id in all()) {
            val f = File(dir, id)
            if (id !in used && Duration.between(Instant.ofEpochMilli(f.lastModified()), now) > Duration.ofDays(1)) f.delete()
        }
    }

    companion object {
        private val idRe = Regex("""^[A-Za-z0-9-]{1,64}\.(jpg|m4a)$""")

        /** Ids come from backups too, so they may never name a path. */
        fun isValidId(id: String) = idRe.matches(id)
    }
}

/** Why a password action was refused. */
enum class LockError { WRONG_PASSWORD, TOO_SHORT, NO_PASSWORD }

/** The notes data: folders, notes, Recently Deleted, settings and the notes password. */
@Singleton
class NotesRepository @Inject constructor(
    private val db: MindfulDatabase,
    private val clock: Clock,
    val files: NoteFiles,
) {
    private val dao = db.notesDao()

    val folders: Flow<List<NotesFolderEntity>> = dao.observeFolders()
    val deletedFolders: Flow<List<NotesFolderEntity>> = dao.observeDeletedFolders()
    val rows: Flow<List<NoteRow>> = dao.observeRows()
    val deletedRows: Flow<List<NoteRow>> = dao.observeDeletedRows()
    val titles: Flow<List<NoteTitle>> = dao.observeTitles()
    val settings: Flow<NotesSettingsEntity> = dao.observeSettings().map { it ?: NotesSettingsEntity() }

    fun search(query: String): Flow<List<NoteRow>> {
        val escaped = query.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return dao.search("%$escaped%")
    }

    fun observeNote(id: Long): Flow<NotesNoteEntity?> = dao.observeNote(id)
    suspend fun note(id: Long): NotesNoteEntity? = dao.getNote(id)
    suspend fun currentSettings(): NotesSettingsEntity = dao.getSettings() ?: NotesSettingsEntity()

    suspend fun updateSettings(change: (NotesSettingsEntity) -> NotesSettingsEntity) = db.withTransaction {
        dao.upsertSettings(change(currentSettings()))
    }

    private fun now(): Instant = clock.instant()

    // ---- Folders ----

    /** True when a sibling folder already has this name ("Folder exists. Please choose a different name."). */
    suspend fun nameTaken(name: String, parentId: Long?, exceptId: Long? = null): Boolean =
        dao.getFolders().any { it.deletedAt == null && it.parentId == parentId && it.id != exceptId && it.name.trim().equals(name.trim(), ignoreCase = true) }

    suspend fun createFolder(name: String, parentId: Long?, iconKey: String?, colorKey: String?): Long =
        dao.insertFolder(NotesFolderEntity(parentId = parentId, name = name.trim(), iconKey = iconKey, colorKey = colorKey, createdAt = now()))

    suspend fun updateFolder(id: Long, name: String, iconKey: String?, colorKey: String?) {
        val f = dao.getFolder(id) ?: return
        dao.updateFolder(f.copy(name = name.trim(), iconKey = iconKey, colorKey = colorKey))
    }

    suspend fun setFolderSort(id: Long, sort: NoteSort?, descending: Boolean?) {
        val f = dao.getFolder(id) ?: return
        dao.updateFolder(f.copy(sortBy = sort, sortDescending = descending))
    }

    /** Moves a folder into [parentId] (null: top level). Refused when that would put it inside itself. */
    suspend fun moveFolder(id: Long, parentId: Long?): Boolean = db.withTransaction {
        val all = dao.getFolders()
        if (parentId != null && (parentId == id || parentId in descendants(all, id))) return@withTransaction false
        val f = all.firstOrNull { it.id == id } ?: return@withTransaction false
        dao.updateFolder(f.copy(parentId = parentId))
        true
    }

    /** A folder, its subfolders and their notes go to Recently Deleted together. */
    suspend fun deleteFolder(id: Long) = db.withTransaction {
        val all = dao.getFolders()
        val ids = descendants(all, id) + id
        val at = now()
        dao.updateFolders(all.filter { it.id in ids && it.deletedAt == null }.map { it.copy(deletedAt = at) })
        dao.updateNotes(dao.getNotesIn(ids).filter { it.deletedAt == null }.map { it.copy(deletedAt = at, deletedWithFolder = id, pinned = false) })
    }

    /** Brings back a deleted folder with what was deleted along with it; to the top level if its parent is gone. */
    suspend fun recoverFolder(id: Long) = db.withTransaction {
        val all = dao.getFolders()
        val root = all.firstOrNull { it.id == id } ?: return@withTransaction
        val at = root.deletedAt ?: return@withTransaction
        val ids = descendants(all, id) + id
        val parentAlive = root.parentId?.let { p -> all.any { it.id == p && it.deletedAt == null } } == true
        dao.updateFolders(all.filter { it.id in ids && it.deletedAt == at }.map {
            if (it.id == id) it.copy(deletedAt = null, parentId = if (parentAlive) it.parentId else null) else it.copy(deletedAt = null)
        })
        dao.updateNotes(dao.getNotesIn(ids).filter { it.deletedWithFolder == id }.map { it.copy(deletedAt = null, deletedWithFolder = null) })
    }

    suspend fun deleteFolderForever(id: Long) = db.withTransaction {
        val ids = descendants(dao.getFolders(), id) + id
        // Notes deleted on their own earlier stay in Recently Deleted; they recover into no folder.
        purge(dao.getNotesIn(ids).filter { it.deletedAt == null || it.deletedWithFolder != null })
        dao.deleteFolders(ids)
    }

    private fun descendants(all: List<NotesFolderEntity>, id: Long): Set<Long> {
        val children = all.groupBy { it.parentId }
        val out = HashSet<Long>()
        val stack = ArrayDeque(listOf(id))
        while (stack.isNotEmpty()) for (c in children[stack.removeLast()].orEmpty()) if (out.add(c.id)) stack += c.id
        return out
    }

    // ---- Notes ----

    /** Saves a new note and returns its id. */
    suspend fun createNote(doc: NoteDoc, folderId: Long?, quick: Boolean = false): Long {
        val at = now()
        val s = NoteText.summary(doc)
        return dao.insertNote(
            NotesNoteEntity(
                folderId = folderId, quick = quick && folderId == null, title = s.title, preview = s.preview, plain = s.plain,
                body = MindfulJson.encodeToString(NoteDoc.serializer(), doc), thumb = s.thumb, files = filesOf(doc),
                createdAt = at, editedAt = at,
            ),
        )
    }

    /** Saves the note's content; a locked note is sealed again with [key]. */
    suspend fun saveNote(id: Long, doc: NoteDoc, key: SecretKey? = null) = db.withTransaction {
        val n = dao.getNote(id) ?: return@withTransaction
        val s = NoteText.summary(doc)
        val json = MindfulJson.encodeToString(NoteDoc.serializer(), doc)
        val updated = if (n.locked) {
            requireNotNull(key) { "locked note saved without its key" }
            if (n.title == s.title && n.sealed?.let { NoteCrypto.decrypt(key, it) } == json) return@withTransaction
            n.copy(title = s.title, sealed = NoteCrypto.encrypt(key, json), thumb = null, files = filesOf(doc), editedAt = now())
        } else {
            n.copy(title = s.title, preview = s.preview, plain = s.plain, body = json, thumb = s.thumb, files = filesOf(doc), editedAt = now())
        }
        if (updated.copy(editedAt = n.editedAt) != n) dao.updateNote(updated)
    }

    /** The note's content; null for a locked note without the right key. */
    fun docOf(note: NotesNoteEntity, key: SecretKey? = null): NoteDoc? {
        val json = if (note.locked) note.sealed?.let { s -> key?.let { NoteCrypto.decrypt(it, s) } } ?: return null else note.body
        if (json.isBlank()) return NoteDoc()
        return runCatching { MindfulJson.decodeFromString(NoteDoc.serializer(), json) }.getOrNull()
    }

    private fun filesOf(doc: NoteDoc) = doc.attachments.joinToString(",") { it.id }

    suspend fun setPinned(ids: Collection<Long>, pinned: Boolean) = edit(ids) { it.copy(pinned = pinned) }

    /** Into a folder (null: no folder). A Quick Note moved anywhere stops being one. */
    suspend fun moveNotes(ids: Collection<Long>, folderId: Long?) = edit(ids) { it.copy(folderId = folderId, quick = false) }

    suspend fun setOptions(id: Long, change: (NotesNoteEntity) -> NotesNoteEntity) = edit(listOf(id), change)

    private suspend fun edit(ids: Collection<Long>, change: (NotesNoteEntity) -> NotesNoteEntity) = db.withTransaction {
        dao.updateNotes(dao.getNotes(ids).map(change))
    }

    /** A copy next to the original, with copies of its attachment files. */
    suspend fun duplicate(id: Long, key: SecretKey? = null): Long? = db.withTransaction {
        val n = dao.getNote(id) ?: return@withTransaction null
        val doc = docOf(n, key) ?: return@withTransaction null
        val copies = doc.attachments.associate { a -> a.id to files.newId(a.id.substringAfterLast('.')) }
        copies.forEach { (from, to) -> files.file(from).takeIf { it.exists() }?.copyTo(files.file(to)) }
        val copied = doc.copy(blocks = doc.blocks.map { b -> b.attachment?.let { a -> b.copy(attachment = a.copy(id = copies.getValue(a.id))) } ?: b })
        val at = now()
        val json = MindfulJson.encodeToString(NoteDoc.serializer(), copied)
        dao.insertNote(
            n.copy(
                id = 0, createdAt = at, editedAt = at, pinned = false, files = filesOf(copied),
                body = if (n.locked) "" else json, sealed = if (n.locked) key?.let { NoteCrypto.encrypt(it, json) } else null,
                thumb = if (n.locked) null else NoteText.summary(copied).thumb,
            ),
        )
    }

    /** To Recently Deleted, where notes wait 30 days. */
    suspend fun trash(ids: Collection<Long>) = edit(ids) { it.copy(deletedAt = now(), pinned = false, deletedWithFolder = null) }

    /** Back from Recently Deleted; into no folder when its folder is gone. */
    suspend fun recover(ids: Collection<Long>) = db.withTransaction {
        val alive = dao.getFolders().filter { it.deletedAt == null }.map { it.id }.toSet()
        dao.updateNotes(dao.getNotes(ids).map { it.copy(deletedAt = null, deletedWithFolder = null, folderId = it.folderId?.takeIf { f -> f in alive }) })
    }

    suspend fun deleteForever(ids: Collection<Long>) = db.withTransaction { purge(dao.getNotes(ids)) }

    /** Empties Recently Deleted: every deleted note and folder. */
    suspend fun emptyTrash() = db.withTransaction {
        purge(dao.getAllNotes().filter { it.deletedAt != null })
        dao.deleteFolders(dao.getFolders().filter { it.deletedAt != null }.map { it.id })
    }

    /** Deletes what has been in Recently Deleted for more than [TRASH_DAYS] days, and unused files. */
    suspend fun purgeExpired() = db.withTransaction {
        val cutoff = now().minus(Duration.ofDays(TRASH_DAYS))
        purge(dao.getAllNotes().filter { it.deletedAt?.isBefore(cutoff) == true })
        dao.deleteFolders(dao.getFolders().filter { it.deletedAt?.isBefore(cutoff) == true }.map { it.id })
        files.deleteUnused(dao.allFiles().flatMap { it.split(',') }.filter { it.isNotEmpty() }.toSet(), now())
    }

    private suspend fun purge(notes: List<NotesNoteEntity>) {
        if (notes.isEmpty()) return
        dao.deleteNotes(notes.map { it.id })
        files.delete(notes.flatMap { it.files.split(',') }.filter { it.isNotEmpty() })
    }

    // ---- Note lock ----

    /** Sets the notes password (when there is none yet) and returns its key. */
    suspend fun setPassword(password: String): Result<SecretKey> {
        if (password.length < MIN_PASSWORD) return Result.failure(LockException(LockError.TOO_SHORT))
        val salt = NoteCrypto.newSalt()
        val key = NoteCrypto.deriveKey(password, salt)
        updateSettings { it.copy(lockSalt = salt, lockCheck = NoteCrypto.check(key)) }
        return Result.success(key)
    }

    /** The key for [password], or null when it's wrong (or none is set). */
    suspend fun unlock(password: String): SecretKey? {
        val s = currentSettings()
        if (!s.hasPassword) return null
        val key = NoteCrypto.deriveKey(password, s.lockSalt!!)
        return key.takeIf { NoteCrypto.check(it) == s.lockCheck }
    }

    /** New password: every locked note is sealed again with it. */
    suspend fun changePassword(old: String, new: String): Result<SecretKey> {
        if (new.length < MIN_PASSWORD) return Result.failure(LockException(LockError.TOO_SHORT))
        val oldKey = unlock(old) ?: return Result.failure(LockException(LockError.WRONG_PASSWORD))
        val salt = NoteCrypto.newSalt()
        val newKey = NoteCrypto.deriveKey(new, salt)
        db.withTransaction {
            dao.updateNotes(dao.getLockedNotes().mapNotNull { n ->
                val plain = n.sealed?.let { NoteCrypto.decrypt(oldKey, it) } ?: return@mapNotNull null
                n.copy(sealed = NoteCrypto.encrypt(newKey, plain))
            })
            dao.upsertSettings(currentSettings().copy(lockSalt = salt, lockCheck = NoteCrypto.check(newKey)))
        }
        return Result.success(newKey)
    }

    /** Removes the password; every locked note is opened for good. */
    suspend fun removePassword(password: String): Result<Unit> {
        val key = unlock(password) ?: return Result.failure(LockException(LockError.WRONG_PASSWORD))
        db.withTransaction {
            for (n in dao.getLockedNotes()) openForGood(n, key)
            dao.upsertSettings(currentSettings().copy(lockSalt = null, lockCheck = null))
        }
        return Result.success(Unit)
    }

    /** Locks a note with the notes password's [key]: its content is sealed and taken out of search. */
    suspend fun lockNote(id: Long, key: SecretKey) = db.withTransaction {
        val n = dao.getNote(id) ?: return@withTransaction
        if (n.locked) return@withTransaction
        dao.updateNote(n.copy(locked = true, sealed = NoteCrypto.encrypt(key, n.body), body = "", plain = "", preview = "", thumb = null))
    }

    /** Remove Lock: the note is stored readable again. */
    suspend fun removeLock(id: Long, key: SecretKey): Boolean = db.withTransaction {
        val n = dao.getNote(id) ?: return@withTransaction false
        openForGood(n, key)
    }

    private suspend fun openForGood(n: NotesNoteEntity, key: SecretKey): Boolean {
        val doc = docOf(n, key) ?: return false
        val s = NoteText.summary(doc)
        dao.updateNote(n.copy(locked = false, sealed = null, body = n.sealed?.let { NoteCrypto.decrypt(key, it) }.orEmpty(), preview = s.preview, plain = s.plain, thumb = s.thumb))
        return true
    }

    companion object {
        const val TRASH_DAYS = 30L
        const val MIN_PASSWORD = 6
    }
}

class LockException(val error: LockError) : Exception(error.name)
