@file:UseSerializers(LocalDateSerializer::class, InstantSerializer::class)

package uz.sakina.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import uz.sakina.planner.Category
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.prayer.Prayer
import uz.sakina.util.InstantSerializer
import uz.sakina.util.LocalDateSerializer

@Serializable
@Entity(tableName = "activity")
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: Category,
    /** Set for prayer-anchored activities; null for fixed-time ones. */
    val anchorPrayer: Prayer?,
    val fixedMinuteOfDay: Int?,
    val durationMin: Int,
    val ruleJson: String,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val sortOrder: Int,
    val createdAt: Instant,
    val archived: Boolean,
    /** Links the parts of one habit after a schedule change (schema v3). */
    val seriesId: Long? = null,
    /** Position in the Habits list, chosen by the user (schema v5); null = after the ordered ones. */
    val habitOrder: Int? = null,
    // Schema v6: habit look and kind.
    @ColumnInfo(defaultValue = "BUILD") val kind: uz.sakina.planner.HabitKind = uz.sakina.planner.HabitKind.BUILD,
    val iconKey: String? = null,
    val colorKey: String? = null,
    val description: String? = null,
    val streakGoal: Int? = null,
    /** Schema v8: a repeating task shows on the Habits tab only when tracked; tasks from before v8 all are. */
    @ColumnInfo(defaultValue = "1") val trackHabit: Boolean = true,
)

@Serializable
@Entity(
    tableName = "occurrence_override",
    primaryKeys = ["activityId", "date"],
    foreignKeys = [ForeignKey(ActivityEntity::class, ["id"], ["activityId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("date"), Index("movedToDate")],
)
data class OccurrenceOverrideEntity(
    val activityId: Long,
    val date: LocalDate,
    val status: OccurrenceStatus?,
    val doneAt: Instant?,
    val movedToDate: LocalDate?,
    val sortOrderOverride: Int?,
    /** Minutes the activity had when this occurrence was marked done (schema v2). */
    val doneMinutes: Int? = null,
)

@Serializable
@Entity(tableName = "prayer_log", primaryKeys = ["date", "prayer"])
data class PrayerLogEntity(val date: LocalDate, val prayer: Prayer, val prayedAt: Instant)

@Serializable
@Entity(tableName = "book")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val totalPages: Int,
    val currentPage: Int,
    val startedAt: Instant,
    val finishedAt: Instant?,
    // Schema v6: book look.
    val iconKey: String? = null,
    val colorKey: String? = null,
    val description: String? = null,
)

/** Pages read on one day (schema v6). Kept from v6 on; earlier days weren't recorded. */
@Serializable
@Entity(
    tableName = "book_log",
    primaryKeys = ["bookId", "date"],
    foreignKeys = [ForeignKey(BookEntity::class, ["id"], ["bookId"], onDelete = ForeignKey.CASCADE)],
)
data class BookLogEntity(val bookId: Long, val date: LocalDate, val pages: Int)

enum class NoteOwner { HABIT, BOOK }

/** A note on one day of a habit (owner = the habit's series key) or a book (schema v6). */
@Serializable
@Entity(tableName = "day_note", indices = [Index("ownerType", "ownerId", "date")])
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerType: NoteOwner,
    val ownerId: Long,
    val date: LocalDate,
    val text: String,
    val createdAt: Instant,
)
