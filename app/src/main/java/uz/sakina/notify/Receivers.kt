package uz.sakina.notify

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dagger.hilt.android.AndroidEntryPoint
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import uz.sakina.MainActivity
import uz.sakina.R
import uz.sakina.data.PlannerRepository
import uz.sakina.data.settings.AdhanSound
import uz.sakina.data.settings.SettingsRepository
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.prayer.Nafl
import uz.sakina.prayer.Prayer

private val receiverScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/** Runs [block] off the main thread while keeping the broadcast alive until it finishes. */
private fun BroadcastReceiver.async(block: suspend () -> Unit) {
    val pending = goAsync()
    receiverScope.launch {
        try { block() } finally { pending.finish() }
    }
}

private fun prayerLabel(context: Context, p: Prayer): String = context.getString(
    when (p) {
        Prayer.FAJR -> R.string.prayer_fajr
        Prayer.SUNRISE -> R.string.prayer_sunrise
        Prayer.DHUHR -> R.string.prayer_dhuhr
        Prayer.ASR -> R.string.prayer_asr
        Prayer.MAGHRIB -> R.string.prayer_maghrib
        Prayer.ISHA -> R.string.prayer_isha
    },
)

/** A prayer's reminder. While an alarm is [ringing] it shows without its sound: the two together would be a din. */
internal fun prayerReminder(
    context: Context, channel: String, name: String, lead: Int, color: Int, tap: PendingIntent, prayed: PendingIntent, ringing: Boolean,
): NotificationCompat.Builder = NotificationCompat.Builder(context, channel)
    .setSmallIcon(R.drawable.ic_stat_moon)
    .setColor(color)
    .setContentTitle(name)
    .setContentText(if (lead > 0) context.getString(R.string.notif_prayer_lead, name, lead) else context.getString(R.string.notif_prayer_on_time, name))
    .setCategory(NotificationCompat.CATEGORY_REMINDER)
    .setPriority(NotificationCompat.PRIORITY_HIGH)
    .setContentIntent(tap)
    .setAutoCancel(true)
    .addAction(0, context.getString(R.string.notif_prayed), prayed)
    .apply { if (ringing) setSilent(true) }

/** A Duha or Tahajjud reminder: which one and that it is time, with no buttons. */
internal fun naflNotification(context: Context, nafl: Nafl, color: Int, tap: PendingIntent): Notification {
    val (title, text) = when (nafl) {
        Nafl.DUHA -> R.string.nafl_duha to R.string.notif_nafl_duha
        Nafl.TAHAJJUD -> R.string.nafl_tahajjud to R.string.notif_nafl_tahajjud
    }
    return NotificationCompat.Builder(context, Channels.NAFL)
        .setSmallIcon(R.drawable.ic_stat_moon)
        .setColor(color)
        .setContentTitle(context.getString(title))
        .setContentText(context.getString(text))
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(tap)
        .setAutoCancel(true)
        .build()
}

@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: AlarmScheduler
    @Inject lateinit var planner: PlannerRepository
    @Inject lateinit var widget: uz.sakina.widget.WidgetUpdater
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var alarmClock: uz.sakina.alarm.platform.RingFile

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_MAINTENANCE -> async { inTurn({ scheduler.reschedule() }, { widget.refresh() }) }
            ACTION_PRAYER -> async { showPrayer(context, intent) }
            ACTION_NAFL -> async { showNafl(context, intent) }
            // A snoozed or stale alarm may outlive its task; only notify while the occurrence is still open.
            ACTION_TASK -> async {
                if (intent.getBooleanExtra(EXTRA_SNOOZED, false)) scheduler.clearSnooze(intent.getIntExtra(EXTRA_CODE, 0))
                val day = intent.getStringExtra(EXTRA_DAY)?.let(LocalDate::parse) ?: return@async
                if (planner.isOccurrenceOpen(intent.getLongExtra(EXTRA_ACTIVITY, 0), day)) showTask(context, intent)
            }
        }
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private suspend fun showPrayer(context: Context, intent: Intent) {
        val prayer = Prayer.valueOf(intent.getStringExtra(EXTRA_PRAYER) ?: return)
        val day = intent.getStringExtra(EXTRA_DAY) ?: return
        val sound = AdhanSound.valueOf(intent.getStringExtra(EXTRA_SOUND) ?: AdhanSound.ADHAN1.name)
        val lead = intent.getIntExtra(EXTRA_LEAD, 0)
        val name = prayerLabel(context, prayer)
        val id = intent.getIntExtra(EXTRA_CODE, 0)
        val prayed = PendingIntent.getBroadcast(
            context, id,
            Intent(context, ActionReceiver::class.java).setAction(ActionReceiver.ACTION_PRAYED)
                .putExtra(EXTRA_PRAYER, prayer.name).putExtra(EXTRA_DAY, day).putExtra(EXTRA_CODE, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val color = settings.notificationColor()
        val ringing = alarmClock.isRinging
        fun reminder(channel: String) = prayerReminder(context, channel, name, lead, color, openApp(context), prayed, ringing)
        if (ringing) return post(context, id, reminder(Channels.prayer(sound)).build())
        val recording = AdhanRecordings.forPrayer(sound, prayer) ?: return post(context, id, reminder(Channels.prayer(sound)).build())

        // A reciter plays in full from AdhanPlayerService, and only out loud: silent, vibrate and Do Not Disturb get
        // the reminder without it (its channel vibrates where the phone allows).
        val manager = context.getSystemService(NotificationManager::class.java)
        if (!manager.areNotificationsEnabled()) return
        val after = reminder(Channels.PRAYER_RECITED).setOnlyAlertOnce(true).build()
        val ringer = context.getSystemService(android.media.AudioManager::class.java).ringerMode
        if (!AdhanRecordings.mayPlayAloud(ringer, manager.currentInterruptionFilter)) return post(context, id, after)
        val playing = AdhanPlayerService.withStop(context, reminder(Channels.PRAYER_RECITED), id).build()
        // If Android won't start the service, Qassas's adhan from its channel rather than nothing.
        if (!AdhanPlayerService.start(context, recording, id, playing, after)) post(context, id, reminder(Channels.prayer(AdhanSound.ADHAN1)).build())
    }

    private suspend fun showNafl(context: Context, intent: Intent) {
        val nafl = Nafl.valueOf(intent.getStringExtra(EXTRA_NAFL) ?: return)
        post(context, intent.getIntExtra(EXTRA_CODE, 0), naflNotification(context, nafl, settings.notificationColor(), openApp(context)))
    }

    private suspend fun showTask(context: Context, intent: Intent) {
        val id = intent.getIntExtra(EXTRA_CODE, 0)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: return
        val minutes = intent.getIntExtra(EXTRA_DURATION, 0)
        fun action(action: String) = PendingIntent.getBroadcast(
            context, id xor action.hashCode(),
            Intent(context, ActionReceiver::class.java).setAction(action).putExtras(intent).putExtra(EXTRA_CODE, id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(context, Channels.TASKS)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setColor(settings.notificationColor())
            .setContentTitle(title)
            .setContentText(context.getString(R.string.notif_task_body) + " · " + context.getString(R.string.duration_min, minutes))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openApp(context))
            .setAutoCancel(true)
            .addAction(0, context.getString(R.string.notif_done), action(ActionReceiver.ACTION_DONE))
            .addAction(0, context.getString(R.string.notif_snooze), action(ActionReceiver.ACTION_SNOOZE))
            .build()
        post(context, id, n)
    }

    private fun post(context: Context, id: Int, n: Notification) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.areNotificationsEnabled()) manager.notify(id, n)
    }

    companion object {
        const val ACTION_PRAYER = "uz.sakina.PRAYER"
        const val ACTION_TASK = "uz.sakina.TASK"
        const val ACTION_NAFL = "uz.sakina.NAFL"
        const val ACTION_MAINTENANCE = "uz.sakina.MAINTENANCE"
        const val EXTRA_PRAYER = "prayer"
        const val EXTRA_DAY = "day"
        const val EXTRA_SOUND = "sound"
        const val EXTRA_LEAD = "lead"
        const val EXTRA_CODE = "code"
        const val EXTRA_ACTIVITY = "activity"
        const val EXTRA_TITLE = "title"
        const val EXTRA_DURATION = "duration"
        const val EXTRA_SNOOZED = "snoozed"
        const val EXTRA_NAFL = "nafl"

        fun intentFor(context: Context, event: AlarmEvent): Intent {
            val i = Intent(context, AlarmReceiver::class.java).putExtra(EXTRA_CODE, event.requestCode)
            return when (event) {
                is AlarmEvent.PrayerAlarm -> i.setAction(ACTION_PRAYER)
                    .putExtra(EXTRA_PRAYER, event.prayer.name).putExtra(EXTRA_DAY, event.day.toString())
                    .putExtra(EXTRA_SOUND, event.sound.name).putExtra(EXTRA_LEAD, event.leadMin)
                is AlarmEvent.NaflAlarm -> i.setAction(ACTION_NAFL).putExtra(EXTRA_NAFL, event.nafl.name)
                is AlarmEvent.TaskAlarm -> i.setAction(ACTION_TASK)
                    .putExtra(EXTRA_ACTIVITY, event.activityId).putExtra(EXTRA_DAY, event.day.toString())
                    .putExtra(EXTRA_TITLE, event.title).putExtra(EXTRA_DURATION, event.durationMin)
                is SnoozedTask -> i.setAction(ACTION_TASK)
                    .putExtra(EXTRA_ACTIVITY, event.activityId).putExtra(EXTRA_DAY, event.day.toString())
                    .putExtra(EXTRA_TITLE, event.title).putExtra(EXTRA_DURATION, event.durationMin)
                    .putExtra(EXTRA_SNOOZED, true)
            }
        }
    }
}

/** Notification buttons: Prayed, Done, Snooze. */
@AndroidEntryPoint
class ActionReceiver : BroadcastReceiver() {
    @Inject lateinit var planner: PlannerRepository
    @Inject lateinit var scheduler: AlarmScheduler
    @Inject lateinit var clock: Clock

    override fun onReceive(context: Context, intent: Intent) {
        val code = intent.getIntExtra(AlarmReceiver.EXTRA_CODE, 0)
        context.getSystemService(NotificationManager::class.java).cancel(code)
        val day = intent.getStringExtra(AlarmReceiver.EXTRA_DAY)?.let(LocalDate::parse) ?: return
        when (intent.action) {
            ACTION_PRAYED -> async {
                AdhanPlayerService.stop(context, code)
                val prayer = Prayer.valueOf(intent.getStringExtra(AlarmReceiver.EXTRA_PRAYER) ?: return@async)
                planner.setPrayed(day, prayer, true, clock.instant())
            }
            ACTION_DONE -> async {
                planner.setStatus(intent.getLongExtra(AlarmReceiver.EXTRA_ACTIVITY, 0), day, OccurrenceStatus.DONE, clock.instant())
            }
            ACTION_SNOOZE -> async {
                scheduler.snooze(
                    activityId = intent.getLongExtra(AlarmReceiver.EXTRA_ACTIVITY, 0),
                    day = day,
                    title = intent.getStringExtra(AlarmReceiver.EXTRA_TITLE).orEmpty(),
                    durationMin = intent.getIntExtra(AlarmReceiver.EXTRA_DURATION, 0),
                )
            }
        }
    }

    companion object {
        const val ACTION_PRAYED = "uz.sakina.ACTION_PRAYED"
        const val ACTION_DONE = "uz.sakina.ACTION_DONE"
        const val ACTION_SNOOZE = "uz.sakina.ACTION_SNOOZE"
    }
}

/** Each of [steps] even if one before it fails. */
internal suspend fun inTurn(vararg steps: suspend () -> Unit) = steps.forEach { runCatching { it() } }

/** Re-registers alarms after reboot, clock or timezone changes, app updates, and when exact alarms are allowed again. */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {
    @Inject lateinit var scheduler: AlarmScheduler
    @Inject lateinit var travel: uz.sakina.ui.settings.TravelUpdater
    @Inject lateinit var widget: uz.sakina.widget.WidgetUpdater
    @Inject lateinit var miniApps: Set<@JvmSuppressWildcards uz.sakina.more.MiniAppLifecycle>

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED) return
        async {
            inTurn({ travel.refreshIfZoneChanged() }, { scheduler.reschedule() })
            inTurn(*miniApps.map { app -> suspend { app.restore() } }.toTypedArray())
            inTurn({ widget.refresh() })
        }
    }

    internal companion object {
        val HANDLED = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            // Android 12 drops exact alarms when they are forbidden, and says when they are allowed again.
            android.app.AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}
