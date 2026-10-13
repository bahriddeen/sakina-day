@file:UseSerializers(LocalDateSerializer::class, InstantSerializer::class)

package so.mindful.qazo.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import so.mindful.qazo.Gender
import so.mindful.qazo.PeriodKind
import so.mindful.qazo.QazoPrayer
import so.mindful.util.InstantSerializer
import so.mindful.util.LocalDateSerializer

/** Single row (id 1). Its presence means the tracker has been started. */
@Serializable
@Entity(tableName = "qazo_profile")
data class QazoProfileEntity(
    @PrimaryKey val id: Int = 1,
    val birthDate: LocalDate?,
    val gender: Gender?,
    val pubertyAge: Int?,
    val startAge: Int?,
    val avgHayzDays: Int?,
    val includeWitr: Boolean,
    val dailyGoal: Int,
)

/** Remaining = baseline + added − made up, so history can be shown and undone without losing the total. */
@Serializable
@Entity(tableName = "qazo_counter")
data class QazoCounterEntity(@PrimaryKey val prayer: QazoPrayer, val baseline: Int)

enum class QazoLogKind { MADE_UP, ADDED }

@Serializable
@Entity(tableName = "qazo_log", indices = [Index("at")])
data class QazoLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val prayer: QazoPrayer,
    val kind: QazoLogKind,
    val count: Int,
    val at: Instant,
)

@Serializable
@Entity(tableName = "qazo_period")
data class QazoPeriodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val kind: PeriodKind,
    val startDate: LocalDate,
    val endDate: LocalDate,
)

@Serializable
@Entity(tableName = "qazo_reminder")
data class QazoReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val minuteOfDay: Int,
    val enabled: Boolean,
)

data class QazoLogTotal(val prayer: QazoPrayer, val kind: QazoLogKind, val total: Int)

@Dao
interface QazoDao {
    @Query("SELECT * FROM qazo_profile WHERE id = 1")
    fun observeProfile(): Flow<QazoProfileEntity?>

    @Query("SELECT * FROM qazo_profile WHERE id = 1")
    suspend fun getProfile(): QazoProfileEntity?

    @Upsert suspend fun upsertProfile(profile: QazoProfileEntity)

    @Query("SELECT * FROM qazo_counter")
    fun observeCounters(): Flow<List<QazoCounterEntity>>

    @Query("SELECT * FROM qazo_counter")
    suspend fun getCounters(): List<QazoCounterEntity>

    @Upsert suspend fun upsertCounters(counters: List<QazoCounterEntity>)

    @Query("SELECT prayer, kind, SUM(count) AS total FROM qazo_log GROUP BY prayer, kind")
    fun observeTotals(): Flow<List<QazoLogTotal>>

    @Query("SELECT prayer, kind, SUM(count) AS total FROM qazo_log GROUP BY prayer, kind")
    suspend fun getTotals(): List<QazoLogTotal>

    @Query("SELECT * FROM qazo_log WHERE at >= :from ORDER BY at")
    fun observeLogSince(from: Instant): Flow<List<QazoLogEntity>>

    @Query("SELECT * FROM qazo_log ORDER BY at DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<QazoLogEntity>>

    @Insert suspend fun insertLog(entry: QazoLogEntity): Long
    @Query("DELETE FROM qazo_log WHERE id = :id") suspend fun deleteLog(id: Long)

    @Query("SELECT * FROM qazo_period ORDER BY startDate")
    fun observePeriods(): Flow<List<QazoPeriodEntity>>

    @Query("SELECT * FROM qazo_period ORDER BY startDate")
    suspend fun getPeriods(): List<QazoPeriodEntity>

    @Query("DELETE FROM qazo_period") suspend fun deletePeriods()
    @Insert suspend fun insertPeriods(periods: List<QazoPeriodEntity>)

    @Query("SELECT * FROM qazo_reminder ORDER BY minuteOfDay")
    fun observeReminders(): Flow<List<QazoReminderEntity>>

    @Query("SELECT * FROM qazo_reminder ORDER BY minuteOfDay")
    suspend fun getReminders(): List<QazoReminderEntity>

    @Upsert suspend fun upsertReminder(reminder: QazoReminderEntity): Long
    @Query("DELETE FROM qazo_reminder WHERE id = :id") suspend fun deleteReminder(id: Long)

    @Query("SELECT * FROM qazo_log ORDER BY id") suspend fun getAllLogs(): List<QazoLogEntity>
    @Insert suspend fun insertLogs(entries: List<QazoLogEntity>)
    @Insert suspend fun insertReminders(reminders: List<QazoReminderEntity>)

    @Query("DELETE FROM qazo_profile") suspend fun deleteProfile()
    @Query("DELETE FROM qazo_counter") suspend fun deleteCounters()
    @Query("DELETE FROM qazo_log") suspend fun deleteLogs()
    @Query("DELETE FROM qazo_reminder") suspend fun deleteReminders()
}
