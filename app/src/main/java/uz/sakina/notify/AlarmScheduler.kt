package uz.sakina.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.serialization.builtins.ListSerializer
import uz.sakina.util.MindfulJson
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.sakina.data.PlannerRepository
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.ui.state.DayState

/** Keeps exactly the next 48 h of prayer and task alarms registered with AlarmManager. */
@Singleton
class AlarmScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val planner: PlannerRepository,
    private val settings: SettingsRepository,
    private val clock: Clock,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val prefs = context.getSharedPreferences("alarm_codes", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    suspend fun reschedule() = mutex.withLock {
        // Armed first and moved below: if anything here fails, it is tried again instead of being the last time.
        armMaintenance(clock.instant().plus(RETRY))
        val state = DayState.from(settings.current(), clock.instant())
        val activities = planner.observeActivities().first()
        val overrides = planner.observeOverrides(state.today.minusDays(7), state.today.plusDays(3)).first()
        val events = NotificationPlanner.plan(state, activities, overrides)
        val snoozes = liveSnoozes()

        // PendingIntents match on action + request code, so remember both to be able to cancel later.
        val previous = prefs.getStringSet(KEY, emptySet()).orEmpty()
        val intents = events.associate { "${it.requestCode}|${AlarmReceiver.intentFor(context, it).action}" to it } +
            snoozes.associateBy { "${it.requestCode}|${AlarmReceiver.ACTION_TASK}" }
        for (key in previous - intents.keys) {
            val (code, action) = key.split('|', limit = 2).let { (it[0].toIntOrNull() ?: continue) to it.getOrNull(1) }
            cancel(code, action)
        }
        for (event in events + snoozes) setExact(event.at, pendingIntent(event.requestCode, AlarmReceiver.intentFor(context, event)))
        prefs.edit().putStringSet(KEY, intents.keys).apply()

        // Daily maintenance keeps the 48 h window rolling even if the app is never opened.
        val nextMidnight = state.today.plusDays(1).atStartOfDay(state.zone).toInstant().plusSeconds(60)
        val inTwelveHours = clock.instant().plus(Duration.ofHours(12))
        armMaintenance(minOf(nextMidnight, inTwelveHours))
    }

    private fun armMaintenance(at: Instant) =
        setExact(at, pendingIntent(MAINTENANCE_CODE, Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_MAINTENANCE)))

    /** Snoozes a task reminder by [SNOOZE]; saved so a reboot does not lose it. */
    suspend fun snooze(activityId: Long, day: LocalDate, title: String, durationMin: Int) = mutex.withLock {
        val event = SnoozedTask(clock.instant().plus(SNOOZE), activityId, day, title, durationMin)
        saveSnoozes(loadSnoozes().filterNot { it.requestCode == event.requestCode } + event)
        setExact(event.at, pendingIntent(event.requestCode, AlarmReceiver.intentFor(context, event)))
        val keys = prefs.getStringSet(KEY, emptySet()).orEmpty() + "${event.requestCode}|${AlarmReceiver.ACTION_TASK}"
        prefs.edit().putStringSet(KEY, keys).apply()
    }

    /** Called when a snooze alarm fires. */
    fun clearSnooze(requestCode: Int) {
        saveSnoozes(loadSnoozes().filterNot { it.requestCode == requestCode })
    }

    /** Snoozes still worth ringing: open occurrences, at most [MISSED_GRACE] overdue (rung right away). */
    private suspend fun liveSnoozes(): List<SnoozedTask> {
        val now = clock.instant()
        val live = loadSnoozes().filter { it.at > now.minus(MISSED_GRACE) && planner.isOccurrenceOpen(it.activityId, it.day) }
        saveSnoozes(live)
        return live.map { if (it.at <= now) it.copy(at = now.plusSeconds(5)) else it }
    }

    private fun loadSnoozes(): List<SnoozedTask> = runCatching {
        MindfulJson.decodeFromString(ListSerializer(SnoozedTask.serializer()), prefs.getString(KEY_SNOOZES, "[]")!!)
    }.getOrDefault(emptyList())

    private fun saveSnoozes(list: List<SnoozedTask>) {
        prefs.edit().putString(KEY_SNOOZES, MindfulJson.encodeToString(ListSerializer(SnoozedTask.serializer()), list)).apply()
    }

    private fun setExact(at: Instant, pi: PendingIntent) {
        val ms = at.toEpochMilli()
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (exactAllowed) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        }
    }

    private fun cancel(code: Int, action: String?) {
        val pi = PendingIntent.getBroadcast(
            context, code, Intent(context, AlarmReceiver::class.java).setAction(action),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pi != null) { alarms.cancel(pi); pi.cancel() }
    }

    private fun pendingIntent(code: Int, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private companion object {
        const val KEY = "codes_v2"
        const val KEY_SNOOZES = "snoozes"
        val SNOOZE: Duration = Duration.ofMinutes(10)
        val MISSED_GRACE: Duration = Duration.ofMinutes(30)
        val RETRY: Duration = Duration.ofMinutes(15)
        const val MAINTENANCE_CODE = 0x6d61696e
    }
}
