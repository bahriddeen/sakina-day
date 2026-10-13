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
}
