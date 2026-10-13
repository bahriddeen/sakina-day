package so.mindful.ui.stats

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.planner.Activity
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.OccurrenceStatus
import so.mindful.planner.RecurrenceRule
import so.mindful.planner.StatsWindow
import so.mindful.prayer.Prayer
import so.mindful.testing.TestEnv
import so.mindful.testing.await

@RunWith(AndroidJUnit4::class)
class StatsViewModelTest {
    private val env = TestEnv()
    private val today = LocalDate.of(2026, 10, 13)
    private fun act(title: String, cat: Category, min: Int) = runBlocking {
        env.planner.saveActivity(Activity(0, title, cat, Anchor.AfterPrayer(Prayer.ISHA), min, RecurrenceRule.Daily, LocalDate.of(2026, 7, 1), null, 0, env.now))
    }
    private val gym = act("Gym", Category.PHYSICAL, 90)
    private val walk = act("Walk", Category.PHYSICAL, 30)
    init {
        runBlocking {
            env.planner.setStatus(gym, today, OccurrenceStatus.DONE, env.now)
            env.planner.setStatus(walk, today.minusDays(1), OccurrenceStatus.DONE, env.now)
            env.planner.setStatus(walk, today.minusDays(2), OccurrenceStatus.DONE, env.now)
            env.planner.setStatus(gym, today.minusDays(20), OccurrenceStatus.DONE, env.now)
        }
    }
    private val vm = env.vm { StatsViewModel(env.planner, env.dayState) }

    @After fun tearDown() = env.close()

    @Test fun defaultsToThirtyDaysAndSwitchesWindow() {
        assertThat(vm.ui.await { it != null }!!.summary.window).isEqualTo(StatsWindow.MONTH)
        assertThat(vm.ui.value!!.summary.minutes).isEqualTo(240)
        vm.setWindow(StatsWindow.WEEK)
        assertThat(vm.ui.await { it?.summary?.window == StatsWindow.WEEK }!!.summary.minutes).isEqualTo(150)
    }

    @Test fun selectingACategoryRanksItsActivities() {
        vm.selectCategory(Category.PHYSICAL)
        val top = vm.ui.await { it?.top?.isNotEmpty() == true }!!.top
        assertThat(top.map { it.first.title to it.second }).containsExactly("Gym" to 180, "Walk" to 60).inOrder()
    }
}
