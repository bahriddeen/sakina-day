package uz.sakina.notify

import com.google.common.truth.Truth.assertThat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Test
import uz.sakina.data.settings.AdhanSound
import uz.sakina.data.settings.AppSettings
import uz.sakina.data.settings.ReminderMode
import uz.sakina.data.settings.ReminderPref
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.OccurrenceOverride
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.CalcMethod
import uz.sakina.prayer.DuhaReminder
import uz.sakina.prayer.Nafl
import uz.sakina.prayer.Prayer
import uz.sakina.prayer.TahajjudReminder
import uz.sakina.ui.state.DayState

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
        val quit = gym.copy(id = 2, title = "No sugar", kind = uz.sakina.planner.HabitKind.QUIT)
        val tasks = plan(activities = listOf(quit)).filterIsInstance<AlarmEvent.TaskAlarm>()
        assertThat(tasks).isEmpty()
    }

    private val naflOn = base.copy(duha = DuhaReminder.AFTER_SUNRISE_45, tahajjud = TahajjudReminder.LAST_THIRD)
    private fun nafl(settings: AppSettings) = plan(settings).filterIsInstance<AlarmEvent.NaflAlarm>()

    // The prayer library leaves the current millisecond on its times, so two plans are compared to the second.
    private fun Instant.seconds() = truncatedTo(java.time.temporal.ChronoUnit.SECONDS)
    private fun naflSeconds(settings: AppSettings) = nafl(settings).map { it.copy(at = it.at.seconds()) }
    private fun List<AlarmEvent>.prayerSeconds() = filterIsInstance<AlarmEvent.PrayerAlarm>().map { it.copy(at = it.at.seconds()) }

    @Test fun naflRemindersInTheNext48Hours() {
        assertThat(nafl(base)).isEmpty()
        val events = nafl(naflOn)
        val days = arrayOf(LocalDate.of(2026, 10, 13), LocalDate.of(2026, 10, 14))
        assertThat(events.filter { it.nafl == Nafl.DUHA }.map { it.day }).containsExactly(*days)
        assertThat(events.filter { it.nafl == Nafl.TAHAJJUD }.map { it.day }).containsExactly(*days)
        assertThat(events.all { it.at > now && it.at <= now.plus(Duration.ofHours(48)) }).isTrue()
        val all = plan(naflOn)
        assertThat(all.map { it.requestCode }.toSet()).hasSize(all.size)
        assertThat(all.prayerSeconds()).isEqualTo(plan().prayerSeconds())
    }

    @Test fun naflNeedsALocationAndIgnoresTheTaskToggle() {
        assertThat(nafl(AppSettings(timezone = zone.id, duha = DuhaReminder.HALFWAY, tahajjud = TahajjudReminder.LAST_THIRD))).isEmpty()
        assertThat(naflSeconds(naflOn.copy(taskRemindersEnabled = false))).isEqualTo(naflSeconds(naflOn))
    }

    @Test fun aLastThirdBeforeMidnightIsPlanned() {
        // Tashkent's coordinates read on a UTC clock: Fajr just after midnight, so the last third starts the evening before.
        val events = nafl(base.copy(timezone = "UTC", tahajjud = TahajjudReminder.LAST_THIRD))
        assertThat(events).isNotEmpty()
        assertThat(events.all { it.at.atZone(ZoneId.of("UTC")).toLocalDate() == it.day.minusDays(1) }).isTrue()
    }

    @Test fun farNorthNeverPutsDuhaAtDhuhr() {
        for (date in listOf("2026-06-21", "2026-12-21")) {
            val north = AppSettings(latitude = 69.65, longitude = 18.96, timezone = "Europe/Oslo", duha = DuhaReminder.AFTER_SUNRISE_60, tahajjud = TahajjudReminder.BEFORE_FAJR_90)
            val state = DayState.from(north, Instant.parse("${date}T00:00:00Z"))
            NotificationPlanner.plan(state, emptyList(), emptyList()).filterIsInstance<AlarmEvent.NaflAlarm>()
                .filter { it.nafl == Nafl.DUHA }
                .forEach { assertThat(it.at).isLessThan(state.schedule(it.day)!!.timeOf(Prayer.DHUHR)) }
        }
    }
}
