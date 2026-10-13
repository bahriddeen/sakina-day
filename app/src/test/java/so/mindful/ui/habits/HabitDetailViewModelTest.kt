package so.mindful.ui.habits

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
import so.mindful.prayer.Prayer
import so.mindful.testing.TestEnv
import so.mindful.testing.await

@RunWith(AndroidJUnit4::class)
class HabitDetailViewModelTest {
    private val env = TestEnv()
    private val today = LocalDate.of(2026, 10, 13)
    private val id = runBlocking {
        env.planner.saveActivity(Activity(0, "Morning Dhikr", Category.SPIRITUAL, Anchor.AfterPrayer(Prayer.FAJR), 15, RecurrenceRule.Daily, LocalDate.of(2026, 1, 1), null, 0, env.now))
    }
    private val vm = env.vm { HabitDetailViewModel(env.planner, env.dayState, env.clock, env.notes) }

    @After fun tearDown() = env.close()

    @Test fun buildsYearHeatmapStrengthAndWeekdays() = runBlocking {
        for (back in 1L..10L) env.planner.setStatus(id, today.minusDays(back), OccurrenceStatus.DONE, env.now)
        vm.load(id)
        val ui = vm.ui.await { it != null && it.summary.streak == 10 }!!
        assertThat(ui.activity.title).isEqualTo("Morning Dhikr")
        assertThat(ui.summary.best).isEqualTo(10)
        // Heatmap starts on a Monday and ends today.
        assertThat(ui.year.first().date.dayOfWeek.value).isEqualTo(1)
        assertThat(ui.year.last().date).isEqualTo(today)
        assertThat(ui.strength).hasSize(90)
        assertThat(ui.strength.last().second).isGreaterThan(0.3)
        assertThat(ui.weekdays.keys).containsExactly(1, 2, 3, 4, 5, 6, 7).inOrder()
    }

    @Test fun tappingAHeatmapDayTogglesIt() = runBlocking {
        vm.load(id)
        vm.ui.await { it != null }
        vm.toggle(today.minusDays(3))
        assertThat(vm.ui.await { it != null && today.minusDays(3) in it.doneDates }).isNotNull()
    }

    @Test fun daysBeforeTheHabitStartedOrInTheFutureCannotBeTicked() = runBlocking {
        vm.load(id)
        vm.ui.await { it != null }
        vm.toggle(LocalDate.of(2025, 12, 31)) // habit starts 2026-01-01
        vm.toggle(today.plusDays(1))
        vm.toggle(today) // allowed, proves the calls were processed
        vm.ui.await { it != null && today in it.doneDates }
        assertThat(vm.ui.value!!.doneDates).containsExactly(today)
        Unit
    }

    @Test fun aDeletedHabitIsReportedMissing() = runBlocking {
        vm.load(id)
        vm.ui.await { it != null }
        env.planner.deleteActivity(id)
        assertThat(vm.missing.await { it }).isTrue()
    }

    @Test fun detailShowsTheWholeSeriesAfterAScheduleChange() = runBlocking {
        for (back in 1L..5L) env.planner.setStatus(id, today.minusDays(back), OccurrenceStatus.DONE, env.now)
        val original = env.planner.getActivity(id)!!
        val newId = env.planner.splitActivity(original, today, original.copy(rule = RecurrenceRule.Weekdays))
        vm.load(newId)
        val ui = vm.ui.await { it != null && it.summary.streak == 5 }!!
        assertThat(ui.doneDates).hasSize(5)
    }

    @Test fun stoppingAndRestartingFromTheHabitPage() = runBlocking {
        vm.load(id)
        vm.ui.await { it != null }
        vm.stop()
        assertThat(vm.ui.await { it != null && it.stopped }!!.stopped).isTrue()
        vm.restart()
        val ui = vm.ui.await { it != null && !it.stopped }!!
        assertThat(ui.activity.startDate).isEqualTo(today) // a new part of the same habit
    }

    @Test fun heatmapColumnsStartOnTheChosenFirstDayOfWeek() = runBlocking {
        env.settings.update { it.copy(weekStart = so.mindful.data.settings.WeekStart.SUNDAY) }
        vm.load(id)
        val ui = vm.ui.await { it != null && it.year.first().date.dayOfWeek == java.time.DayOfWeek.SUNDAY }!!
        assertThat(ui.year.last().date).isEqualTo(today)
        assertThat(ui.weekStart).isEqualTo(java.time.DayOfWeek.SUNDAY)
    }

    @Test fun stoppingAfterDoingItTodaySaysItEndsTonightAndCanBeUndone() = runBlocking {
        env.planner.setStatus(id, today, OccurrenceStatus.DONE, env.now)
        vm.load(id)
        vm.ui.await { it != null }
        vm.stop()
        val ending = vm.ui.await { it != null && it.endsOn == today }!!
        assertThat(ending.stopped).isFalse() // still on today's list, so it shows "Stops after today"
        vm.keepGoing()
        assertThat(vm.ui.await { it != null && it.endsOn == null }!!.stopped).isFalse()
    }

    @Test fun notesAndAStreakGoalFromTheHabitPage() = runBlocking {
        vm.load(id)
        vm.ui.await { it != null }
        vm.saveNote(today.minusDays(1), "Felt calm")
        assertThat(vm.notes.await { it.isNotEmpty() }.single().text).isEqualTo("Felt calm")
        vm.setGoal(21)
        assertThat(vm.ui.await { it != null && it.activity.streakGoal == 21 }!!.activity.streakGoal).isEqualTo(21)
        vm.setGoal(null)
        assertThat(vm.ui.await { it != null && it.activity.streakGoal == null }!!.activity.streakGoal).isNull()
    }
}
