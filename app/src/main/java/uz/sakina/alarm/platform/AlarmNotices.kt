package uz.sakina.alarm.platform

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import uz.sakina.R
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingPhase
import uz.sakina.alarm.RingSession
import uz.sakina.alarm.ui.AlarmText
import uz.sakina.alarm.ui.ring.RingActivity
import uz.sakina.ui.clock

/**
 * Every notification of the alarms. They carry their own language, and never the app icon's colour: that is in the
 * settings, which are closed before the first unlock.
 */
class AlarmNotices(private val context: Context, private val zone: () -> ZoneId) {
    @Inject constructor(@ApplicationContext context: Context) : this(context, { ZoneId.systemDefault() })

    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannels(language: String) {
        val speaking = AppLanguage.of(context, language)
        // Silent: the service plays the sound, at the alarm's own volume, for as long as it rings.
        val ring = NotificationChannel(CHANNEL_RING, speaking.getString(R.string.alarm_channel_ring), NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }
        val info = NotificationChannel(CHANNEL_INFO, speaking.getString(R.string.alarm_channel_info), NotificationManager.IMPORTANCE_LOW)
        manager.createNotificationChannels(listOf(ring, info))
    }

    /**
     * The service's notification for the alarm in front. On a locked phone it opens the ringing page. Without [alert]
     * (the page is already on the screen) it is an ordinary quiet one: on an unlocked phone Android keeps a full-screen
     * notification on top, over the page.
     */
    fun ringing(data: RingData, s: RingSession, alert: Boolean = true): Notification {
        val c = AppLanguage.of(context, data.language)
        val open = activity(CODE_OPEN, Intent(context, RingActivity::class.java))
        val b = NotificationCompat.Builder(context, if (alert) CHANNEL_RING else CHANNEL_INFO)
            .setSmallIcon(R.drawable.ic_stat_moon)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(!alert)
            // Android holds a service's notification back for ten seconds without this.
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .apply { if (alert) setFullScreenIntent(open, true) }
            .setDeleteIntent(broadcast(AlarmFireReceiver.ACTION_SWIPED, s))
        if (s.phase == RingPhase.CHECKING) {
            b.setContentTitle(c.getString(R.string.alarm_check)).setContentText(c.getString(R.string.alarm_check_text))
        } else {
            b.setContentTitle(AlarmText(c).title(s.alarm))
            b.setContentText(if (s.pending.isEmpty()) clock(s.at, zone()) else c.getString(R.string.alarm_tap_to_start))
            if (RingEngine.canSnooze(s)) {
                val left = RingEngine.snoozesLeft(s)
                val text = if (left != null) c.getString(R.string.alarm_snooze_left, left) else c.getString(R.string.alarm_snooze_for, s.alarm.snoozeMin)
                b.addAction(0, text, broadcast(AlarmFireReceiver.ACTION_SNOOZE, s))
            }
            if (s.pending.isEmpty()) b.addAction(0, c.getString(R.string.alarm_stop), broadcast(AlarmFireReceiver.ACTION_STOP, s))
        }
        if (s.test) b.addAction(0, c.getString(R.string.alarm_end_test), broadcast(AlarmFireReceiver.ACTION_END_TEST, s))
        return b.build()
    }

    /** Shown for the instant between Android starting the service and finding that nothing rings any more. */
    fun nothing(): Notification = NotificationCompat.Builder(context, CHANNEL_INFO).setSmallIcon(R.drawable.ic_stat_moon).setSilent(true).build()

    /** One notification for each alarm that is snoozed, paused or waiting to ask; the others go. */
    fun showQuiet(data: RingData) {
        val c = AppLanguage.of(context, data.language)
        val quiet = data.state.sessions.filter { it.phase == RingPhase.SNOOZED || it.phase == RingPhase.PAUSED || it.phase == RingPhase.WAITING }
        val ids = quiet.map { idOf(it.alarm.id) }.toSet()
        manager.activeNotifications.filter { it.tag == TAG_QUIET && it.id !in ids }.forEach { manager.cancel(TAG_QUIET, it.id) }
        if (!manager.areNotificationsEnabled()) return
        for (s in quiet) {
            val at = clock(s.until ?: continue, zone())
            val text = when {
                s.phase == RingPhase.WAITING -> c.getString(R.string.alarm_will_ask, at)
                s.alarm.isHard && s.phase == RingPhase.PAUSED -> c.getString(R.string.alarm_rings_again, at)
                else -> c.getString(R.string.alarm_snoozed_until, at)
            }
            val b = info(AlarmText(c).title(s.alarm), text).setOngoing(true).setOnlyAlertOnce(true).setContentIntent(openAlarms())
            when {
                s.phase == RingPhase.WAITING -> {}
                // An activity, not a broadcast: only that may open the page.
                s.pending.isNotEmpty() -> b.addAction(
                    0, c.getString(R.string.alarm_start_tasks),
                    activity(CODE_START xor idOf(s.alarm.id), Intent(context, RingActivity::class.java).putExtra(RingActivity.EXTRA_START, s.alarm.id)),
                )
                else -> b.addAction(0, c.getString(R.string.alarm_turn_off), broadcast(AlarmFireReceiver.ACTION_TURN_OFF, s))
            }
            manager.notify(TAG_QUIET, idOf(s.alarm.id), b.build())
        }
    }

    fun showMissed(alarm: Alarm, at: Instant, language: String) {
        if (!manager.areNotificationsEnabled()) return
        val c = AppLanguage.of(context, language)
        val text = c.getString(R.string.alarm_at, AlarmText(c).title(alarm), clock(at, zone()))
        manager.notify(TAG_MISSED, idOf(alarm.id), info(c.getString(R.string.alarm_missed), text).setAutoCancel(true).setContentIntent(openAlarms()).build())
    }

    private fun info(title: String, text: String) = NotificationCompat.Builder(context, CHANNEL_INFO)
        .setSmallIcon(R.drawable.ic_stat_moon)
        .setContentTitle(title)
        .setContentText(text)
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

    private fun openAlarms(): PendingIntent = activity(
        CODE_ALARMS,
        Intent(context, uz.sakina.MainActivity::class.java).putExtra(uz.sakina.MainActivity.EXTRA_OPEN, AlarmController.ALARM_ID),
    )

    private fun activity(code: Int, intent: Intent): PendingIntent = PendingIntent.getActivity(
        context, code, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun broadcast(action: String, s: RingSession): PendingIntent = PendingIntent.getBroadcast(
        context, CODE_ACTION xor idOf(s.alarm.id),
        Intent(context, AlarmFireReceiver::class.java).setAction(action).putExtra(AlarmFireReceiver.EXTRA_ALARM, s.alarm.id).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun idOf(alarmId: Long): Int = (alarmId and 0xffff).toInt()

    companion object {
        const val CHANNEL_RING = "alarm_ring_v1"
        const val CHANNEL_INFO = "alarm_info_v1"
        const val RING_ID = 0x414c524d
        private const val TAG_QUIET = "alarm_quiet"
        private const val TAG_MISSED = "alarm_missed"
        private const val CODE_OPEN = 0x41500000
        private const val CODE_ALARMS = 0x41500001
        private const val CODE_START = 0x41510000
        private const val CODE_ACTION = 0x41520000
    }
}
