package uz.sakina.alarm.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.alarm.AlarmLimits
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingSession
import uz.sakina.alarm.RingTimes
import uz.sakina.alarm.data.AlarmCode
import uz.sakina.alarm.data.AlarmRepository
import uz.sakina.alarm.platform.AlarmController
import uz.sakina.alarm.platform.RingFile
import uz.sakina.data.settings.AppSettings
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.prayer.AdhanPrayerTimesSource
import uz.sakina.prayer.DayScheduleFactory
import uz.sakina.ui.clock
import uz.sakina.ui.state.DayStateSource
import uz.sakina.util.MindfulJson

sealed interface AlarmMessage {
    data class RingsIn(val time: Duration) : AlarmMessage
    data class Deleted(val alarm: Alarm) : AlarmMessage
    data object Locked : AlarmMessage
    data object TooMany : AlarmMessage
    data object TooManyCodes : AlarmMessage
    data object NoCity : AlarmMessage
    data object TestSoon : AlarmMessage
}

/** What the alarm screens have to say. The editor's last word is shown by the list it closes to. */
@Singleton
class AlarmMessages @Inject constructor() {
    private val state = MutableStateFlow<AlarmMessage?>(null)
    val current: StateFlow<AlarmMessage?> = state.asStateFlow()
    fun post(message: AlarmMessage) { state.value = message }
    fun shown() { state.value = null }
}

/** [time] is the alarm's next, also when it is off; null for a prayer alarm without a city. */
data class AlarmRow(val alarm: Alarm, val time: String?, val session: RingSession?, val locked: Boolean)

data class AlarmListUi(val prayer: List<AlarmRow> = emptyList(), val other: List<AlarmRow> = emptyList(), val hasCity: Boolean = true, val loaded: Boolean = false) {
    val isEmpty: Boolean get() = prayer.isEmpty() && other.isEmpty()
}

private fun prayersOf(s: AppSettings): DayScheduleFactory? = s.prayerSettings()?.let { DayScheduleFactory(AdhanPrayerTimesSource(it), it.zone) }

private val everyDay = (1..7).toSet()

/** Saves and deletes finish even if the screen that asked for them closes in that instant. */
private fun ViewModel.write(block: suspend () -> Unit) {
    viewModelScope.launch { withContext(NonCancellable + Dispatchers.IO) { block() } }
}

/** Brings the alarm clock up to date and says when the alarm will ring. */
private suspend fun AlarmController.announce(id: Long, file: RingFile, clock: Clock, messages: AlarmMessages) {
    changed(id)
    val d = file.data.value
    val copy = d.alarms.firstOrNull { it.alarm.id == id } ?: return
    val now = clock.instant()
    val next = d.next(copy, now)
    if (next != null) messages.post(AlarmMessage.RingsIn(Duration.between(now, next.at)))
    else if (copy.alarm.time is AlarmTime.AtPrayer) messages.post(AlarmMessage.NoCity)
}

@HiltViewModel
class AlarmListViewModel @Inject constructor(
    private val repo: AlarmRepository,
    private val controller: AlarmController,
    private val file: RingFile,
    dayState: DayStateSource,
    private val clock: Clock,
    private val messages: AlarmMessages,
) : ViewModel() {
    val message: StateFlow<AlarmMessage?> = messages.current

    /** Anew every minute, so a prayer's next time rolls over to tomorrow while the list is open. */
    val ui: StateFlow<AlarmListUi> = combine(repo.alarms, file.data.map { it.state }, dayState.state) { alarms, state, day ->
        val prayers = prayersOf(day.settings)
        val rows = alarms.map { a ->
            AlarmRow(a, timeOf(a, prayers), state.sessions.firstOrNull { it.alarm.id == a.id && !it.test }, RingEngine.locked(state, a.id))
        }
        val (fixed, prayer) = rows.sortedWith(compareBy({ it.time ?: "99" }, { it.alarm.id })).partition { it.alarm.time is AlarmTime.Fixed }
        AlarmListUi(prayer, fixed, prayers != null, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlarmListUi())

    private fun timeOf(a: Alarm, prayers: DayScheduleFactory?): String? = when (val t = a.time) {
        is AlarmTime.Fixed -> clock(t.minuteOfDay)
        is AlarmTime.AtPrayer -> RingTimes.next(a.copy(since = Instant.EPOCH, days = a.days.ifEmpty { everyDay }), clock.zone, prayers, clock.instant())
            ?.let { clock(it.at, clock.zone) }
    }

    private fun locked(id: Long): Boolean = RingEngine.locked(file.data.value.state, id).also { if (it) messages.post(AlarmMessage.Locked) }

    /** Whether the alarm may be opened for editing now; says so if not. */
    fun mayEdit(id: Long): Boolean = !locked(id)

    fun toggle(id: Long, on: Boolean) {
        if (locked(id)) return
        write {
            repo.setEnabled(id, on, clock.instant())
            if (on) controller.announce(id, file, clock, messages) else controller.changed(id)
        }
    }

    fun delete(id: Long) {
        if (locked(id)) return
        write {
            val gone = repo.delete(id)
            controller.changed(id)
            if (gone != null) messages.post(AlarmMessage.Deleted(gone))
        }
    }

    fun undo(alarm: Alarm) = write {
        repo.save(alarm)
        controller.sync()
    }

    fun addFajr() = write {
        val id = repo.save(Alarm(time = AlarmTime.AtPrayer(AlarmAnchor.FAJR, -20), days = everyDay, since = clock.instant()))
        if (id == null) messages.post(AlarmMessage.TooMany) else controller.announce(id, file, clock, messages)
    }

    fun shown() = messages.shown()
}

@HiltViewModel
class AlarmEditViewModel @Inject constructor(
    private val saved: SavedStateHandle,
    private val repo: AlarmRepository,
    private val controller: AlarmController,
    private val file: RingFile,
    private val settings: SettingsRepository,
    private val clock: Clock,
    private val messages: AlarmMessages,
) : ViewModel() {
    private val id: Long = saved["id"] ?: 0L
    val isNew: Boolean = id == 0L

    private val state = MutableStateFlow(restored() ?: clock.instant().atZone(clock.zone).let { Alarm(id = id, time = AlarmTime.Fixed(it.hour * 60 + it.minute)) })
    val draft: StateFlow<Alarm> = state.asStateFlow()

    /** False until an existing alarm has been read, so its screen doesn't flash the defaults. */
    val ready: StateFlow<Boolean> get() = isReady.asStateFlow()
    private val isReady = MutableStateFlow(isNew || restored() != null)

    val codes: StateFlow<List<AlarmCode>> = repo.codes.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val hasCity: StateFlow<Boolean> = settings.settings.map { it.prayerSettings() != null }.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** When the alarm would ring next if it were saved now. */
    val next: StateFlow<Instant?> = combine(draft, settings.settings) { d, s ->
        val now = clock.instant()
        RingTimes.next(d.copy(since = now), clock.zone, prayersOf(s), now)?.at
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val message: StateFlow<AlarmMessage?> = messages.current
    fun shown() = messages.shown()

    init {
        if (!isReady.value) viewModelScope.launch {
            repo.get(id)?.let { state.value = it }
            isReady.value = true
        }
    }

    private fun restored(): Alarm? = saved.get<String>(DRAFT)?.let { runCatching { MindfulJson.decodeFromString(Alarm.serializer(), it) }.getOrNull() }

    fun update(change: (Alarm) -> Alarm) {
        state.value = change(state.value)
        saved[DRAFT] = MindfulJson.encodeToString(Alarm.serializer(), state.value)
    }

    fun setHard(on: Boolean) = update { it.copy(hard = on, tasks = if (on && it.tasks.isEmpty()) listOf(AlarmTask.Math()) else it.tasks) }

    /** Its place, or null when there are already three. */
    fun addTask(task: AlarmTask): Int? {
        if (state.value.tasks.size >= AlarmLimits.TASKS) return null
        update { it.copy(tasks = it.tasks + task) }
        return state.value.tasks.lastIndex
    }

    fun setTask(index: Int, task: AlarmTask) = update { a -> a.copy(tasks = a.tasks.mapIndexed { i, t -> if (i == index) task.sanitized() else t }) }

    /** A hard alarm with no task left is an ordinary one, and says so. */
    fun removeTask(index: Int) = update { a ->
        val tasks = a.tasks.filterIndexed { i, _ -> i != index }
        a.copy(tasks = tasks, hard = a.hard && tasks.isNotEmpty())
    }

    /** [defaultPhrase] replaces a typing task's empty phrase. */
    fun save(defaultPhrase: String = "", onSaved: () -> Unit) {
        if (locked()) return
        viewModelScope.launch {
            val done = withContext(NonCancellable + Dispatchers.IO) {
                val newId = repo.save(ready(defaultPhrase).copy(enabled = true, since = clock.instant()))
                if (newId == null) messages.post(AlarmMessage.TooMany) else controller.announce(newId, file, clock, messages)
                newId != null
            }
            if (done) onSaved()
        }
    }

    fun delete(onDeleted: () -> Unit) {
        if (locked()) return
        viewModelScope.launch {
            withContext(NonCancellable + Dispatchers.IO) {
                val gone = repo.delete(id)
                controller.changed(id)
                if (gone != null) messages.post(AlarmMessage.Deleted(gone))
            }
            onDeleted()
        }
    }

    fun test(defaultPhrase: String = "") = write {
        controller.ringTest(ready(defaultPhrase))
        messages.post(AlarmMessage.TestSoon)
    }

    /** Saves a scanned code and picks it for the task at [index]. */
    fun addCode(index: Int, name: String, value: String) = write {
        val codeId = repo.addCode(name, value)
        if (codeId == null) messages.post(AlarmMessage.TooManyCodes)
        else (state.value.tasks.getOrNull(index) as? AlarmTask.Code)?.let { setTask(index, AlarmTask.Code((it.codeIds + codeId).distinct())) }
    }

    fun deleteCode(codeId: Long) = write {
        repo.deleteCode(codeId)
        update { a -> a.copy(tasks = a.tasks.map { if (it is AlarmTask.Code) it.copy(codeIds = it.codeIds - codeId) else it }) }
    }

    suspend fun alarmsUsing(codeId: Long): Int = repo.alarmsUsing(codeId).size

    /** Whether the code of a scan is already saved: its id. */
    suspend fun knownCode(value: String): Long? = repo.codes.first().firstOrNull { it.value == value }?.id

    private fun ready(defaultPhrase: String): Alarm = state.value.let { a ->
        a.copy(tasks = a.tasks.map { if (it is AlarmTask.Typing && it.phrase.isBlank()) it.copy(phrase = defaultPhrase) else it }).sanitized()
    }

    /** It may have started to ring while it was being edited. */
    private fun locked(): Boolean = (!isNew && RingEngine.locked(file.data.value.state, id)).also { if (it) messages.post(AlarmMessage.Locked) }

    private companion object {
        const val DRAFT = "draft"
    }
}
