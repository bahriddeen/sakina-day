package uz.sakina.ui.upcoming

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.Prayer
import uz.sakina.testing.TestEnv
import uz.sakina.testing.await

/** Upcoming: every day from today, tasks in time order, habits apart; more days load on demand; only today ticks. */
@RunWith(AndroidJUnit4::class)
class UpcomingViewModelTest {
    private val env = TestEnv()
    private val today = LocalDate.of(2026, 10, 13)
    private fun activity(title: String, rule: RecurrenceRule, track: Boolean, prayer: Prayer = Prayer.ISHA, sort: Int = 0) = Activity(
        0, title, Category.SPIRITUAL, Anchor.AfterPrayer(prayer), 30, rule, LocalDate.of(2026, 10, 1), null, sort, env.now, trackHabit = track,
    )
    private val ids = runBlocking {
        listOf(
            env.planner.saveActivity(activity("Night Dhikr", RecurrenceRule.Daily, track = true)),
            env.planner.saveActivity(activity("Call parents", RecurrenceRule.Daily, track = false, prayer = Prayer.ISHA, sort = 1)),
            env.planner.saveActivity(activity("Morning walk", RecurrenceRule.Daily, track = false, prayer = Prayer.FAJR, sort = 2)),
            env.planner.saveActivity(activity("Dentist", RecurrenceRule.Once(today.plusDays(3)), track = false, prayer = Prayer.DHUHR)),
        )
    }
    private val vm = env.vm { UpcomingViewModel(env.planner, env.dayState, env.clock) }

    @After fun tearDown() = env.close()

    @Test fun everyDayFromTodayWithTasksInTimeOrderAndHabitsApart() {
        val ui = vm.ui.await { it != null }!!
        assertThat(ui.days.first().date).isEqualTo(today)
        assertThat(ui.days).hasSize(UpcomingViewModel.FIRST_DAYS)
        val first = ui.days.first()
        assertThat(first.tasks.map { it.activity.title }).containsExactly("Morning walk", "Call parents").inOrder()
        assertThat(first.habits.map { it.activity.title }).containsExactly("Night Dhikr")
        assertThat(ui.days[3].tasks.map { it.activity.title }).contains("Dentist")
        assertThat(ui.days[2].tasks.map { it.activity.title }).doesNotContain("Dentist")
    }

    @Test fun aFarDayLoadsMoreDaysAndTheListGrowsAtTheEnd() {
        vm.ui.await { it != null }
        vm.showUntil(today.plusDays(100))
        assertThat(vm.ui.await { it != null && it.days.size > 100 }!!.days.any { it.date == today.plusDays(100) }).isTrue()
        val before = vm.ui.value!!.days.size
        vm.loadMore()
        assertThat(vm.ui.await { it != null && it.days.size == before + UpcomingViewModel.STEP }).isNotNull()
    }

    @Test fun onlyTodaysTaskCanBeTicked() {
        val ui = vm.ui.await { it != null }!!
        val future = ui.days[1].tasks.first()
        vm.toggleDone(future)
        val walk = ui.days[0].tasks.first()
        vm.toggleDone(walk)
        val after = vm.ui.await { u -> u != null && u.days[0].tasks.first().isDone }!!
        assertThat(after.days[1].tasks.none { it.isDone }).isTrue()
    }
}
