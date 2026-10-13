@file:UseSerializers(LocalDateSerializer::class, InstantSerializer::class)

package so.mindful.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import so.mindful.planner.Category
import so.mindful.planner.OccurrenceStatus
import so.mindful.prayer.Prayer
import so.mindful.util.InstantSerializer
import so.mindful.util.LocalDateSerializer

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
)
