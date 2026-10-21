package uz.sakina.focus

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import uz.sakina.focus.platform.FocusController
import uz.sakina.testing.TestEnv

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class FocusControllerTest {
    private val env = TestEnv()
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))

    /** A clock the test moves forward. */
    private class MovableClock(var now: Instant, private val zone: ZoneId) : Clock() {
        override fun getZone() = zone
        override fun withZone(zone: ZoneId?) = this
        override fun instant() = now
    }
    private val clock = MovableClock(env.now, env.zone)
    private val controller = FocusController(app, env.focus, clock, uz.sakina.ui.state.DayStateSource(env.settings, clock), env.settings)

    init {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        FocusController.createChannels(app)
    }

    @After fun tearDown() = env.close()

    private fun ongoing() = notifications.allNotifications.firstOrNull { it.channelId == FocusController.CHANNEL_TIMER }
    private fun alert() = notifications.allNotifications.firstOrNull { it.channelId == FocusController.CHANNEL_DONE }

    @Test fun startingArmsAnExactAlarmAtTheDeadlineAndShowsACountdown() = runBlocking {
        controller.start("Thesis")
        val alarm = alarms.nextScheduledAlarm!!
        assertThat(alarm.triggerAtTime).isEqualTo(env.now.plus(Duration.ofMinutes(25)).toEpochMilli())
        assertThat(alarm.type).isEqualTo(AlarmManager.RTC_WAKEUP)
        val n = ongoing()!!
        assertThat(n.`when`).isEqualTo(alarm.triggerAtTime)
        assertThat(n.extras.getBoolean(android.app.Notification.EXTRA_CHRONOMETER_COUNT_DOWN)).isTrue()
        assertThat(n.actions.map { it.title.toString() }).containsExactly("Pause", "Skip", "Reset").inOrder()
    }

    @Test fun pausingCancelsTheAlarmAndResumingMovesIt() = runBlocking {
        controller.start(null)
        clock.now = clock.now.plus(Duration.ofMinutes(10))
        controller.pause()
        assertThat(alarms.scheduledAlarms).isEmpty()
        assertThat(ongoing()!!.actions.map { it.title.toString() }).containsExactly("Resume", "Reset").inOrder()
        clock.now = clock.now.plus(Duration.ofHours(1))
        controller.resume()
        assertThat(alarms.nextScheduledAlarm!!.triggerAtTime).isEqualTo(clock.now.plus(Duration.ofMinutes(15)).toEpochMilli())
    }

    @Test fun theDeadlineRecordsTheSessionAlertsAndClearsTheCountdown() = runBlocking {
        controller.start("Read")
        clock.now = clock.now.plus(Duration.ofMinutes(25))
        controller.onDeadline()
        assertThat(env.focus.sessionsSince(env.now).first().single().completed).isTrue()
        assertThat(ongoing()).isNull()
        assertThat(alarms.scheduledAlarms).isEmpty()
        val a = alert()!!
        assertThat(a.extras.getString(android.app.Notification.EXTRA_TITLE)).isEqualTo("Focus finished")
        assertThat(a.actions.single().title.toString()).isEqualTo("Start Short break")
    }

    @Test fun aDeadlineMissedWhileTheAppWasDeadIsCaughtUpOnRestore() = runBlocking {
        controller.start(null)
        alarms.scheduledAlarms.toList().forEach { a -> a.operation?.let { app.getSystemService(AlarmManager::class.java).cancel(it) } } // e.g. force stop
        clock.now = clock.now.plus(Duration.ofHours(2))
        controller.restore()
        assertThat(env.focus.timer.first()).isEqualTo(FocusTimer.Idle(FocusMode.SHORT_BREAK, 1))
        assertThat(env.focus.sessionsSince(env.now).first().single().session.endedAt).isEqualTo(env.now.plus(Duration.ofMinutes(25)))
    }

    @Test fun restoreReArmsARunningTimerAfterAReboot() = runBlocking {
        controller.start(null)
        alarms.scheduledAlarms.toList().forEach { a -> a.operation?.let { app.getSystemService(AlarmManager::class.java).cancel(it) } }
        clock.now = clock.now.plus(Duration.ofMinutes(5))
        controller.restore()
        assertThat(alarms.nextScheduledAlarm!!.triggerAtTime).isEqualTo(env.now.plus(Duration.ofMinutes(25)).toEpochMilli())
    }

    @Test fun earlyDeadlineDeliveryDoesNothing() = runBlocking {
        controller.start(null)
        clock.now = clock.now.plus(Duration.ofMinutes(24))
        controller.onDeadline()
        assertThat(env.focus.timer.first()).isInstanceOf(FocusTimer.Running::class.java)
        assertThat(alert()).isNull()
    }

    @Test fun withSoundOffTheAlertIsSilent() = runBlocking {
        controller.saveSettings(FocusSettings(sound = false, vibrate = false))
        controller.start(null)
        clock.now = clock.now.plus(Duration.ofMinutes(25))
        controller.onDeadline()
        // NotificationCompat marks silent notifications by group-alert behaviour + no sound.
        assertThat(alert()!!.sound).isNull()
        assertThat(alert()!!.extras.getBoolean("android.silent", false) || alert()!!.groupAlertBehavior == android.app.Notification.GROUP_ALERT_SUMMARY).isTrue()
    }
}
