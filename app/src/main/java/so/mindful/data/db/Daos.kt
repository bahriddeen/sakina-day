package so.mindful.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import so.mindful.planner.Category
import so.mindful.prayer.Prayer

@Dao
interface ActivityDao {
    @Query("SELECT * FROM activity WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeActive(): Flow<List<ActivityEntity>>

    @Query("SELECT * FROM activity ORDER BY id")
    suspend fun getAll(): List<ActivityEntity>

    /** Every part of one habit: the first part ([key]) and the parts continued from it. */
    @Query("SELECT * FROM activity WHERE id = :key OR seriesId = :key ORDER BY id")
    suspend fun getSeries(key: Long): List<ActivityEntity>

    @Query("SELECT * FROM activity WHERE id = :id")
    suspend fun getById(id: Long): ActivityEntity?

    @Insert suspend fun insert(entity: ActivityEntity): Long
    @Insert suspend fun insertAll(entities: List<ActivityEntity>)
    @Update suspend fun update(entity: ActivityEntity)

    @Query("DELETE FROM activity WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM activity") suspend fun deleteAll()

    @Query("SELECT durationMin FROM activity WHERE title = :title COLLATE NOCASE ORDER BY createdAt DESC LIMIT 1")
    suspend fun lastDurationFor(title: String): Int?

    @Query("SELECT category FROM activity WHERE title = :title COLLATE NOCASE ORDER BY createdAt DESC LIMIT 1")
    suspend fun lastCategoryFor(title: String): Category?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM activity")
    suspend fun maxSortOrder(): Int
}

@Dao
interface OverrideDao {
    @Query("SELECT * FROM occurrence_override WHERE (date BETWEEN :from AND :to) OR (movedToDate BETWEEN :from AND :to)")
    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<OccurrenceOverrideEntity>>

    @Query("SELECT * FROM occurrence_override WHERE status = 'DONE' AND date BETWEEN :from AND :to")
    fun observeDone(from: LocalDate, to: LocalDate): Flow<List<OccurrenceOverrideEntity>>

    @Query("SELECT * FROM occurrence_override WHERE status = 'DONE'")
    fun observeAllDone(): Flow<List<OccurrenceOverrideEntity>>

    @Query("SELECT * FROM occurrence_override WHERE status = 'SKIPPED'")
    fun observeAllSkipped(): Flow<List<OccurrenceOverrideEntity>>

    @Query("SELECT * FROM occurrence_override WHERE status = 'SLIPPED'")
    fun observeAllSlipped(): Flow<List<OccurrenceOverrideEntity>>

    @Query("SELECT * FROM occurrence_override WHERE activityId = :activityId AND date = :date")
    suspend fun get(activityId: Long, date: LocalDate): OccurrenceOverrideEntity?

    @Query("SELECT * FROM occurrence_override ORDER BY activityId, date")
    suspend fun getAll(): List<OccurrenceOverrideEntity>

    @Query("SELECT * FROM occurrence_override WHERE activityId = :activityId")
    suspend fun getForActivity(activityId: Long): List<OccurrenceOverrideEntity>

    @Query("SELECT * FROM occurrence_override WHERE activityId = :activityId AND date >= :from")
    suspend fun getForActivityFrom(activityId: Long, from: LocalDate): List<OccurrenceOverrideEntity>

    @Query("DELETE FROM occurrence_override WHERE activityId = :activityId AND date >= :from")
    suspend fun deleteForActivityFrom(activityId: Long, from: LocalDate)

    @Upsert suspend fun upsert(entity: OccurrenceOverrideEntity)
    @Insert suspend fun insertAll(entities: List<OccurrenceOverrideEntity>)

    @Query("DELETE FROM occurrence_override WHERE activityId = :activityId AND date = :date")
    suspend fun delete(activityId: Long, date: LocalDate)

    @Query("DELETE FROM occurrence_override") suspend fun deleteAll()
}

@Dao
interface PrayerLogDao {
    @Query("SELECT * FROM prayer_log WHERE date BETWEEN :from AND :to")
    fun observeRange(from: LocalDate, to: LocalDate): Flow<List<PrayerLogEntity>>

    @Query("SELECT * FROM prayer_log ORDER BY date, prayer")
    suspend fun getAll(): List<PrayerLogEntity>

    @Upsert suspend fun upsert(entity: PrayerLogEntity)
    @Insert suspend fun insertAll(entities: List<PrayerLogEntity>)

    @Query("DELETE FROM prayer_log WHERE date = :date AND prayer = :prayer")
    suspend fun delete(date: LocalDate, prayer: Prayer)

    @Query("DELETE FROM prayer_log") suspend fun deleteAll()
}

@Dao
interface BookDao {
    @Query("SELECT * FROM book ORDER BY id")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM book ORDER BY id")
    suspend fun getAll(): List<BookEntity>

    @Query("SELECT * FROM book WHERE id = :id")
    suspend fun getById(id: Long): BookEntity?

    @Insert suspend fun insert(entity: BookEntity): Long
    @Insert suspend fun insertAll(entities: List<BookEntity>)
    @Update suspend fun update(entity: BookEntity)

    @Query("DELETE FROM book WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM book") suspend fun deleteAll()

    @Query("SELECT * FROM book_log WHERE bookId = :bookId ORDER BY date")
    fun observeLog(bookId: Long): Flow<List<BookLogEntity>>

    @Query("SELECT * FROM book_log WHERE bookId = :bookId ORDER BY date")
    suspend fun getLog(bookId: Long): List<BookLogEntity>

    @Query("SELECT * FROM book_log WHERE bookId = :bookId AND date = :date")
    suspend fun getLogDay(bookId: Long, date: java.time.LocalDate): BookLogEntity?

    @androidx.room.Upsert suspend fun upsertLog(entry: BookLogEntity)
    @Query("DELETE FROM book_log WHERE bookId = :bookId AND date = :date") suspend fun deleteLogDay(bookId: Long, date: java.time.LocalDate)
    @Insert suspend fun insertLogs(entries: List<BookLogEntity>)
    @Query("SELECT * FROM book_log ORDER BY bookId, date") suspend fun getAllLogs(): List<BookLogEntity>
    @Query("DELETE FROM book_log") suspend fun deleteAllLogs()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM day_note WHERE ownerType = :type AND ownerId = :ownerId ORDER BY date DESC, id DESC")
    fun observe(type: NoteOwner, ownerId: Long): Flow<List<NoteEntity>>

    @Query("SELECT * FROM day_note WHERE ownerType = :type AND ownerId = :ownerId ORDER BY date DESC, id DESC")
    suspend fun get(type: NoteOwner, ownerId: Long): List<NoteEntity>

    @androidx.room.Upsert suspend fun upsert(note: NoteEntity): Long
    @Query("DELETE FROM day_note WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM day_note WHERE ownerType = :type AND ownerId = :ownerId") suspend fun deleteAllFor(type: NoteOwner, ownerId: Long)
    @Insert suspend fun insertAll(notes: List<NoteEntity>)
    @Query("SELECT * FROM day_note ORDER BY id") suspend fun getAll(): List<NoteEntity>
    @Query("DELETE FROM day_note") suspend fun deleteAll()
}
