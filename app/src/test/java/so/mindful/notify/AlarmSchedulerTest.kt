package so.mindful.notify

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
import so.mindful.data.settings.ReminderMode
import so.mindful.data.settings.ReminderPref
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.OccurrenceStatus
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.Prayer
import so.mindful.testing.TestEnv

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
