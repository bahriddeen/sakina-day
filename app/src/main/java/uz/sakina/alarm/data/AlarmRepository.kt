package uz.sakina.alarm.data

import androidx.room.withTransaction
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmLimits
import uz.sakina.alarm.AlarmTask
import uz.sakina.data.db.MindfulDatabase

/** The alarms and the saved codes. Ringing works from a copy of these (RingFile), because the database is locked before unlock. */
@Singleton
class AlarmRepository @Inject constructor(private val db: MindfulDatabase) {
    private val dao = db.alarmDao()

    val alarms: Flow<List<Alarm>> = dao.observe().map { list -> list.mapNotNull { it.toDomain() } }
    val codes: Flow<List<AlarmCode>> = dao.observeCodes()

    suspend fun all(): List<Alarm> = dao.all().mapNotNull { it.toDomain() }

    suspend fun get(id: Long): Alarm? = dao.get(id)?.toDomain()

    /** Returns its id, or null when there are already [AlarmLimits.ALARMS]. A deleted alarm saved again keeps its id. */
    suspend fun save(alarm: Alarm): Long? = db.withTransaction {
        val known = alarm.id != 0L && dao.get(alarm.id) != null
        if (!known && dao.count() >= AlarmLimits.ALARMS) return@withTransaction null
        val row = dao.upsert(alarm.sanitized().toEntity())
        if (known) alarm.id else row
    }

    suspend fun setEnabled(id: Long, on: Boolean, now: Instant) = db.withTransaction {
        val alarm = dao.get(id) ?: return@withTransaction
        dao.upsert(if (on) alarm.copy(enabled = true, since = now) else alarm.copy(enabled = false))
    }

    /** Returns it as it was, to put back with [save]. */
    suspend fun delete(id: Long): Alarm? = db.withTransaction {
        get(id).also { dao.delete(id) }
    }

    /** Every code's value by id. */
    suspend fun allCodes(): Map<Long, String> = dao.codes().associate { it.id to it.value }

    /** Returns its id (the known one's, if this code was saved before), or null when there are already [AlarmLimits.CODES]. */
    suspend fun addCode(name: String, value: String): Long? = db.withTransaction {
        dao.codeWith(value)?.let { return@withTransaction it.id }
        if (dao.codes().size >= AlarmLimits.CODES) return@withTransaction null
        dao.insertCode(AlarmCode(name = name.trim().take(AlarmLimits.LABEL), value = value))
    }

    suspend fun renameCode(id: Long, name: String) = dao.renameCode(id, name.trim().take(AlarmLimits.LABEL))

    suspend fun alarmsUsing(codeId: Long): List<Alarm> =
        all().filter { alarm -> alarm.tasks.any { it is AlarmTask.Code && codeId in it.codeIds } }

    /** A task left with no code stays in its alarm: it becomes math when it rings. */
    suspend fun deleteCode(id: Long) = db.withTransaction {
        for (alarm in alarmsUsing(id)) {
            val tasks = alarm.tasks.map { if (it is AlarmTask.Code) it.copy(codeIds = it.codeIds - id) else it }
            dao.upsert(alarm.copy(tasks = tasks).toEntity())
        }
        dao.deleteCode(id)
    }
}
