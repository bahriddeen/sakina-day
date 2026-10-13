package so.mindful.notify

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test
import so.mindful.data.settings.AdhanSound
import so.mindful.data.settings.AppSettings
import so.mindful.data.settings.ReminderMode
import so.mindful.data.settings.ReminderPref
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.OccurrenceOverride
import so.mindful.planner.OccurrenceStatus
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.CalcMethod
import so.mindful.prayer.Prayer
import so.mindful.ui.state.DayState

class NotificationPlannerTest {
    private val zone = ZoneId.of("Asia/Tashkent")
    private val now: Instant = LocalDateTime.parse("2026-10-12T23:11").atZone(zone).toInstant()
    private val base = AppSettings(latitude = 41.31, longitude = 69.28, timezone = zone.id, method = CalcMethod.ISNA)
    private val gym = Activity(1, "Gym", Category.PHYSICAL, Anchor.AfterPrayer(Prayer.FAJR), 60, RecurrenceRule.Daily, LocalDate.of(2026, 10, 1), null, 0, Instant.EPOCH)

    private fun plan(settings: AppSettings = base, activities: List<Activity> = emptyList(), overrides: List<OccurrenceOverride> = emptyList()) =
        NotificationPlanner.plan(DayState.from(settings, now), activities, overrides)

    @Test fun prayersInTheNext48HoursSkippingSunrise() {
        val prayers = plan().filterIsInstance<AlarmEvent.PrayerAlarm>()
        assertThat(prayers.map { it.prayer }.toSet()).containsExactly(Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)
        assertThat(prayers.all { it.at > now && it.at <= now.plus(Duration.ofHours(48)) }).isTrue()
        assertThat(prayers.size).isAtLeast(9)
        assertThat(prayers.first().prayer).isEqualTo(Prayer.FAJR) // next after Isha at 23:11
    }

    @Test fun leadTimeAndOffAndSound() {
        val settings = base.copy(
            reminders = base.reminders + (Prayer.FAJR to ReminderPref(ReminderMode.LEAD, 15, AdhanSound.ADHAN2)) + (Prayer.DHUHR to ReminderPref(mode = ReminderMode.OFF)),
        )
        val events = plan(settings).filterIsInstance<AlarmEvent.PrayerAlarm>()
        assertThat(events.none { it.prayer == Prayer.DHUHR }).isTrue()
        val fajr = events.first { it.prayer == Prayer.FAJR }
        assertThat(fajr.leadMin).isEqualTo(15)
        assertThat(fajr.sound).isEqualTo(AdhanSound.ADHAN2)
        assertThat(LocalDateTime.ofInstant(fajr.at, zone).toLocalTime().truncatedTo(java.time.temporal.ChronoUnit.MINUTES).toString()).isEqualTo("05:01")
    }

    @Test fun tasksFollowTheToggleAndSkipDoneAndSkipped() {
        val day = LocalDate.of(2026, 10, 13)
        assertThat(plan(activities = listOf(gym)).filterIsInstance<AlarmEvent.TaskAlarm>().map { it.day }).containsAtLeast(day, day.plusDays(1))
        assertThat(plan(base.copy(taskRemindersEnabled = false), listOf(gym)).filterIsInstance<AlarmEvent.TaskAlarm>()).isEmpty()
        val done = listOf(OccurrenceOverride(1, day, OccurrenceStatus.DONE), OccurrenceOverride(1, day.plusDays(1), OccurrenceStatus.SKIPPED))
        assertThat(plan(activities = listOf(gym), overrides = done).filterIsInstance<AlarmEvent.TaskAlarm>().map { it.day }).containsNoneOf(day, day.plusDays(1))
    }

    @Test fun noLocationMeansNoPrayerAlarmsButFixedTasksStillRing() {
        val fixed = gym.copy(id = 2, anchor = Anchor.Fixed(9 * 60))
        val events = plan(AppSettings(timezone = zone.id), listOf(gym, fixed))
        assertThat(events.filterIsInstance<AlarmEvent.PrayerAlarm>()).isEmpty()
        assertThat(events.filterIsInstance<AlarmEvent.TaskAlarm>().map { it.activityId }.toSet()).containsExactly(2L)
    }

    @Test fun requestCodesAreStableAndUnique() {
        val a = plan(activities = listOf(gym))
        val b = plan(activities = listOf(gym))
        assertThat(a.map { it.requestCode }).isEqualTo(b.map { it.requestCode })
        assertThat(a.map { it.requestCode }.toSet()).hasSize(a.size)
    }

    @Test fun quitHabitsGetNoReminders() {
        val quit = gym.copy(id = 2, title = "No sugar", kind = so.mindful.planner.HabitKind.QUIT)
        val tasks = plan(activities = listOf(quit)).filterIsInstance<AlarmEvent.TaskAlarm>()
        assertThat(tasks).isEmpty()
    }
}
