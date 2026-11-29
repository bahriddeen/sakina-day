package uz.sakina.alarm.platform

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import uz.sakina.R
import uz.sakina.data.settings.AdhanSound
import uz.sakina.notify.Channels
import uz.sakina.notify.prayerReminder

/** The one change to the reminders: an alarm and an adhan never sound together, and the alarm wins. */
@RunWith(AndroidJUnit4::class)
class AdhanDuringAlarmTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val tap = PendingIntent.getActivity(app, 0, Intent(), PendingIntent.FLAG_IMMUTABLE)

    @Before fun setUp() = Channels.create(app)

    private fun reminder(ringing: Boolean, sound: AdhanSound = AdhanSound.ADHAN1) =
        prayerReminder(app, Channels.prayer(sound), "Fajr", lead = 0, color = 0, tap = tap, prayed = tap, ringing = ringing).build()

    private fun silent(n: Notification) = n.group == NotificationCompat.GROUP_KEY_SILENT

    @Test fun whileAnAlarmRingsTheReminderIsSilent() = assertThat(silent(reminder(ringing = true))).isTrue()

    @Test fun otherwiseItIsAsItWas() {
        val n = reminder(ringing = false)
        assertThat(silent(n)).isFalse()
        assertThat(n.channelId).isEqualTo(Channels.prayer(AdhanSound.ADHAN1))
        assertThat(n.priority).isEqualTo(Notification.PRIORITY_HIGH)
        assertThat(n.extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Fajr")
        assertThat(n.actions.map { it.title.toString() }).containsExactly(app.getString(R.string.notif_prayed))
    }

    private fun post(id: Int, channel: String) =
        manager.notify(id, NotificationCompat.Builder(app, channel).setSmallIcon(R.drawable.ic_stat_moon).setContentTitle("Fajr").addAction(0, "Prayed", tap).build())

    /** Replacing a notification by one whose channel has no sound ends the sound it was playing. */
    @Test fun anAdhanThatIsPlayingStopsAndItsReminderStays() {
        post(1, Channels.prayer(AdhanSound.ADHAN1))
        post(2, Channels.prayer(AdhanSound.PHONE))
        post(3, Channels.TASKS)
        AdhanHush.hush(app)
        val byId = manager.activeNotifications.associate { it.id to it.notification }
        assertThat(byId.getValue(1).channelId).isEqualTo(Channels.PRAYER_RECITED)
        assertThat(byId.getValue(2).channelId).isEqualTo(Channels.PRAYER_RECITED)
        assertThat(byId.getValue(3).channelId).isEqualTo(Channels.TASKS)
        assertThat(byId.getValue(1).extras.getString(Notification.EXTRA_TITLE)).isEqualTo("Fajr")
        assertThat(byId.getValue(1).actions.map { it.title.toString() }).containsExactly("Prayed")
        assertThat(byId.getValue(1).flags and Notification.FLAG_ONLY_ALERT_ONCE).isNotEqualTo(0)
    }

    @Test fun withNoReciterPlayingTheServiceIsNotStarted() {
        AdhanHush.hush(app)
        assertThat(shadowOf(app).nextStartedService).isNull()
    }
}
