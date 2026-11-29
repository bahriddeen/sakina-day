package uz.sakina.alarm.platform

import android.util.AtomicFile
import java.io.File
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.Occurrence
import uz.sakina.alarm.RingPhase
import uz.sakina.alarm.RingSession
import uz.sakina.alarm.RingState
import uz.sakina.util.MindfulJson

/** An alarm that is on, with the codes its tasks need and its rings for the next two weeks. */
@Serializable
data class RingAlarm(val alarm: Alarm, val codes: Map<Long, String> = emptyMap(), val upcoming: List<Occurrence> = emptyList())

/**
 * Everything needed to ring without the database or the settings.
 *
 * - [handled]: each alarm's last ring, by day, so a prayer time that moves later after it rang doesn't ring again.
 * - [turnOff]: once-only alarms that rang, to be switched off in the database once it can be opened.
 * - [codeNames]: what the saved codes are called, to say which to scan.
 * - [savedVolume]: the phone's alarm volume from before the ringing, to put back.
 * - [boot]: the phone's start this was last used in. [armed]: request codes given to AlarmManager. [test]: a test about to ring.
 */
@Serializable
data class RingData(
    val alarms: List<RingAlarm> = emptyList(),
    val state: RingState = RingState(),
    val handled: Map<Long, Occurrence> = emptyMap(),
    val turnOff: Set<Long> = emptySet(),
    val language: String = "",
    val codeNames: Map<Long, String> = emptyMap(),
    val savedVolume: Int? = null,
    val boot: Int = 0,
    val armed: Set<Int> = emptySet(),
    val test: RingAlarm? = null,
) {
    /** [ra]'s next ring after [now], leaving out the day it has already rung. */
    fun next(ra: RingAlarm, now: Instant): Occurrence? =
        ra.upcoming.filter { it.at > now && !rang(ra.alarm.id, it) }.minByOrNull { it.at }

    /** The next ring of all. */
    fun next(now: Instant): Occurrence? = alarms.mapNotNull { next(it, now) }.minByOrNull { it.at }

    fun rang(alarmId: Long, o: Occurrence): Boolean = handled[alarmId]?.let { !o.day.isAfter(it.day) } ?: false
}

/**
 * [RingData] as one JSON file in device-protected storage, which can be read after a restart before the phone is
 * unlocked. Writes are atomic, and a part that can't be read is left out without losing the rest.
 */
class RingFile(path: File) {
    private val file = AtomicFile(path)
    private val mutex = Mutex()
    private val state by lazy { MutableStateFlow(read()) }

    val data: StateFlow<RingData> get() = state.asStateFlow()

    /** An alarm is ringing right now (not snoozed, not asking). */
    val isRinging: Boolean get() = data.value.state.front?.phase == RingPhase.RINGING

    suspend fun update(step: (RingData) -> RingData): RingData = mutex.withLock {
        val changed = step(state.value)
        if (changed != state.value) {
            write(changed)
            state.value = changed
        }
        changed
    }

    private fun write(data: RingData) {
        file.baseFile.parentFile?.mkdirs()
        val out = file.startWrite()
        try {
            out.write(MindfulJson.encodeToString(RingData.serializer(), data).toByteArray())
            file.finishWrite(out)
        } catch (e: java.io.IOException) {
            file.failWrite(out)
        }
    }

    private fun read(): RingData {
        val text = try {
            file.readFully().decodeToString()
        } catch (_: java.io.IOException) {
            return RingData()
        }
        val json = runCatching { MindfulJson.parseToJsonElement(text) as JsonObject }.getOrNull() ?: return RingData()
        fun <T> field(name: String, from: DeserializationStrategy<T>): T? = json[name]?.let { decode(it, from) }
        fun <T> each(element: JsonElement?, from: DeserializationStrategy<T>): List<T> = (element as? JsonArray).orEmpty().mapNotNull { decode(it, from) }
        return RingData(
            alarms = each(json["alarms"], RingAlarm.serializer()),
            state = RingState(each((json["state"] as? JsonObject)?.get("sessions"), RingSession.serializer())),
            handled = field("handled", MapSerializer(Long.serializer(), Occurrence.serializer())).orEmpty(),
            turnOff = field("turnOff", SetSerializer(Long.serializer())).orEmpty(),
            language = field("language", String.serializer()).orEmpty(),
            codeNames = field("codeNames", MapSerializer(Long.serializer(), String.serializer())).orEmpty(),
            savedVolume = field("savedVolume", Int.serializer()),
            boot = field("boot", Int.serializer()) ?: 0,
            armed = field("armed", SetSerializer(Int.serializer())).orEmpty(),
            test = field("test", RingAlarm.serializer()),
        )
    }

    private fun <T> decode(element: JsonElement, from: DeserializationStrategy<T>): T? =
        runCatching { MindfulJson.decodeFromJsonElement(from, element) }.getOrNull()
}
