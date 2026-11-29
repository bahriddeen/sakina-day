package uz.sakina.alarm.platform

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import uz.sakina.notify.AdhanPlayerService
import uz.sakina.notify.Channels

/**
 * An alarm that starts ringing stops an adhan that is playing: a reciter's, from its service, or a channel's sound,
 * which ends when its notification is replaced by one without sound. The reminders themselves stay.
 */
object AdhanHush {
    fun hush(context: Context) {
        AdhanPlayerService.stopForAlarm(context)
        val manager = context.getSystemService(NotificationManager::class.java)
        for (sbn in manager.activeNotifications) {
            if (sbn.notification.channelId !in Channels.prayerSounds) continue
            val quiet = runCatching {
                Notification.Builder.recoverBuilder(context, sbn.notification).setChannelId(Channels.PRAYER_RECITED).setOnlyAlertOnce(true).build()
            }.getOrNull() ?: continue
            manager.notify(sbn.tag, sbn.id, quiet)
        }
    }
}
