package uz.sakina.notify

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Duration
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource
import uz.sakina.R

/** A reciter's adhan plays to the end from a foreground service whose notification is the reminder, with Stop. */
@RunWith(AndroidJUnit4::class)
class AdhanPlayerServiceTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private val id = 42

    @Before fun setUp() {
        Channels.create(app)
        // Every recording "lasts" three seconds here.
        ShadowMediaPlayer.setMediaInfoProvider { _: DataSource -> ShadowMediaPlayer.MediaInfo(3_000, 0) }
    }

    private fun reminder(stop: Boolean): Notification {
        val b = NotificationCompat.Builder(app, Channels.PRAYER_RECITED).setSmallIcon(R.drawable.ic_stat_moon).setContentTitle("Fajr")
        return (if (stop) AdhanPlayerService.withStop(app, b, id) else b.setOnlyAlertOnce(true)).build()
    }

    private fun start(): ServiceController<AdhanPlayerService> {
        val intent = AdhanPlayerService.playIntent(app, R.raw.adhan_fajr_mishari_rashid, id, reminder(stop = true), reminder(stop = false))
        val controller = Robolectric.buildService(AdhanPlayerService::class.java, intent).create().startCommand(0, 1)
        shadowOf(Looper.getMainLooper()).idle()
        return controller
    }

    private fun send(controller: ServiceController<AdhanPlayerService>, intent: Intent) {
        controller.withIntent(intent).startCommand(0, 2)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun actionTitles(n: Notification?) = n?.actions.orEmpty().map { it.title.toString() }

    @Test fun playsToTheEndThenLeavesTheReminderWithoutStop() {
        val service = start().get()
        assertThat(shadowOf(service).lastForegroundNotificationId).isEqualTo(id)
        assertThat(actionTitles(shadowOf(service).lastForegroundNotification)).contains(app.getString(R.string.reminders_stop))
        assertThat(AdhanPlayerService.playingId).isEqualTo(id)

        // Still playing two seconds in (the recording "lasts" three), done after it.
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertThat(shadowOf(service).isStoppedBySelf).isFalse()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        assertThat(shadowOf(service).isStoppedBySelf).isTrue()
        assertThat(AdhanPlayerService.playingId).isNull()
        // The reminder stays, Prayed and all, without the Stop button.
        val left = shadowOf(notifications).getNotification(id)
        assertThat(left).isNotNull()
        assertThat(actionTitles(left)).doesNotContain(app.getString(R.string.reminders_stop))
    }

    @Test fun stopEndsItAndKeepsTheReminder() {
        val controller = start()
        send(controller, AdhanPlayerService.stopIntent(app, dismiss = false))
        assertThat(shadowOf(controller.get()).isStoppedBySelf).isTrue()
        assertThat(shadowOf(notifications).getNotification(id)).isNotNull()
    }

    @Test fun dismissingTheReminderOrTappingPrayedEndsItWithoutBringingTheReminderBack() {
        val controller = start()
        send(controller, AdhanPlayerService.stopIntent(app, dismiss = true))
        assertThat(shadowOf(controller.get()).isStoppedBySelf).isTrue()
        assertThat(shadowOf(notifications).getNotification(id)).isNull()
    }

    @Test fun turningThePhoneSilentStopsIt() {
        val service = start().get()
        app.getSystemService(AudioManager::class.java).ringerMode = AudioManager.RINGER_MODE_SILENT
        app.sendBroadcast(Intent(AudioManager.RINGER_MODE_CHANGED_ACTION))
        shadowOf(Looper.getMainLooper()).idle()
        assertThat(shadowOf(service).isStoppedBySelf).isTrue()
    }
}
