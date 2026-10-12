package so.mindful.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import so.mindful.data.PlannerRepository
import so.mindful.data.settings.SettingsRepository
import so.mindful.ui.state.DayState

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
        val state = DayState.from(settings.current(), clock.instant())
        val activities = planner.observeActivities().first()
        val overrides = planner.observeOverrides(state.today.minusDays(7), state.today.plusDays(3)).first()
        val events = NotificationPlanner.plan(state, activities, overrides)

        val previous = prefs.getStringSet(KEY, emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }
        val current = events.map { it.requestCode }.toSet()
        for (code in previous - current) cancel(code)
        for (event in events) setExact(event.at, pendingIntent(event.requestCode, AlarmReceiver.intentFor(context, event)))
        prefs.edit().putStringSet(KEY, current.map { it.toString() }.toSet()).apply()

        // Daily maintenance keeps the 48 h window rolling even if the app is never opened.
        val maintenance = Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_MAINTENANCE)
        alarms.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            clock.instant().plus(Duration.ofHours(12)).toEpochMilli(),
            pendingIntent(MAINTENANCE_CODE, maintenance),
        )
    }

    /** One-off alarm, e.g. a snoozed task. */
    fun scheduleAt(at: Instant, code: Int, intent: Intent) = setExact(at, pendingIntent(code, intent))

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

    private fun cancel(code: Int) {
        val pi = PendingIntent.getBroadcast(
            context, code, Intent(context, AlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pi != null) { alarms.cancel(pi); pi.cancel() }
    }

    private fun pendingIntent(code: Int, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    private companion object {
        const val KEY = "codes"
        const val MAINTENANCE_CODE = 0x6d61696e
    }
}
