package so.mindful.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.data.db.MindfulDatabase
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.OccurrenceStatus
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.Prayer

@RunWith(AndroidJUnit4::class)
class PlannerRepositoryTest {
    private lateinit var db: MindfulDatabase
    private lateinit var repo: PlannerRepository
    private val day = LocalDate.of(2026, 10, 13)
    private val now = Instant.ofEpochMilli(1_791_900_000_000)

    private fun activity(title: String, rule: RecurrenceRule = RecurrenceRule.Weekly(setOf(2, 4)), anchor: Anchor = Anchor.AfterPrayer(Prayer.ISHA)) =
        Activity(0, title, Category.PHYSICAL, anchor, 90, rule, day, null, 0, now)

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), MindfulDatabase::class.java)
            .allowMainThreadQueries().build()
        repo = PlannerRepository(db)
    }

    @After fun tearDown() = db.close()

    @Test fun savesAndReadsBackActivitiesWithRulesAndAnchors() = runBlocking {
        val id = repo.saveActivity(activity("Gym"))
        repo.saveActivity(activity("Call", RecurrenceRule.Once(day), Anchor.Fixed(20 * 60)))
        val all = repo.observeActivities().first()
        assertThat(all.map { it.title }).containsExactly("Gym", "Call")
        assertThat(all.first { it.id == id }.rule).isEqualTo(RecurrenceRule.Weekly(setOf(2, 4)))
        assertThat(all.first { it.title == "Call" }.anchor).isEqualTo(Anchor.Fixed(20 * 60))
    }

    @Test fun updatesExistingActivity() = runBlocking {
        val id = repo.saveActivity(activity("Gym"))
        repo.saveActivity(activity("Gym").copy(id = id, durationMin = 60))
        assertThat(repo.observeActivities().first().single().durationMin).isEqualTo(60)
    }

    @Test fun statusRoundTripAndClearingDeletesTheRow() = runBlocking {
        val id = repo.saveActivity(activity("Gym"))
        repo.setStatus(id, day, OccurrenceStatus.DONE, now)
        assertThat(repo.observeDone(day, day).first().single().doneAt).isEqualTo(now)
        repo.setStatus(id, day, null, now)
        assertThat(repo.observeOverrides(day, day).first()).isEmpty()
    }

    @Test fun reorderWritesPerDaySortOverrides() = runBlocking {
        val a = repo.saveActivity(activity("A"))
        val b = repo.saveActivity(activity("B"))
        repo.reorder(day, listOf(b, a))
        val overrides = repo.observeOverrides(day, day).first().associateBy { it.activityId }
        assertThat(overrides.getValue(b).sortOrderOverride).isEqualTo(0)
        assertThat(overrides.getValue(a).sortOrderOverride).isEqualTo(1)
    }

    @Test fun deletingActivityCascadesToOverrides() = runBlocking {
        val id = repo.saveActivity(activity("Gym"))
        repo.setStatus(id, day, OccurrenceStatus.DONE, now)
        repo.deleteActivity(id)
        assertThat(repo.observeAllDone().first()).isEmpty()
    }

    @Test fun prayerLogToggle() = runBlocking {
        repo.setPrayed(day, Prayer.FAJR, true, now)
        assertThat(repo.observePrayerLog(day, day).first().single().prayer).isEqualTo(Prayer.FAJR)
        repo.setPrayed(day, Prayer.FAJR, false, now)
        assertThat(repo.observePrayerLog(day, day).first()).isEmpty()
    }

    @Test fun lastUsedDurationCategoryAndSortOrder() = runBlocking {
        assertThat(repo.nextSortOrder()).isEqualTo(0)
        repo.saveActivity(activity("Gym"))
        assertThat(repo.lastDurationFor("gym")).isEqualTo(90)
        assertThat(repo.lastCategoryFor("GYM")).isEqualTo(Category.PHYSICAL)
        assertThat(repo.lastDurationFor("Swim")).isNull()
        assertThat(repo.nextSortOrder()).isEqualTo(1)
    }

    @Test fun deleteWithUndoRestoresActivityAndItsOverrides() = runBlocking {
        val id = repo.saveActivity(activity("Gym"))
        repo.setStatus(id, day, OccurrenceStatus.DONE, now)
        val snapshot = repo.snapshotActivity(id)!!
        repo.deleteActivity(id)
        repo.restoreActivity(snapshot)
        assertThat(repo.observeActivities().first().single().id).isEqualTo(id)
        assertThat(repo.observeAllDone().first().single().activityId).isEqualTo(id)
    }

    @Test fun deletingAHabitRemovesEveryPartAndUndoBringsThemAllBack() = runBlocking {
        val id = repo.saveActivity(activity("Gym").copy(rule = RecurrenceRule.Daily))
        repo.setStatus(id, day.minusDays(1), OccurrenceStatus.DONE, now)
        val newId = repo.splitActivity(repo.getActivity(id)!!, day, repo.getActivity(id)!!.copy(rule = RecurrenceRule.Weekdays))
        repo.setStatus(newId, day, OccurrenceStatus.DONE, now)

        val snapshot = repo.deleteWithSnapshot(newId)!!
        assertThat(repo.observeActivities().first()).isEmpty()
        assertThat(repo.observeAllDone().first()).isEmpty()

        repo.restoreActivity(snapshot)
        assertThat(repo.observeActivities().first().map { it.id }).containsExactly(id, newId)
        assertThat(repo.observeAllDone().first()).hasSize(2)
    }

    @Test fun occurrenceIsOpenUntilDoneSkippedOrDeleted() = runBlocking {
        val id = repo.saveActivity(activity("Gym"))
        assertThat(repo.isOccurrenceOpen(id, day)).isTrue()
        repo.setStatus(id, day, OccurrenceStatus.DONE, now)
        assertThat(repo.isOccurrenceOpen(id, day)).isFalse()
        repo.setStatus(id, day, OccurrenceStatus.SKIPPED, now)
        assertThat(repo.isOccurrenceOpen(id, day)).isFalse()
        repo.setStatus(id, day, null, now)
        assertThat(repo.isOccurrenceOpen(id, day)).isTrue()
        repo.deleteActivity(id)
        assertThat(repo.isOccurrenceOpen(id, day)).isFalse()
    }

    @Test fun doneRemembersTheDurationAtThatTime() = runBlocking {
        val id = repo.saveActivity(activity("Gym"))
        repo.setStatus(id, day, OccurrenceStatus.DONE, now)
        repo.saveActivity(repo.getActivity(id)!!.copy(durationMin = 60))
        assertThat(repo.observeAllDone().first().single().doneMinutes).isEqualTo(90)
    }

    private suspend fun daily(title: String, from: LocalDate) =
        repo.saveActivity(activity(title).copy(rule = RecurrenceRule.Daily, startDate = from))

    private suspend fun groups() = so.mindful.planner.HabitSeries.group(repo.observeActivities().first(), day)

    @Test fun stoppingAHabitEndsItYesterdayAndKeepsItsHistory() = runBlocking {
        val id = daily("Run", day.minusDays(10))
        repo.setStatus(id, day.minusDays(1), OccurrenceStatus.DONE, now)
        repo.setStatus(id, day.minusDays(3), OccurrenceStatus.DONE, now)
        repo.stopHabit(id, day)
        assertThat(repo.getActivity(id)!!.endDate).isEqualTo(day.minusDays(1))
        assertThat(repo.observeAllDone().first()).hasSize(2) // history stays for Statistics
        assertThat(groups()).isEmpty()
        assertThat(so.mindful.planner.HabitSeries.stopped(repo.observeActivities().first(), day).single().current.id).isEqualTo(id)
    }

    @Test fun stoppingAfterDoingItTodayEndsItTonight() = runBlocking {
        val id = daily("Run", day.minusDays(10))
        repo.setStatus(id, day, OccurrenceStatus.DONE, now)
        repo.stopHabit(id, day)
        assertThat(repo.getActivity(id)!!.endDate).isEqualTo(day)
    }

    @Test fun restartingContinuesTheSameHabitAndTheStoppedDaysAreNotMisses() = runBlocking {
        val id = daily("Run", day.minusDays(10))
        repo.setStatus(id, day.minusDays(7), OccurrenceStatus.DONE, now)
        repo.setStatus(id, day.minusDays(6), OccurrenceStatus.DONE, now)
        repo.stopHabit(id, day.minusDays(5)) // stopped five days ago
        val newId = repo.restartHabit(id, day)
        val series = groups().single()
        assertThat(series.members.map { it.id }).containsExactly(id, newId)
        assertThat(series.current.id).isEqualTo(newId)
        val done = repo.observeAllDone().first().map { it.date }.toSet()
        // The two days before the pause still count as a streak: the pause itself is not "missed".
        assertThat(so.mindful.planner.HabitStats.streak(series, done, day)).isEqualTo(2)
    }

    @Test fun restartingTheDayItWasStoppedTonightStartsTomorrow() = runBlocking {
        val id = daily("Run", day.minusDays(10))
        repo.setStatus(id, day, OccurrenceStatus.DONE, now)
        repo.stopHabit(id, day)
        val newId = repo.restartHabit(id, day)
        assertThat(repo.getActivity(newId)!!.startDate).isEqualTo(day.plusDays(1)) // never twice on one day
    }

    @Test fun habitsKeepTheOrderYouChoseThroughScheduleChanges() = runBlocking {
        val a = daily("Read", day.minusDays(3))
        val b = daily("Run", day.minusDays(3))
        val c = daily("Walk", day.minusDays(3))
        val bNew = repo.splitActivity(repo.getActivity(b)!!, day, repo.getActivity(b)!!.copy(rule = RecurrenceRule.Weekdays))
        repo.reorderHabits(listOf(c, bNew, a))
        assertThat(groups().map { it.current.title }).containsExactly("Walk", "Run", "Read").inOrder()
        // Another schedule change later keeps the position.
        val bNewer = repo.splitActivity(repo.getActivity(bNew)!!, day.plusDays(1), repo.getActivity(bNew)!!.copy(rule = RecurrenceRule.Daily))
        assertThat(so.mindful.planner.HabitSeries.group(repo.observeActivities().first(), day.plusDays(1)).map { it.current.id })
            .containsExactly(c, bNewer, a).inOrder()
    }

    @Test fun newHabitsGoToTheEndOfAnOrderedList() = runBlocking {
        val a = daily("Read", day.minusDays(3))
        val b = daily("Run", day.minusDays(3))
        repo.reorderHabits(listOf(b, a))
        daily("New one", day)
        assertThat(groups().map { it.current.title }).containsExactly("Run", "Read", "New one").inOrder()
    }

    @Test fun aStopThatHasNotHappenedYetCanBeCancelled() = runBlocking {
        val id = daily("Run", day.minusDays(10))
        repo.setStatus(id, day, OccurrenceStatus.DONE, now)
        repo.stopHabit(id, day) // ends tonight
        repo.keepHabitGoing(id, day)
        assertThat(repo.getActivity(id)!!.endDate).isNull()
        // A habit that already ended is restarted instead; cancelling does nothing.
        repo.stopHabit(id, day.minusDays(3))
        repo.keepHabitGoing(id, day)
        assertThat(repo.getActivity(id)!!.endDate).isEqualTo(day.minusDays(4))
    }

    @Test fun aHabitsLookAppliesToEveryPartOfIt() = runBlocking {
        val id = daily("Run", day.minusDays(3))
        val newId = repo.splitActivity(repo.getActivity(id)!!, day, repo.getActivity(id)!!.copy(rule = RecurrenceRule.Weekdays))
        repo.updateHabitLook(newId) { it.copy(title = "Morning run", iconKey = "material:run", colorKey = "orange", description = "5 km", streakGoal = 21) }
        for (a in listOf(repo.getActivity(id)!!, repo.getActivity(newId)!!)) {
            assertThat(listOf(a.title, a.iconKey, a.colorKey, a.description, a.streakGoal)).containsExactly("Morning run", "material:run", "orange", "5 km", 21).inOrder()
        }
    }

    @Test fun notesBelongToTheWholeHabitAndGoWithItWhenDeleted() = runBlocking {
        val notes = NoteRepository(db)
        val id = daily("Run", day.minusDays(3))
        notes.save(so.mindful.data.db.NoteOwner.HABIT, repo.getActivity(id)!!.seriesKey, day.minusDays(1), "Rained, ran anyway", now)
        val newId = repo.splitActivity(repo.getActivity(id)!!, day, repo.getActivity(id)!!.copy(rule = RecurrenceRule.Weekdays))
        assertThat(notes.observe(so.mindful.data.db.NoteOwner.HABIT, repo.getActivity(newId)!!.seriesKey).first()).hasSize(1)
        val snapshot = repo.deleteWithSnapshot(newId)!!
        assertThat(notes.observe(so.mindful.data.db.NoteOwner.HABIT, id).first()).isEmpty()
        repo.restoreActivity(snapshot)
        assertThat(notes.observe(so.mindful.data.db.NoteOwner.HABIT, id).first().single().text).isEqualTo("Rained, ran anyway")
    }

    @Test fun oneNotePerDayAndAnEmptyNoteRemovesIt() = runBlocking {
        val notes = NoteRepository(db)
        notes.save(so.mindful.data.db.NoteOwner.HABIT, 7, day, "first", now)
        notes.save(so.mindful.data.db.NoteOwner.HABIT, 7, day, "second", now)
        assertThat(notes.observe(so.mindful.data.db.NoteOwner.HABIT, 7).first().map { it.text }).containsExactly("second")
        notes.save(so.mindful.data.db.NoteOwner.HABIT, 7, day, "   ", now)
        assertThat(notes.observe(so.mindful.data.db.NoteOwner.HABIT, 7).first()).isEmpty()
    }
}
