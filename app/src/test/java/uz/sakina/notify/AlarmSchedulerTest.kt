package uz.sakina.notify

import android.app.AlarmManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import uz.sakina.data.settings.ReminderMode
import uz.sakina.data.settings.ReminderPref
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.Prayer
import uz.sakina.prayer.TahajjudReminder
import uz.sakina.testing.TestEnv

@RunWith(AndroidJUnit4::class)
class AlarmSchedulerTest {
    private val env = TestEnv()
    private val context = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val scheduler = AlarmScheduler(context, env.planner, env.settings, env.clock)
    private val alarms = shadowOf(context.getSystemService(AlarmManager::class.java))

    @After fun tearDown() = env.close()

    private fun actions() = alarms.scheduledAlarms.map { shadowOf(it.operation).savedIntent.action }

    @Test fun doneTaskAlarmIsCancelledOnReschedule() = runBlocking {
        val day = LocalDate.of(2026, 10, 14) // tomorrow after Fajr: inside the 48 h window
        val id = env.planner.saveActivity(Activity(0, "Read", Category.EDUCATIONAL, Anchor.AfterPrayer(Prayer.FAJR), 20, RecurrenceRule.Once(day), day, null, 0, env.now))
        scheduler.reschedule()
        assertThat(actions().count { it == AlarmReceiver.ACTION_TASK }).isEqualTo(1)
        env.planner.setStatus(id, day, OccurrenceStatus.DONE, env.now)
        scheduler.reschedule()
        assertThat(actions().count { it == AlarmReceiver.ACTION_TASK }).isEqualTo(0)
    }

    @Test fun prayerTurnedOffIsCancelled() = runBlocking {
        scheduler.reschedule()
        val before = actions().count { it == AlarmReceiver.ACTION_PRAYER }
        env.settings.update { s -> s.copy(reminders = s.reminders.mapValues { ReminderPref(mode = ReminderMode.OFF) }) }
        scheduler.reschedule()
        assertThat(before).isGreaterThan(0)
        assertThat(actions().count { it == AlarmReceiver.ACTION_PRAYER }).isEqualTo(0)
    }

    /** Nothing else wakes the app when it is never opened, so one refresh that fails must not be the last. */
    @Test fun aRefreshThatFailsIsTriedAgain() {
        val broken = AlarmScheduler(context, env.planner, env.settings, object : java.time.Clock() {
            private var asked = 0
            override fun getZone() = env.zone
            override fun withZone(zone: java.time.ZoneId?) = this
            override fun instant(): java.time.Instant = if (asked++ == 0) env.now else error("nothing works today")
        })
        runBlocking { runCatching { broken.reschedule() } }
        val next = alarms.scheduledAlarms.single { shadowOf(it.operation).savedIntent.action == AlarmReceiver.ACTION_MAINTENANCE }
        assertThat(next.triggerAtTime).isEqualTo(env.now.plusSeconds(15 * 60).toEpochMilli())
    }

    /** Once it works, the next is at midnight or in twelve hours, and there is only one. */
    @Test fun aRefreshThatWorksIsNextDueByMidnight() {
        runBlocking { scheduler.reschedule() }
        val next = alarms.scheduledAlarms.single { shadowOf(it.operation).savedIntent.action == AlarmReceiver.ACTION_MAINTENANCE }
        assertThat(next.triggerAtTime).isEqualTo(java.time.LocalDateTime.parse("2026-10-14T00:01").atZone(env.zone).toInstant().toEpochMilli())
    }

    private fun naflTimes() = alarms.scheduledAlarms
        .filter { shadowOf(it.operation).savedIntent.action == AlarmReceiver.ACTION_NAFL }
        .map { it.triggerAtTime / 1000 }.sorted() // seconds: the prayer library's milliseconds vary between runs

    @Test fun naflAlarmsFollowTheChoice() = runBlocking {
        env.settings.update { it.copy(tahajjud = TahajjudReminder.BEFORE_FAJR_30) }
        scheduler.reschedule()
        val half = naflTimes()
        env.settings.update { it.copy(tahajjud = TahajjudReminder.BEFORE_FAJR_90) }
        scheduler.reschedule()
        assertThat(half).isNotEmpty()
        assertThat(naflTimes()).isEqualTo(half.map { it - 3_600 })
        env.settings.update { it.copy(tahajjud = TahajjudReminder.OFF) }
        scheduler.reschedule()
        assertThat(naflTimes()).isEmpty()
    }

    private fun simulateReboot() {
        val manager = context.getSystemService(AlarmManager::class.java)
        alarms.scheduledAlarms.toList().forEach { a -> a.operation?.let { manager.cancel(it) } }
    }

    @Test fun snoozeSurvivesARebootUntilTheTaskIsDone() = runBlocking {
        val day = LocalDate.of(2026, 10, 13)
        val id = env.planner.saveActivity(Activity(0, "Stretch", Category.PHYSICAL, Anchor.Fixed(23 * 60 + 15), 5, RecurrenceRule.Once(day), day, null, 0, env.now))
        scheduler.reschedule()
        scheduler.snooze(id, day, "Stretch", 5)
        assertThat(actions().count { it == AlarmReceiver.ACTION_TASK }).isEqualTo(2) // the 23:15 start + the snooze

        simulateReboot()
        AlarmScheduler(context, env.planner, env.settings, env.clock).reschedule()
        assertThat(actions().count { it == AlarmReceiver.ACTION_TASK }).isEqualTo(2)

        env.planner.setStatus(id, day, OccurrenceStatus.DONE, env.now)
        scheduler.reschedule()
        assertThat(actions().count { it == AlarmReceiver.ACTION_TASK }).isEqualTo(0)
    }
}
