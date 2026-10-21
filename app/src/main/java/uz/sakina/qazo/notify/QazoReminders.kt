package uz.sakina.qazo.notify

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.sakina.MainActivity
import uz.sakina.R
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.more.MiniAppLifecycle
import uz.sakina.notify.notificationColor
import uz.sakina.qazo.data.QazoRepository
import uz.sakina.qazo.data.QazoStats

/** Daily Qada reminders at the user's times. Quiet once today's goal is met, or when nothing is left. */
@Singleton
class QazoReminders @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repo: QazoRepository,
    private val clock: Clock,
    private val dayState: uz.sakina.ui.state.DayStateSource,
    private val settings: SettingsRepository,
) : MiniAppLifecycle {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val prefs = context.getSharedPreferences("qazo_reminders", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    override fun onCreate() {
        val channel = NotificationChannel(CHANNEL, context.getString(R.string.qazo_channel), NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    override suspend fun restore() = reschedule()

    /** Registers the next time of every enabled reminder and cancels removed ones. */
    suspend fun reschedule() = mutex.withLock {
        val reminders = repo.reminders().filter { it.enabled }
        val codes = reminders.map { codeFor(it.id) }.toSet()
        for (old in prefs.getStringSet(KEY, emptySet()).orEmpty().mapNotNull { it.toIntOrNull() }.toSet() - codes) {
            alarms.cancel(pendingIntent(old, 0))
        }
        for (r in reminders) set(nextTime(r.minuteOfDay), pendingIntent(codeFor(r.id), r.minuteOfDay))
        prefs.edit { putStringSet(KEY, codes.map { it.toString() }.toSet()) }
    }

    /** Called when a reminder fires. */
    suspend fun fire() {
        val state = repo.observe().first()
        if (!state.started || state.totalRemaining == 0) return
        // "Today" is the app's, as on the Qazo screen; the reminder times themselves stay on the phone's clock.
        val (today, zone) = dayState.day.first()
        val doneToday = QazoStats.madeUpOn(repo.observeLogSince(today, zone).first(), zone, today)
        val goal = state.profile.dailyGoal
        if (doneToday >= goal) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(
            context, CODE_OPEN,
            Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN, QAZO_ID)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setColor(settings.notificationColor())
            .setContentTitle(context.getString(R.string.qazo_reminder_title, doneToday, goal))
            .setContentText(context.resources.getQuantityString(R.plurals.qazo_reminder_text, state.totalRemaining, state.totalRemaining))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        @android.annotation.SuppressLint("MissingPermission")
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, n)
    }

    private fun nextTime(minuteOfDay: Int): Instant {
        val now = LocalDateTime.now(clock)
        val todayAt = now.toLocalDate().atTime(LocalTime.of(minuteOfDay / 60, minuteOfDay % 60))
        val at = if (todayAt.isAfter(now)) todayAt else todayAt.plusDays(1)
        return at.atZone(clock.zone).toInstant()
    }

    private fun set(at: Instant, pi: PendingIntent) {
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
        }
    }

    // Same action for every reminder, so a request code alone identifies (and cancels) each one.
    private fun pendingIntent(code: Int, minuteOfDay: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code,
        Intent(context, QazoReminderReceiver::class.java).setAction(ACTION).putExtra(EXTRA_MINUTE, minuteOfDay),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val QAZO_ID = "qazo"
        const val CHANNEL = "qazo_reminders_v1"
        const val ACTION = "uz.sakina.qazo.REMINDER"
        private const val EXTRA_MINUTE = "minute"
        private const val KEY = "codes"
        private const val NOTIFICATION_ID = 0x515a4f00
        private const val CODE_OPEN = 0x515a4fff
        fun codeFor(id: Long): Int = 0x515a0000 + (id and 0xffff).toInt()
    }
}

@AndroidEntryPoint
class QazoReminderReceiver : BroadcastReceiver() {
    @Inject lateinit var reminders: QazoReminders

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != QazoReminders.ACTION) return
        val pending = goAsync()
        scope.launch {
            try {
                reminders.fire()
                reminders.reschedule() // tomorrow's
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
