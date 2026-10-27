package uz.sakina.focus.platform

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.sakina.MainActivity
import uz.sakina.R
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.focus.FocusEngine
import uz.sakina.focus.FocusMode
import uz.sakina.focus.FocusSettings
import uz.sakina.focus.FocusTimer
import uz.sakina.focus.Transition
import uz.sakina.focus.data.FocusRepository
import uz.sakina.more.MiniAppLifecycle
import uz.sakina.notify.notificationColor
import uz.sakina.ui.clock

/**
 * Runs the Pomodoro timer outside the screen, like the reference app: no foreground service. The deadline is an
 * exact alarm, the countdown is a self-updating chronometer notification, and every action, from the screen, a
 * notification button or the alarm, goes through [FocusEngine] via [FocusRepository.update].
 */
@Singleton
class FocusController @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val repo: FocusRepository,
    private val clock: Clock,
    private val dayState: uz.sakina.ui.state.DayStateSource,
    private val appSettings: SettingsRepository,
) : MiniAppLifecycle {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val mutex = Mutex()

    suspend fun start(label: String?) = act { t, s -> FocusEngine.start(t, s, now(), label) }
    suspend fun pause() = act { t, s -> FocusEngine.pause(t, now(), s) }
    suspend fun resume() = act { t, _ -> FocusEngine.resume(t, now()) }
    suspend fun reset() = act { t, _ -> FocusEngine.reset(t, now()) }
    suspend fun skip() = act { t, s -> FocusEngine.skip(t, s, now()) }
    suspend fun select(mode: FocusMode) = act { t, _ -> Transition(FocusEngine.select(t, mode)) }

    /** The deadline alarm fired, or the screen noticed the time is up. */
    suspend fun onDeadline() = act { t, s -> FocusEngine.reconcile(t, s, now()) }

    suspend fun saveSettings(settings: FocusSettings) {
        repo.saveSettings(settings)
        mutex.withLock { sync(Transition(repo.currentTimer())) }
    }

    override fun onCreate() = createChannels(context)

    /** App start, boot or update: alarms may be gone (reboot, force stop), so catch up and re-arm. */
    override suspend fun restore() {
        onDeadline()
    }

    private fun now(): Instant = clock.instant()

    private suspend fun act(step: (FocusTimer, FocusSettings) -> Transition): Transition = mutex.withLock {
        val t = repo.update(step)
        sync(t)
        t
    }

    private suspend fun sync(t: Transition) {
        when (val timer = t.timer) {
            is FocusTimer.Running -> { arm(timer.endsAt); showOngoing(timer) }
            is FocusTimer.Paused -> { disarm(); showOngoing(timer) }
            is FocusTimer.Idle -> { disarm(); cancel(ONGOING_ID) }
        }
        if (t.ended) alert(t)
        uz.sakina.widget.refreshFocusWidget(context)
    }

    // --- Alarm ---------------------------------------------------------------------------------------------

    private fun arm(at: Instant) {
        val pi = receiverIntent(FocusReceiver.ACTION_DEADLINE, CODE_DEADLINE)
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarms.canScheduleExactAlarms()
        try {
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), pi)
        }
    }

    private fun disarm() = alarms.cancel(receiverIntent(FocusReceiver.ACTION_DEADLINE, CODE_DEADLINE))

    // --- Notifications -------------------------------------------------------------------------------------

    private suspend fun showOngoing(timer: FocusTimer) {
        if (!canNotify()) return
        val title = modeName(timer.mode)
        val b = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setColor(appSettings.notificationColor())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(openApp())
        when (timer) {
            is FocusTimer.Running -> b.setContentTitle(title)
                .setContentText(listOfNotNull(context.getString(R.string.focus_notif_ends_at, clock(timer.endsAt, clock.zone)), timer.label).joinToString(" · "))
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
                .setWhen(timer.endsAt.toEpochMilli())
                .addAction(0, context.getString(R.string.focus_pause), receiverIntent(FocusReceiver.ACTION_PAUSE, CODE_PAUSE))
                .addAction(0, context.getString(R.string.focus_skip), receiverIntent(FocusReceiver.ACTION_SKIP, CODE_SKIP))
                .addAction(0, context.getString(R.string.focus_reset), receiverIntent(FocusReceiver.ACTION_RESET, CODE_RESET))
            is FocusTimer.Paused -> b.setContentTitle(context.getString(R.string.focus_notif_paused, title))
                .setContentText(context.getString(R.string.focus_notif_left, mmss(timer.remainingMs)))
                .setShowWhen(false)
                .addAction(0, context.getString(R.string.focus_resume), receiverIntent(FocusReceiver.ACTION_RESUME, CODE_RESUME))
                .addAction(0, context.getString(R.string.focus_reset), receiverIntent(FocusReceiver.ACTION_RESET, CODE_RESET))
            is FocusTimer.Idle -> return
        }
        notify(ONGOING_ID, b)
    }

    private suspend fun alert(t: Transition) {
        val finished = t.record ?: return
        val settings = repo.currentSettings()
        val next = t.timer
        val day = dayState.day.first() // the app's today, as on the Pomodoro screen
        val done = repo.sessionsSince(day.today.atStartOfDay(day.zone).toInstant()).first()
            .count { it.completed && it.session.mode == FocusMode.FOCUS }
        val title = when {
            finished.mode == FocusMode.FOCUS && done == settings.dailyGoal -> context.resources.getQuantityString(R.plurals.focus_notif_goal_reached, done, done)
            finished.mode == FocusMode.FOCUS -> context.getString(R.string.focus_notif_focus_done)
            else -> context.getString(R.string.focus_notif_break_done)
        }
        val text = if (next is FocusTimer.Running) {
            context.getString(R.string.focus_notif_next_running, modeName(next.mode))
        } else {
            context.getString(R.string.focus_notif_next_ready, modeName(next.mode), settings.durationOf(next.mode).toMinutes().toInt())
        }
        if (canNotify()) {
            val b = NotificationCompat.Builder(context, CHANNEL_DONE)
                .setSmallIcon(R.drawable.ic_stat_moon)
                .setColor(appSettings.notificationColor())
                .setContentTitle(title)
                .setContentText(listOf(text, context.getString(R.string.focus_notif_today, done, settings.dailyGoal)).joinToString(" · "))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openApp())
                .setSilent(!settings.sound)
            if (next is FocusTimer.Idle) {
                b.addAction(0, context.getString(R.string.focus_start_next, modeName(next.mode)), receiverIntent(FocusReceiver.ACTION_START, CODE_START))
            }
            notify(DONE_ID, b)
        }
        // Vibration is ours, not the channel's, so "sound without vibration" and "vibration without sound" both work.
        if (settings.vibrate) vibrate()
    }

    private fun vibrate() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
        }
        vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400), -1))
    }

    private fun canNotify(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @android.annotation.SuppressLint("MissingPermission") // checked in canNotify()
    private fun notify(id: Int, builder: NotificationCompat.Builder) = NotificationManagerCompat.from(context).notify(id, builder.build())

    private fun cancel(id: Int) = NotificationManagerCompat.from(context).cancel(id)

    private fun modeName(mode: FocusMode): String = context.getString(
        when (mode) {
            FocusMode.FOCUS -> R.string.focus_mode_focus
            FocusMode.SHORT_BREAK -> R.string.focus_mode_short
            FocusMode.LONG_BREAK -> R.string.focus_mode_long
        },
    )

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        context, CODE_OPEN,
        Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN, FOCUS_ID)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun receiverIntent(action: String, code: Int): PendingIntent = PendingIntent.getBroadcast(
        context, code, Intent(context, FocusReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val FOCUS_ID = "focus"
        const val CHANNEL_TIMER = "focus_timer_v1"
        const val CHANNEL_DONE = "focus_done_v1"
        const val ONGOING_ID = 0x464f4355
        const val DONE_ID = ONGOING_ID + 1
        private const val CODE_DEADLINE = 0x46430001
        private const val CODE_PAUSE = 0x46430002
        private const val CODE_RESUME = 0x46430003
        private const val CODE_RESET = 0x46430004
        private const val CODE_SKIP = 0x46430005
        private const val CODE_START = 0x46430006
        private const val CODE_OPEN = 0x46430007

        fun mmss(ms: Long): String {
            val total = (ms + 999) / 1000
            return "%02d:%02d".format(total / 60, total % 60)
        }

        fun createChannels(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            val timer = NotificationChannel(CHANNEL_TIMER, context.getString(R.string.focus_channel_timer), NotificationManager.IMPORTANCE_LOW)
                .apply { setShowBadge(false) }
            // Sound comes from the channel (the user can change it in Android settings); vibration is done by hand.
            val done = NotificationChannel(CHANNEL_DONE, context.getString(R.string.focus_channel_done), NotificationManager.IMPORTANCE_HIGH)
                .apply { enableVibration(false) }
            manager.createNotificationChannels(listOf(timer, done))
        }
    }
}
