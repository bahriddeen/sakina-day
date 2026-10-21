package uz.sakina.qazo

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.LocalDateTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import uz.sakina.qazo.notify.QazoReminders
import uz.sakina.testing.TestEnv

@RunWith(AndroidJUnit4::class)
class QazoRemindersTest {
    private val env = TestEnv() // Tuesday 2026-10-13 23:11, Tashkent
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val alarms = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val notifications = shadowOf(app.getSystemService(NotificationManager::class.java))
    private val reminders = QazoReminders(app, env.qazo, env.clock, env.dayState, env.settings)

    init {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        reminders.onCreate()
    }

    @After fun tearDown() = env.close()

    private fun at(s: String) = LocalDateTime.parse(s).atZone(env.zone).toInstant().toEpochMilli()

    @Test fun eachEnabledReminderIsSetForItsNextTime() = runBlocking {
        env.qazo.startManual()
        env.qazo.addReminder(21 * 60) // already passed today → tomorrow
        env.qazo.addReminder(23 * 60 + 30) // later tonight
        val off = env.qazo.addReminder(6 * 60)
        env.qazo.setReminderEnabled(off, false)
        reminders.reschedule()
        assertThat(alarms.scheduledAlarms.map { it.triggerAtTime }).containsExactly(at("2026-10-14T21:00"), at("2026-10-13T23:30"))
        Unit
    }

    @Test fun removedRemindersAreCancelled() = runBlocking {
        env.qazo.startManual()
        val id = env.qazo.addReminder(21 * 60)
        reminders.reschedule()
        env.qazo.deleteReminder(id)
        reminders.reschedule()
        assertThat(alarms.scheduledAlarms).isEmpty()
    }

    @Test fun remindsWhileTodaysGoalIsOpenAndStaysQuietOnceItIsMet() = runBlocking {
        env.qazo.startManual()
        env.qazo.setRemaining(QazoPrayer.FAJR, 10)
        env.qazo.setDailyGoal(2)
        env.qazo.madeUp(QazoPrayer.FAJR, env.now)
        reminders.fire()
        val n = notifications.allNotifications.single()
        assertThat(n.extras.getString(android.app.Notification.EXTRA_TITLE)).isEqualTo("Qazo: 1 of 2 today")
        assertThat(n.extras.getString(android.app.Notification.EXTRA_TEXT)).isEqualTo("9 prayers left to make up")

        app.getSystemService(NotificationManager::class.java).cancelAll()
        env.qazo.madeUp(QazoPrayer.FAJR, env.now)
        reminders.fire()
        assertThat(notifications.allNotifications).isEmpty()
    }

    @Test fun nothingLeftMeansNoReminder() = runBlocking {
        env.qazo.startManual()
        reminders.fire()
        assertThat(notifications.allNotifications).isEmpty()
    }
}
