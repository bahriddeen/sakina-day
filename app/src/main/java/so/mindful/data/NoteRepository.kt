package so.mindful.data

import androidx.room.withTransaction
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import so.mindful.data.db.MindfulDatabase
import so.mindful.data.db.NoteEntity
import so.mindful.data.db.NoteOwner

data class DayNote(val id: Long, val date: LocalDate, val text: String)

/** One note per day for a habit (keyed by its series, so schedule changes keep notes) or a book. */
@Singleton
class NoteRepository @Inject constructor(private val db: MindfulDatabase) {
    private val notes = db.noteDao()

    fun observe(owner: NoteOwner, ownerId: Long): Flow<List<DayNote>> =
        notes.observe(owner, ownerId).map { list -> list.map { DayNote(it.id, it.date, it.text) } }

    /** Saves the day's note; blank text removes it. */
    suspend fun save(owner: NoteOwner, ownerId: Long, date: LocalDate, text: String, now: Instant) = db.withTransaction {
        val existing = notes.get(owner, ownerId).firstOrNull { it.date == date }
        val clean = text.trim()
        when {
            clean.isEmpty() -> existing?.let { notes.delete(it.id) }
            existing != null -> notes.upsert(existing.copy(text = clean))
            else -> notes.upsert(NoteEntity(0, owner, ownerId, date, clean, now))
        }
        Unit
    }
}
