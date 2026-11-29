package uz.sakina.alarm.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.util.MindfulJson

/**
 * One alarm. A fixed time has [minuteOfDay]; a prayer time has [anchor] and [offsetMin]. [days] is a bit per weekday
 * (bit 0 = Monday), and [tasks] the hard alarm's tasks as JSON.
 */
@Entity(tableName = "alarm")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val enabled: Boolean,
    val minuteOfDay: Int?,
    val anchor: String?,
    val offsetMin: Int,
    val days: Int,
    val label: String,
    val sound: String,
    val snooze: Boolean,
    val snoozeMin: Int,
    val snoozeLimit: Int,
    val hard: Boolean,
    val tasks: String,
    val checkMin: Int,
    val wayOut: Int,
    val volume: Int,
    val riseSec: Int,
    val vibrate: Boolean,
    val since: Instant,
)

/** A barcode or QR code saved for the scan task. */
@Serializable
@Entity(tableName = "alarm_code")
data class AlarmCode(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val value: String,
)

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarm ORDER BY id") fun observe(): Flow<List<AlarmEntity>>
    @Query("SELECT * FROM alarm ORDER BY id") suspend fun all(): List<AlarmEntity>
    @Query("SELECT * FROM alarm WHERE id = :id") suspend fun get(id: Long): AlarmEntity?
    @Query("SELECT COUNT(*) FROM alarm") suspend fun count(): Int
    @Upsert suspend fun upsert(alarm: AlarmEntity): Long
    @Query("DELETE FROM alarm WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM alarm") suspend fun deleteAll()

    @Query("SELECT * FROM alarm_code ORDER BY name COLLATE NOCASE, id") fun observeCodes(): Flow<List<AlarmCode>>
    @Query("SELECT * FROM alarm_code ORDER BY id") suspend fun codes(): List<AlarmCode>
    @Query("SELECT * FROM alarm_code WHERE value = :value LIMIT 1") suspend fun codeWith(value: String): AlarmCode?
    @Insert suspend fun insertCode(code: AlarmCode): Long
    @Insert suspend fun insertCodes(codes: List<AlarmCode>)
    @Query("UPDATE alarm_code SET name = :name WHERE id = :id") suspend fun renameCode(id: Long, name: String)
    @Query("DELETE FROM alarm_code WHERE id = :id") suspend fun deleteCode(id: Long)
    @Query("DELETE FROM alarm_code") suspend fun deleteCodes()
}

internal fun Alarm.toEntity() = AlarmEntity(
    id = id, enabled = enabled,
    minuteOfDay = (time as? AlarmTime.Fixed)?.minuteOfDay,
    anchor = (time as? AlarmTime.AtPrayer)?.anchor?.name,
    offsetMin = (time as? AlarmTime.AtPrayer)?.offsetMin ?: 0,
    days = days.fold(0) { bits, day -> bits or (1 shl (day - 1)) },
    label = label, sound = sound, snooze = snooze, snoozeMin = snoozeMin, snoozeLimit = snoozeLimit, hard = hard,
    tasks = JsonArray(tasks.map { MindfulJson.encodeToJsonElement(AlarmTask.serializer(), it) }).toString(),
    checkMin = checkMin, wayOut = wayOut, volume = volume, riseSec = riseSec, vibrate = vibrate, since = since,
)

/** Null when its time is one this version doesn't know. A task it doesn't know is left out and the alarm stays. */
internal fun AlarmEntity.toDomain(): Alarm? {
    val time = when {
        minuteOfDay != null -> AlarmTime.Fixed(minuteOfDay)
        else -> AlarmTime.AtPrayer(AlarmAnchor.entries.firstOrNull { it.name == anchor } ?: return null, offsetMin)
    }
    return Alarm(
        id = id, enabled = enabled, time = time, days = (1..7).filter { days and (1 shl (it - 1)) != 0 }.toSet(), label = label, sound = sound,
        snooze = snooze, snoozeMin = snoozeMin, snoozeLimit = snoozeLimit, hard = hard, tasks = readTasks(tasks), checkMin = checkMin, wayOut = wayOut,
        volume = volume, riseSec = riseSec, vibrate = vibrate, since = since,
    ).sanitized()
}

private fun readTasks(json: String): List<AlarmTask> {
    val array = runCatching { MindfulJson.parseToJsonElement(json) as JsonArray }.getOrNull() ?: return emptyList()
    return array.mapNotNull { runCatching { MindfulJson.decodeFromJsonElement(AlarmTask.serializer(), it) }.getOrNull() }
}
