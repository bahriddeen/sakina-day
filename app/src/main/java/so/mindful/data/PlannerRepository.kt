package so.mindful.data

import androidx.room.withTransaction
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import so.mindful.data.db.ActivityEntity
import so.mindful.data.db.MindfulDatabase
import so.mindful.data.db.OccurrenceOverrideEntity
import so.mindful.data.db.PrayerLogEntity
import so.mindful.data.db.PrayerLogEntry
import so.mindful.data.db.toDomain
import so.mindful.data.db.toEntity
import so.mindful.planner.Activity
import so.mindful.planner.Category
import so.mindful.planner.OccurrenceOverride
import so.mindful.planner.OccurrenceStatus
import so.mindful.prayer.Prayer

@Singleton
class PlannerRepository @Inject constructor(private val db: MindfulDatabase) {
    private val activities = db.activityDao()
    private val overrides = db.overrideDao()
    private val prayerLog = db.prayerLogDao()

    fun observeActivities(): Flow<List<Activity>> =
        activities.observeActive().map { list -> list.map { it.toDomain() } }

    fun observeOverrides(from: LocalDate, to: LocalDate): Flow<List<OccurrenceOverride>> =
        overrides.observeRange(from, to).map { list -> list.map { it.toDomain() } }

    fun observeDone(from: LocalDate, to: LocalDate): Flow<List<OccurrenceOverride>> =
        overrides.observeDone(from, to).map { list -> list.map { it.toDomain() } }

    fun observeAllSlipped(): Flow<List<OccurrenceOverride>> =
        overrides.observeAllSlipped().map { list -> list.map { it.toDomain() } }

    fun observeAllSkipped(): Flow<List<OccurrenceOverride>> =
        overrides.observeAllSkipped().map { list -> list.map { it.toDomain() } }

    fun observeAllDone(): Flow<List<OccurrenceOverride>> =
        overrides.observeAllDone().map { list -> list.map { it.toDomain() } }

    /** Inserts when [activity] has id 0, otherwise updates. Returns the id. */
    suspend fun saveActivity(activity: Activity): Long =
        if (activity.id == 0L) activities.insert(activity.toEntity())
        else activity.id.also { activities.update(activity.toEntity()) }

    suspend fun deleteActivity(id: Long) = activities.delete(id)

    suspend fun getActivity(id: Long): Activity? = activities.getById(id)?.toDomain()

    /** False once the occurrence is done or skipped, or the activity is gone; reminders check this when they fire. */
    suspend fun isOccurrenceOpen(activityId: Long, date: LocalDate): Boolean {
        if (activities.getById(activityId) == null) return false
        return overrides.get(activityId, date)?.status == null
    }

    suspend fun statusOf(activityId: Long, date: LocalDate): OccurrenceStatus? = overrides.get(activityId, date)?.status

    /**
     * Everything needed to undo a delete: the row, the other parts of the same habit ([linked], after a
     * "from this day on" change) and all their per-day overrides.
     */
    data class ActivitySnapshot(
        val activity: ActivityEntity,
        val overrides: List<OccurrenceOverrideEntity>,
        val linked: List<ActivityEntity> = emptyList(),
        val notes: List<so.mindful.data.db.NoteEntity> = emptyList(),
    )

    suspend fun snapshotActivity(id: Long): ActivitySnapshot? {
        val entity = activities.getById(id) ?: return null
        val linked = activities.getSeries(entity.seriesId ?: entity.id).filter { it.id != id }
        val notes = db.noteDao().get(so.mindful.data.db.NoteOwner.HABIT, entity.seriesId ?: entity.id)
        return ActivitySnapshot(entity, (listOf(entity) + linked).flatMap { overrides.getForActivity(it.id) }, linked, notes)
    }

    /**
     * Ends [original] the day before [day] and continues it as [replacement] from [day]; marks already made
     * for [day] and later move to the new series. Returns the new id.
     */
    suspend fun splitActivity(original: Activity, day: LocalDate, replacement: Activity): Long = db.withTransaction {
        activities.update(original.copy(endDate = day.minusDays(1)).toEntity())
        val newId = activities.insert(replacement.copy(id = 0, startDate = day, seriesId = original.seriesKey).toEntity())
        val moved = overrides.getForActivityFrom(original.id, day)
        overrides.deleteForActivityFrom(original.id, day)
        overrides.insertAll(moved.map { it.copy(activityId = newId) })
        newId
    }

    /**
     * Ends a habit as of [today], keeping its history (Statistics, streaks, heatmap). If today's occurrence is already
     * done the habit ends tonight; otherwise it ends yesterday, so today shows nothing more.
     */
    suspend fun stopHabit(activityId: Long, today: LocalDate) = db.withTransaction {
        val a = activities.getById(activityId)?.toDomain() ?: return@withTransaction
        val doneToday = overrides.get(activityId, today)?.status == OccurrenceStatus.DONE
        activities.update(a.copy(endDate = if (doneToday) today else today.minusDays(1)).toEntity())
    }

    /** Cancels a stop (or an "until" date) that hasn't been reached yet. A habit that already ended is restarted instead. */
    suspend fun keepHabitGoing(activityId: Long, today: LocalDate) = db.withTransaction {
        val a = activities.getById(activityId)?.toDomain() ?: return@withTransaction
        val end = a.endDate ?: return@withTransaction
        if (end >= today) activities.update(a.copy(endDate = null).toEntity())
    }

    /**
     * Starts a stopped habit again as a new part of the same habit, so the days it was stopped are not counted as
     * missed. Starts tomorrow if it only ended tonight, so a day never has it twice. Returns the new part's id.
     */
    suspend fun restartHabit(activityId: Long, today: LocalDate): Long = db.withTransaction {
        val a = activities.getById(activityId)?.toDomain() ?: return@withTransaction activityId
        val start = maxOf(today, (a.endDate ?: today.minusDays(1)).plusDays(1))
        activities.insert(a.copy(id = 0, startDate = start, endDate = null, seriesId = a.seriesKey).toEntity())
    }

    /** Changes a habit's look (title, icon, colour, description, goal, kind) on every part of it. */
    suspend fun updateHabitLook(activityId: Long, change: (Activity) -> Activity) = db.withTransaction {
        val a = activities.getById(activityId)?.toDomain() ?: return@withTransaction
        val changed = change(a)
        activities.getSeries(a.seriesKey).map { it.toDomain() }.forEach { part ->
            activities.update(
                part.copy(
                    title = changed.title, iconKey = changed.iconKey, colorKey = changed.colorKey,
                    description = changed.description, streakGoal = changed.streakGoal, kind = changed.kind, category = changed.category,
                ).toEntity(),
            )
        }
    }

    /** The Habits list order, by each habit's current part; every part of a habit gets the same position. */
    suspend fun reorderHabits(currentIdsInOrder: List<Long>) = db.withTransaction {
        val all = activities.getAll().map { it.toDomain() }
        currentIdsInOrder.forEachIndexed { index, id ->
            val key = all.firstOrNull { it.id == id }?.seriesKey ?: return@forEachIndexed
            all.filter { it.seriesKey == key }.forEach { activities.update(it.copy(habitOrder = index).toEntity()) }
        }
    }

    /** "This day only" edit: a one-off replaces the routine's occurrence on [day], atomically. */
    suspend fun replaceOccurrence(originalId: Long, day: LocalDate, oneOff: Activity, now: Instant): Long = db.withTransaction {
        val id = activities.insert(oneOff.copy(id = 0).toEntity())
        setStatus(originalId, day, OccurrenceStatus.SKIPPED, now)
        id
    }

    /** Deletes the activity (every part of it, for a habit) and returns what is needed to undo it, in one transaction. */
    suspend fun deleteWithSnapshot(id: Long): ActivitySnapshot? = db.withTransaction {
        snapshotActivity(id)?.also { s ->
            (listOf(s.activity) + s.linked).forEach { activities.delete(it.id) }
            db.noteDao().deleteAllFor(so.mindful.data.db.NoteOwner.HABIT, s.activity.seriesId ?: s.activity.id)
        }
    }

    suspend fun restoreActivity(snapshot: ActivitySnapshot) = db.withTransaction {
        (listOf(snapshot.activity) + snapshot.linked).sortedBy { it.id }.forEach { activities.insert(it) }
        overrides.insertAll(snapshot.overrides)
        db.noteDao().insertAll(snapshot.notes)
    }

    suspend fun setStatus(activityId: Long, date: LocalDate, status: OccurrenceStatus?, now: Instant) =
        db.withTransaction {
            val current = overrides.get(activityId, date)
                ?: OccurrenceOverrideEntity(activityId, date, null, null, null, null)
            val done = status == OccurrenceStatus.DONE
            val next = current.copy(
                status = status,
                doneAt = if (done) now else null,
                doneMinutes = if (done) activities.getById(activityId)?.durationMin else null,
            )
            if (next.status == null && next.movedToDate == null && next.sortOrderOverride == null) {
                overrides.delete(activityId, date)
            } else {
                overrides.upsert(next)
            }
        }

    suspend fun reorder(date: LocalDate, orderedActivityIds: List<Long>) = db.withTransaction {
        orderedActivityIds.forEachIndexed { index, id ->
            val current = overrides.get(id, date) ?: OccurrenceOverrideEntity(id, date, null, null, null, null)
            overrides.upsert(current.copy(sortOrderOverride = index))
        }
    }

    fun observePrayerLog(from: LocalDate, to: LocalDate): Flow<List<PrayerLogEntry>> =
        prayerLog.observeRange(from, to).map { list -> list.map { it.toDomain() } }

    suspend fun setPrayed(date: LocalDate, prayer: Prayer, prayed: Boolean, now: Instant) {
        if (prayed) prayerLog.upsert(PrayerLogEntity(date, prayer, now)) else prayerLog.delete(date, prayer)
    }

    suspend fun lastDurationFor(title: String): Int? = activities.lastDurationFor(title.trim())

    suspend fun lastCategoryFor(title: String): Category? = activities.lastCategoryFor(title.trim())

    suspend fun nextSortOrder(): Int = activities.maxSortOrder() + 1
}
