package uz.sakina.alarm.data

import androidx.room.withTransaction
import javax.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmLimits
import uz.sakina.alarm.AlarmTime
import uz.sakina.data.db.MindfulDatabase
import uz.sakina.more.MiniAppBackup
import uz.sakina.util.MindfulJson

/** Brings the alarm clock in line with the alarms after they changed. */
fun interface AlarmRearm {
    suspend fun rearm()
}

@Serializable
data class AlarmBackupData(val alarms: List<Alarm> = emptyList(), val codes: List<AlarmCode> = emptyList())

/** Alarms and saved codes. What is ringing right now is not backed up, and an import doesn't end it. */
class AlarmBackup @Inject constructor(
    private val db: MindfulDatabase,
    private val repo: AlarmRepository,
    private val alarmClock: AlarmRearm,
) : MiniAppBackup {
    private val dao = db.alarmDao()
    override val key = "alarm"

    override suspend fun export(): JsonElement =
        MindfulJson.encodeToJsonElement(AlarmBackupData.serializer(), AlarmBackupData(repo.all(), dao.codes()))

    override fun isValid(data: JsonElement): Boolean {
        val d = read(data) ?: return false
        return d.alarms.map { it.id }.distinct().size == d.alarms.size &&
            d.alarms.all { it.time !is AlarmTime.Fixed || it.time.minuteOfDay in 0 until 24 * 60 } &&
            d.codes.map { it.id }.distinct().size == d.codes.size &&
            d.codes.map { it.value }.distinct().size == d.codes.size &&
            d.codes.all { it.value.isNotBlank() }
    }

    override suspend fun restore(data: JsonElement?) = db.withTransaction {
        dao.deleteAll()
        dao.deleteCodes()
        val d = data?.let(::read) ?: return@withTransaction
        dao.insertCodes(d.codes.take(AlarmLimits.CODES))
        d.alarms.take(AlarmLimits.ALARMS).forEach { dao.upsert(it.sanitized().toEntity()) }
    }

    override suspend fun afterRestore() = alarmClock.rearm()

    private fun read(data: JsonElement) = runCatching { MindfulJson.decodeFromJsonElement(AlarmBackupData.serializer(), data) }.getOrNull()
}
