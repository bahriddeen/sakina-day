package uz.sakina.alarm.platform

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.os.UserManagerCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.sakina.MainActivity
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.Occurrence
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingState
import uz.sakina.alarm.RingTimes
import uz.sakina.alarm.data.AlarmRearm
import uz.sakina.alarm.data.AlarmRepository
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.more.MiniAppLifecycle
import uz.sakina.prayer.AdhanPrayerTimesSource
import uz.sakina.prayer.DayScheduleFactory

/** What ringing needs from Android, apart from the alarm clock itself. */
interface RingPlatform {
    fun channels(language: String)

    /** Starts (or pokes) the ringing service; false when Android won't let it start now. */
    fun startRinging(): Boolean

    /** The notifications of alarms that are snoozed, paused or waiting to ask. */
    suspend fun showQuiet(data: RingData)
    fun showMissed(alarm: Alarm, at: Instant, language: String)
}

/**
 * Runs the alarms. [sync] copies the database into [RingFile]; everything else works from that copy, so an alarm rings
 * whatever state the phone is in, also after a restart before it is unlocked. Nothing here may open the database, the
 * settings or ordinary preferences before unlock: [repo] and [settings] are lazy for that, and used only in [sync].
 */
@Singleton
class AlarmController internal constructor(
    private val context: Context,
    private val file: RingFile,
    private val repo: () -> AlarmRepository,
    private val settings: () -> SettingsRepository,
    private val clock: Clock,
    private val platform: RingPlatform,
) : MiniAppLifecycle, AlarmRearm {

    @Inject constructor(
        @ApplicationContext context: Context, file: RingFile, repo: dagger.Lazy<AlarmRepository>, settings: dagger.Lazy<SettingsRepository>,
        clock: Clock, platform: RingPlatform,
    ) : this(context, file, repo::get, settings::get, clock, platform)

    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    /** Whether this process has already dealt with the alarms, so what is ringing is its own. */
    private var begun = false

    val isRinging: Boolean get() = file.isRinging

    private val unlocked: Boolean get() = UserManagerCompat.isUserUnlocked(context)

    override fun onCreate() = platform.channels(file.data.value.language)

    // --- Entry points -----------------------------------------------------------------------------------------

    /** The phone has started, perhaps not unlocked yet. */
    suspend fun boot() = settle()

    /** App start, unlock, app update: carry on with what was ringing, then bring the copy up to date. */
    override suspend fun restore() {
        mutex.withLock {
            begin(carryOn = true)
            catchUp()
            after()
        }
        sync()
    }

    override suspend fun rearm() = sync()

    /** A ring is due. Also refreshes the copy, once the ringing has started. */
    suspend fun fire() {
        settle()
        trySync()
    }

    /** A snooze, a pause, a wait or a ring has run its time. */
    suspend fun wake() = settle { state, now -> tick(state, now) }

    /** Every minute while something is on the screen. */
    suspend fun watchdog() = settle { state, now -> tick(RingEngine.alive(state, now), now) }

    /** The sound is going: noted every half minute, so a clock that is moved can be told from time that passed. */
    suspend fun alive() = mutex.withLock {
        val now = clock.instant()
        file.update { it.copy(state = RingEngine.alive(RingEngine.noticeJump(it.state, now), now)) }
    }

    suspend fun daily() = trySync()

    /** Something the user did to what is ringing. */
    suspend fun act(step: (RingState, Instant) -> RingState) = settle(step)

    /** An alarm was edited, switched off or deleted: if it is ringing and isn't hard, that ends it. */
    suspend fun changed(alarmId: Long) {
        act { state, now -> RingEngine.endAlarm(state, alarmId, now) }
        sync()
    }

    /** The clock or the time zone was changed. */
    suspend fun clockChanged() {
        mutex.withLock {
            begin(carryOn = false)
            val now = clock.instant()
            file.update { d ->
                d.copy(
                    // Rung "in the future": the clock was set back, so that time comes again.
                    handled = d.handled.filterValues { it.at <= now.plus(CLOCK_JUMP) },
                    state = RingEngine.clockChanged(d.state, now),
                )
            }
            // Before ticking: catching up first would count the jump as time asleep.
            file.update { it.copy(state = tick(it.state, now)) }
            if (!unlocked) catchUp()
            after()
        }
        trySync()
    }

    /** Rings [alarm] in five seconds, as it is in the editor. */
    suspend fun ringTest(alarm: Alarm) = mutex.withLock {
        val codes = if (unlocked) codesOf(alarm, repo().allCodes()) else emptyMap()
        file.update { it.copy(test = RingAlarm(alarm, codes)) }
        arm()
        alarmClock(clock.instant().plus(TEST_IN), pending(CODE_TEST, ACTION_TEST))
    }

    suspend fun fireTest() = mutex.withLock {
        val now = clock.instant()
        file.update { d ->
            val t = d.test ?: return@update d
            d.copy(test = null, state = RingEngine.fire(d.state, t.alarm, t.codes, now, now, test = true))
        }
        after()
    }

    /** Copies the alarms that are on, with their rings for the next two weeks, and arms the next ring of each. */
    suspend fun sync() = mutex.withLock {
        begin(carryOn = false)
        catchUp()
        try {
            if (unlocked) copyDatabase()
        } finally {
            after() // whatever happened to the database, what the copy knows stays armed
        }
    }

    /** For broadcasts: an error there would end the process, and the sound with it. What rings needs only the copy. */
    private suspend fun trySync() {
        runCatching { sync() }
    }

    // --- Steps (all inside the mutex) -------------------------------------------------------------------------

    /** Deals with whatever is due, then takes [step]. */
    private suspend fun settle(step: (RingState, Instant) -> RingState = { s, _ -> s }) = mutex.withLock {
        begin(carryOn = false)
        catchUp()
        val now = clock.instant()
        file.update { it.copy(state = step(RingEngine.noticeJump(it.state, now), now)) }
        after()
    }

    /** After a restart, or (with [carryOn]) when a new process finds something ringing that stopped a while ago. */
    private suspend fun begin(carryOn: Boolean) {
        val boot = Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, 0)
        val now = clock.instant()
        val d = file.data.value
        val stale = carryOn && !begun && d.state.front?.let { it.aliveAt.plus(STALE) < now } == true
        begun = true
        if (boot == d.boot && !stale) return
        val out = RingEngine.resume(d.state, now)
        file.update { it.copy(state = out.state, boot = boot) }
        out.missed.forEach { platform.showMissed(it.alarm, it.at, d.language) }
    }

    /** Rings everything that is due: just now, or while the phone was off. More than [LATE] late it is only reported. */
    private suspend fun catchUp() {
        val now = clock.instant()
        val missed = mutableListOf<Pair<Alarm, Occurrence>>()
        file.update { d ->
            missed.clear()
            var state = d.state
            val handled = d.handled.toMutableMap()
            val off = d.turnOff.toMutableSet()
            for (ra in d.alarms) {
                val due = ra.upcoming.filter { it.at <= now.plus(EARLY) && !d.rang(ra.alarm.id, it) }.maxByOrNull { it.at } ?: continue
                handled[ra.alarm.id] = due
                if (due.at >= now.minus(LATE)) state = RingEngine.fire(state, ra.alarm, ra.codes, due.at, now) else missed += ra.alarm to due
                if (!ra.alarm.repeats) off += ra.alarm.id
            }
            d.copy(state = state, handled = handled, turnOff = off)
        }
        missed.forEach { (alarm, o) -> platform.showMissed(alarm, o.at, file.data.value.language) }
    }

    private fun tick(state: RingState, now: Instant): RingState {
        val out = RingEngine.tick(state, now)
        out.missed.forEach { platform.showMissed(it.alarm, it.at, file.data.value.language) }
        return out.state
    }

    private suspend fun copyDatabase() {
        val now = clock.instant()
        val repo = repo()
        val known = file.data.value
        for (alarm in repo.all()) {
            val rang = known.handled[alarm.id]
            when {
                // It rang and is over, unless it was switched on or edited since.
                alarm.id in known.turnOff && rang != null && alarm.since <= rang.at -> repo.setEnabled(alarm.id, false, now)
                // Saved while the phone's date was wrong.
                alarm.since > now.plus(CLOCK_JUMP) -> repo.save(alarm.copy(since = now))
            }
        }
        val s = settings().current()
        val prayers = s.prayerSettings()?.let { DayScheduleFactory(AdhanPrayerTimesSource(it), it.zone) }
        val all = repo.all()
        val codes = repo.allCodes()
        val names = repo.codes.first().associate { it.id to it.name }
        val copies = mutableListOf<RingAlarm>()
        for (alarm in all.filter { it.enabled }) {
            val upcoming = RingTimes.occurrences(alarm, clock.zone, prayers, now, now.plus(AHEAD))
            // A once-only alarm whose moment has passed (it came in a backup): nothing left to wait for.
            val over = !alarm.repeats && upcoming.isEmpty() && RingTimes.occurrences(alarm, clock.zone, prayers, alarm.since, now).isNotEmpty()
            if (over) repo.setEnabled(alarm.id, false, now) else copies += RingAlarm(alarm, codesOf(alarm, codes), upcoming)
        }
        val ids = all.associateBy { it.id }
        file.update { d ->
            d.copy(
                alarms = copies,
                // Deleted alarms are forgotten, and one edited after it rang may ring again today.
                handled = d.handled.filter { (id, o) -> ids[id]?.let { it.since <= o.at } ?: false },
                turnOff = emptySet(),
                codeNames = names,
                language = AppLanguage.current(context) ?: d.language,
            )
        }
    }

    private fun codesOf(alarm: Alarm, codes: Map<Long, String>): Map<Long, String> {
        val used = alarm.tasks.filterIsInstance<AlarmTask.Code>().flatMap { it.codeIds }.toSet()
        return codes.filterKeys { it in used }
    }

    private suspend fun after() {
        val d = file.data.value
        val started = d.state.front == null || platform.startRinging()
        platform.showQuiet(d)
        arm(retry = !started)
    }

    // --- AlarmManager -----------------------------------------------------------------------------------------

    private suspend fun arm(retry: Boolean = false) {
        val now = clock.instant()
        val d = file.data.value
        val armed = mutableSetOf<Int>()
        for (ra in d.alarms) {
            val next = d.next(ra, now) ?: continue
            val code = codeFor(ra.alarm.id)
            armed += code
            alarmClock(next.at, pending(code, ACTION_FIRE))
        }
        val front = d.state.front
        // Refused: an alarm clock's own broadcast is always allowed to start the service.
        val wake = if (retry) now.plus(RETRY_IN) else d.state.nextWake
        if (wake != null) {
            armed += CODE_WAKE
            if (front == null || retry) alarmClock(wake, pending(CODE_WAKE, ACTION_WAKE)) else exact(wake, pending(CODE_WAKE, ACTION_WAKE))
        }
        if (front != null) {
            armed += CODE_WATCHDOG
            exact(now.plus(WATCHDOG_EVERY), pending(CODE_WATCHDOG, ACTION_WATCHDOG))
        }
        armed += CODE_DAILY
        val tomorrow = now.atZone(clock.zone).toLocalDate().plusDays(1).atTime(LocalTime.of(0, 5)).atZone(clock.zone).toInstant()
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, tomorrow.toEpochMilli(), pending(CODE_DAILY, ACTION_DAILY))
        for (old in d.armed - armed) {
            // A PendingIntent is found by action and code, so every action the code could have is tried.
            val action = when (old) { CODE_WAKE -> ACTION_WAKE; CODE_WATCHDOG -> ACTION_WATCHDOG; CODE_DAILY -> ACTION_DAILY; else -> ACTION_FIRE }
            pending(old, action).let { alarms.cancel(it); it.cancel() }
        }
        file.update { it.copy(armed = armed) }
    }

    private fun alarmClock(at: Instant, operation: PendingIntent) {
        val show = PendingIntent.getActivity(
            context, CODE_SHOW,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, ALARM_ID)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        try {
            alarms.setAlarmClock(AlarmManager.AlarmClockInfo(at.toEpochMilli(), show), operation)
        } catch (_: SecurityException) {
            exact(at, operation) // exact alarms not allowed (Android 12): the alarm page says so
        }
    }

    private fun exact(at: Instant, operation: PendingIntent) {
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (allowed) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), operation)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), operation)
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), operation)
        }
    }

    private fun pending(code: Int, action: String): PendingIntent = PendingIntent.getBroadcast(
        context, code, Intent(context, AlarmFireReceiver::class.java).setAction(action).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val ALARM_ID = "alarm"
        const val ACTION_FIRE = "uz.sakina.alarm.FIRE"
        const val ACTION_WAKE = "uz.sakina.alarm.WAKE"
        const val ACTION_WATCHDOG = "uz.sakina.alarm.WATCHDOG"
        const val ACTION_DAILY = "uz.sakina.alarm.DAILY"
        const val ACTION_TEST = "uz.sakina.alarm.TEST"

        private const val CODE_WAKE = 0x414d0000
        private const val CODE_WATCHDOG = 0x414d0001
        private const val CODE_DAILY = 0x414d0002
        private const val CODE_TEST = 0x414d0003
        private const val CODE_SHOW = 0x414d0004
        private fun codeFor(id: Long): Int = 0x414c0000 + (id and 0xffff).toInt()

        private val AHEAD: Duration = Duration.ofDays(14)
        /** How late an alarm still rings. */
        private val LATE: Duration = Duration.ofMinutes(30)
        /** An alarm may be delivered a moment early when the clock is being corrected. */
        private val EARLY: Duration = Duration.ofSeconds(1)
        private val CLOCK_JUMP: Duration = Duration.ofMinutes(2)
        private val STALE: Duration = Duration.ofMinutes(3)
        private val WATCHDOG_EVERY: Duration = Duration.ofSeconds(60)
        private val RETRY_IN: Duration = Duration.ofSeconds(1)
        private val TEST_IN: Duration = Duration.ofSeconds(5)
    }
}
