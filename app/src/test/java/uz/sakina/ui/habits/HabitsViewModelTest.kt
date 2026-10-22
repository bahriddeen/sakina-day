package uz.sakina.ui.habits

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.Prayer
import uz.sakina.testing.TestEnv
import uz.sakina.testing.await

@RunWith(AndroidJUnit4::class)
class HabitsViewModelTest {
    private val env = TestEnv()
    private val today = LocalDate.of(2026, 10, 13)
    private fun act(title: String, rule: RecurrenceRule) =
        Activity(0, title, Category.SPIRITUAL, Anchor.AfterPrayer(Prayer.FAJR), 15, rule, LocalDate.of(2026, 9, 1), null, 0, env.now)
    private val dhikr = runBlocking { env.planner.saveActivity(act("Morning Dhikr", RecurrenceRule.Daily)) }
    private val once = runBlocking { env.planner.saveActivity(act("Dentist", RecurrenceRule.Once(today))) }
    private val chimes = kotlinx.coroutines.flow.MutableStateFlow(0)
    private val vm = env.vm { HabitsViewModel(env.planner, env.dayState, env.clock) { chimes.update { it + 1 } } }

    @After fun tearDown() = env.close()

    @Test fun onlyRepeatingActivitiesAreHabits() {
        val ui = vm.ui.await { it != null }!!
        assertThat(ui.habits.map { it.activity.title }).containsExactly("Morning Dhikr")
        assertThat(ui.habits.single().cells).hasSize(60)
    }

    @Test fun tappingACellTogglesDone() = runBlocking {
        vm.toggle(dhikr, today.minusDays(1))
        vm.ui.await { it != null && it.habits.single().streak == 1 }
        vm.toggle(dhikr, today.minusDays(1))
        vm.ui.await { it != null && it.habits.single().streak == 0 }
        env.planner.setStatus(once, today, OccurrenceStatus.DONE, env.now)
        assertThat(vm.ui.await { it != null }!!.habits).hasSize(1)
    }

    @Test fun tickingADayPlaysTheDoneSoundAndClearingItDoesNot() = runBlocking {
        val tueOnly = env.planner.saveActivity(act("Class", RecurrenceRule.Weekly(setOf(2))))
        vm.ui.await { it != null && it.habits.size == 2 }
        vm.toggle(dhikr, today)
        chimes.await { it == 1 }
        // toggle() reads the screen's state to choose between ticking and clearing, so let the tick show up first.
        vm.ui.await { it != null && today in it.doneDates[dhikr].orEmpty() }
        vm.toggle(dhikr, today)
        vm.toggle(tueOnly, today.minusDays(1)) // Monday: not scheduled, nothing is ticked
        vm.ui.await { it != null && it.todayProgress.done == 0 }
        assertThat(chimes.value).isEqualTo(1)
    }

    @Test fun todayRingAndWeekRings() = runBlocking {
        env.planner.setStatus(dhikr, today, OccurrenceStatus.DONE, env.now)
        val ui = vm.ui.await { it != null && it.todayProgress.done == 1 }!!
        assertThat(ui.todayProgress).isEqualTo(uz.sakina.planner.TodayProgress(done = 1, scheduled = 1))
        assertThat(ui.week.getValue(dhikr).done).isEqualTo(1)
        assertThat(ui.best?.activity?.title).isEqualTo("Morning Dhikr")
    }

    @Test fun notScheduledDaysCannotBeTicked() = runBlocking {
        val tueOnly = env.planner.saveActivity(act("Class", RecurrenceRule.Weekly(setOf(2))))
        vm.ui.await { it != null && it.habits.size == 2 }
        vm.toggle(tueOnly, today.minusDays(1)) // Monday: not scheduled
        vm.toggle(tueOnly, today) // Tuesday: allowed
        val ui = vm.ui.await { it != null && today in it.doneDates[tueOnly].orEmpty() }!!
        assertThat(ui.doneDates.getValue(tueOnly)).containsExactly(today)
        Unit
    }

    @Test fun aSkippedDayDoesNotBreakTheStreakOrCountToday() = runBlocking {
        env.planner.setStatus(dhikr, today.minusDays(2), OccurrenceStatus.DONE, env.now)
        env.planner.setStatus(dhikr, today.minusDays(1), OccurrenceStatus.SKIPPED, env.now)
        env.planner.setStatus(dhikr, today, OccurrenceStatus.SKIPPED, env.now)
        // Wait for all three writes: today is a rest day, and the skip yesterday didn't break the streak.
        val ui = vm.ui.await { it != null && it.todayProgress.scheduled == 0 }!!
        assertThat(ui.habits.single().streak).isEqualTo(1)
    }

    @Test fun changingAHabitsScheduleKeepsItsHistoryAsOneHabit() = runBlocking {
        for (back in 1L..5L) env.planner.setStatus(dhikr, today.minusDays(back), OccurrenceStatus.DONE, env.now)
        val original = env.planner.getActivity(dhikr)!!
        val newId = env.planner.splitActivity(original, today, original.copy(rule = RecurrenceRule.Weekdays))
        val ui = vm.ui.await { it != null && it.habits.any { h -> h.activity.id == newId } }!!
        assertThat(ui.habits.map { it.activity.title }).containsExactly("Morning Dhikr")
        assertThat(ui.habits.single().streak).isEqualTo(5)
    }

    @Test fun stoppedHabitsLeaveTheListButStayUnderStopped() = runBlocking {
        env.planner.setStatus(dhikr, today.minusDays(1), OccurrenceStatus.DONE, env.now)
        vm.ui.await { it != null && it.habits.size == 1 }
        env.planner.stopHabit(dhikr, today)
        val ui = vm.ui.await { it != null && it.habits.isEmpty() }!!
        assertThat(ui.stopped.map { it.activity.id }).containsExactly(dhikr)
        assertThat(ui.stopped.single().best).isEqualTo(1)
        assertThat(ui.todayProgress.scheduled).isEqualTo(0)
    }

    @Test fun reorderingSavesTheOrder() = runBlocking {
        val walk = env.planner.saveActivity(act("Walk", RecurrenceRule.Daily))
        vm.ui.await { it != null && it.habits.size == 2 }
        vm.reorder(listOf(walk, dhikr))
        val ui = vm.ui.await { it != null && it.habits.first().activity.id == walk }!!
        assertThat(ui.habits.map { it.activity.title }).containsExactly("Walk", "Morning Dhikr").inOrder()
    }

    @Test fun weekRingsFollowTheChosenWeek() = runBlocking {
        env.planner.setStatus(dhikr, LocalDate.of(2026, 10, 11), OccurrenceStatus.DONE, env.now) // the Sunday before
        vm.ui.await { it != null && it.week.isNotEmpty() }
        assertThat(vm.ui.value!!.week.getValue(dhikr).done).isEqualTo(0) // Monday weeks: Mon 12–Sun 18
        env.settings.update { it.copy(weekStart = uz.sakina.data.settings.WeekStart.SUNDAY) }
        val ui = vm.ui.await { it != null && it.week[dhikr]?.done == 1 }!! // Sunday weeks: Sun 11–Sat 17
        assertThat(ui.weekStart).isEqualTo(java.time.DayOfWeek.SUNDAY)
    }

    @Test fun quitHabitsCountCleanDaysAndATapMarksASlip() = runBlocking {
        val sugar = env.planner.saveActivity(act("No sugar", RecurrenceRule.Daily).copy(kind = uz.sakina.planner.HabitKind.QUIT, startDate = today.minusDays(9)))
        vm.ui.await { it != null && it.habits.any { h -> h.activity.id == sugar } }
        vm.toggle(sugar, today.minusDays(3)) // slipped three days ago
        val ui = vm.ui.await { it != null && today.minusDays(3) in it.slips[sugar].orEmpty() }!!
        val h = ui.habits.single { it.activity.id == sugar }
        assertThat(h.streak).isEqualTo(3) // two clean days since, plus today
        assertThat(h.best).isEqualTo(6) // the clean run before the slip
        assertThat(env.planner.statusOf(sugar, today.minusDays(3))).isEqualTo(OccurrenceStatus.SLIPPED)
        // A quit habit is not something to "do" today.
        assertThat(ui.todayProgress.scheduled).isEqualTo(1) // only Morning Dhikr
        vm.toggle(sugar, today.minusDays(3))
        assertThat(vm.ui.await { it != null && it.slips[sugar].isNullOrEmpty() }!!.habits.single { it.activity.id == sugar }.streak).isEqualTo(10)
    }
}
