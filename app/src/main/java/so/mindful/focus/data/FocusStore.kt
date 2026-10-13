@file:UseSerializers(InstantSerializer::class)

package so.mindful.focus.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import so.mindful.focus.FocusMode
import so.mindful.util.InstantSerializer

/** Single row (id 1); absent = defaults. */
@Serializable
@Entity(tableName = "focus_settings")
data class FocusSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val focusMin: Int,
    val shortBreakMin: Int,
    val longBreakMin: Int,
    val roundsUntilLongBreak: Int,
    val dailyGoal: Int,
    val autoStartBreaks: Boolean,
    val autoStartFocus: Boolean,
    val sound: Boolean,
    val vibrate: Boolean,
    val keepScreenOn: Boolean,
)

enum class FocusStatus { IDLE, RUNNING, PAUSED }

/** The live timer (single row, id 1), so it survives the app being closed or killed. Not part of backups. */
@Entity(tableName = "focus_state")
data class FocusStateEntity(
    @PrimaryKey val id: Int = 1,
    val status: FocusStatus,
    val mode: FocusMode,
    val round: Int,
    val startedAt: Instant?,
    val endsAt: Instant?,
    val remainingMs: Long?,
    val plannedMs: Long?,
    val label: String?,
)

@Serializable
@Entity(tableName = "focus_session", indices = [Index("startedAt")])
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mode: FocusMode,
    val startedAt: Instant,
    val endedAt: Instant,
    val plannedMs: Long,
    val focusedMs: Long,
    val completed: Boolean,
    val label: String?,
)

@Dao
interface FocusDao {
    @Query("SELECT * FROM focus_settings WHERE id = 1")
    fun observeSettings(): Flow<FocusSettingsEntity?>

    @Query("SELECT * FROM focus_settings WHERE id = 1")
    suspend fun getSettings(): FocusSettingsEntity?

    @Upsert suspend fun upsertSettings(settings: FocusSettingsEntity)

    @Query("SELECT * FROM focus_state WHERE id = 1")
    fun observeState(): Flow<FocusStateEntity?>

    @Query("SELECT * FROM focus_state WHERE id = 1")
    suspend fun getState(): FocusStateEntity?

    @Upsert suspend fun upsertState(state: FocusStateEntity)

    @Query("SELECT * FROM focus_session WHERE startedAt >= :from ORDER BY startedAt")
    fun observeSessionsSince(from: Instant): Flow<List<FocusSessionEntity>>

    @Query("SELECT label FROM focus_session WHERE label IS NOT NULL GROUP BY label ORDER BY MAX(startedAt) DESC LIMIT :limit")
    fun observeRecentLabels(limit: Int): Flow<List<String>>

    @Insert suspend fun insertSession(session: FocusSessionEntity): Long
    @Insert suspend fun insertSessions(sessions: List<FocusSessionEntity>)

    @Query("SELECT * FROM focus_session ORDER BY id") suspend fun getAllSessions(): List<FocusSessionEntity>
    @Query("DELETE FROM focus_session") suspend fun deleteSessions()
    @Query("DELETE FROM focus_settings") suspend fun deleteSettings()
    @Query("DELETE FROM focus_state") suspend fun deleteState()
}
