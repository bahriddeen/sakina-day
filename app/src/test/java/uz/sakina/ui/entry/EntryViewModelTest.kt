package uz.sakina.ui.entry

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.planner.Activity
import uz.sakina.planner.Anchor
import uz.sakina.planner.Category
import uz.sakina.planner.CategoryClassifier
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.Prayer
import uz.sakina.testing.TestEnv
import uz.sakina.testing.await

@RunWith(AndroidJUnit4::class)
class EntryViewModelTest {
    private val env = TestEnv()
    private val today = LocalDate.of(2026, 10, 13)
    private val undo = uz.sakina.ui.state.UndoBus()
    private val vm = env.vm { EntryViewModel(env.planner, env.dayState, CategoryClassifier.load(), env.clock, undo) }

    @After fun tearDown() = env.close()

    private fun existing(rule: RecurrenceRule = RecurrenceRule.Weekly(setOf(2, 4)), start: LocalDate = LocalDate.of(2026, 10, 1)) = runBlocking {
        env.planner.saveActivity(Activity(0, "Gym", Category.PHYSICAL, Anchor.AfterPrayer(Prayer.ISHA), 90, rule, start, null, 0, env.now))
    }

    @Test fun saveNeedsATitleAndCreatesTheActivity() = runBlocking {
        vm.load(activityId = 0, date = null, prefillText = null)
        assertThat(vm.state.await { it.loaded }.canSave).isFalse()
        vm.update { it.copy(title = "Read", repeat = RepeatKind.DAILY, anchor = AnchorKind.PRAYER, prayer = Prayer.FAJR, duration = "20") }
        assertThat(vm.state.value.canSave).isTrue()
        assertThat(vm.save(EditScope.ALL_FUTURE)).isTrue()
        val a = env.planner.observeActivities().first().single()
        assertThat(a.rule).isEqualTo(RecurrenceRule.Daily)
        assertThat(a.anchor).isEqualTo(Anchor.AfterPrayer(Prayer.FAJR))
        assertThat(a.durationMin).isEqualTo(20)
        assertThat(a.startDate).isEqualTo(today)
        assertThat(a.category).isEqualTo(Category.EDUCATIONAL)
    }

    @Test fun prefillComesFromQuickAddText() {
        vm.load(activityId = 0, date = null, prefillText = "Gym every Tue Thu after Isha 90 min")
        val s = vm.state.await { it.loaded }
        assertThat(s.title).isEqualTo("Gym")
        assertThat(s.repeat).isEqualTo(RepeatKind.WEEKLY)
        assertThat(s.weeklyDays).containsExactly(2, 4)
        assertThat(s.prayer).isEqualTo(Prayer.ISHA)
        assertThat(s.duration).isEqualTo("90")
    }

    @Test fun previewShowsNextOccurrenceAndMonthCount() {
        vm.load(activityId = 0, date = null, prefillText = "Gym every Tue Thu")
        val s = vm.state.await { it.loaded }
        assertThat(s.preview!!.next).isEqualTo(today)
        assertThat(s.preview!!.thisMonth).isEqualTo(6) // Oct 13, 15, 20, 22, 27, 29
    }

    @Test fun thisDayOnlyCreatesAOneOffAndSkipsTheOriginal() = runBlocking {
        val id = existing()
        vm.load(activityId = id, date = today.toString(), prefillText = null)
        vm.state.await { it.loaded }
        vm.update { it.copy(duration = "45") }
        assertThat(vm.save(EditScope.THIS_DAY)).isTrue()
        val all = env.planner.observeActivities().first()
        assertThat(all.single { it.id == id }.durationMin).isEqualTo(90)
        val oneOff = all.single { it.id != id }
        assertThat(oneOff.rule).isEqualTo(RecurrenceRule.Once(today))
        assertThat(oneOff.durationMin).isEqualTo(45)
        assertThat(env.planner.observeOverrides(today, today).first().single().status).isEqualTo(OccurrenceStatus.SKIPPED)
    }

    @Test fun allFutureScheduleChangeEndsTheOriginalAndMovesLaterMarks() = runBlocking {
        val id = existing()
        env.planner.setStatus(id, today.minusDays(5), OccurrenceStatus.DONE, env.now)
        env.planner.setStatus(id, today, OccurrenceStatus.DONE, env.now)
        vm.load(activityId = id, date = today.toString(), prefillText = null)
        vm.state.await { it.loaded }
        vm.update { it.copy(weeklyDays = setOf(2, 4, 6)) }
        vm.save(EditScope.ALL_FUTURE)
        val all = env.planner.observeActivities().first()
        assertThat(all.single { it.id == id }.endDate).isEqualTo(today.minusDays(1))
        val copy = all.single { it.id != id }
        assertThat(copy.startDate).isEqualTo(today)
        assertThat(copy.rule).isEqualTo(RecurrenceRule.Weekly(setOf(2, 4, 6)))
        val done = env.planner.observeAllDone().first().associate { it.date to it.activityId }
        assertThat(done[today.minusDays(5)]).isEqualTo(id)
        assertThat(done[today]).isEqualTo(copy.id)
    }

    @Test fun allFutureNonScheduleEditUpdatesInPlaceAndKeepsHistory() = runBlocking {
        val id = existing()
        env.planner.setStatus(id, today.minusDays(5), OccurrenceStatus.DONE, env.now)
        vm.load(activityId = id, date = today.toString(), prefillText = null)
        vm.state.await { it.loaded }
        vm.update { it.copy(title = "Gym session", duration = "60", category = Category.SOCIAL) }
        vm.save(EditScope.ALL_FUTURE)
        val a = env.planner.observeActivities().first().single()
        assertThat(a.id).isEqualTo(id)
        assertThat(a.startDate).isEqualTo(LocalDate.of(2026, 10, 1))
        assertThat(a.title).isEqualTo("Gym session")
        assertThat(a.durationMin).isEqualTo(60)
        assertThat(env.planner.observeAllDone().first().single().activityId).isEqualTo(id)
    }

    @Test fun allFutureUpdatesInPlaceWhenItStartsOnThatDay() = runBlocking {
        val id = existing(start = today)
        vm.load(activityId = id, date = today.toString(), prefillText = null)
        vm.state.await { it.loaded }
        vm.update { it.copy(title = "Gym session") }
        vm.save(EditScope.ALL_FUTURE)
        assertThat(env.planner.observeActivities().first().single().title).isEqualTo("Gym session")
    }

    @Test fun deleteRemovesIt() = runBlocking {
        val id = existing()
        vm.load(activityId = id, date = today.toString(), prefillText = null)
        vm.state.await { it.loaded }
        vm.delete()
        assertThat(env.planner.observeActivities().first()).isEmpty()
        assertThat(undo.pending.value!!.activity.id).isEqualTo(id)
    }

    @Test fun editingAMonthlyTaskKeepsItsWeekdayAndDayOfMonth() = runBlocking {
        val firstMonday = existing(rule = RecurrenceRule.MonthlyFirstWeekday(1), start = today)
        vm.load(activityId = firstMonday, date = today.toString(), prefillText = null)
        vm.state.await { it.loaded && it.editing != null }
        vm.update { it.copy(title = "Family visit") }
        vm.save(EditScope.ALL_FUTURE)
        assertThat(env.planner.getActivity(firstMonday)!!.rule).isEqualTo(RecurrenceRule.MonthlyFirstWeekday(1))

        val onThe1st = existing(rule = RecurrenceRule.MonthlyDate(1), start = today)
        vm.load(activityId = onThe1st, date = today.toString(), prefillText = null)
        vm.state.await { it.loaded && it.editing?.id == onThe1st }
        vm.update { it.copy(title = "Pay rent") }
        vm.save(EditScope.ALL_FUTURE)
        assertThat(env.planner.getActivity(onThe1st)!!.rule).isEqualTo(RecurrenceRule.MonthlyDate(1))
    }

    /** A habit given a look on its page, then a later part of the same habit (as after a schedule change). */
    private fun styledHabit(kind: uz.sakina.planner.HabitKind = uz.sakina.planner.HabitKind.BUILD) = runBlocking {
        val first = existing()
        env.planner.updateHabitLook(first) {
            it.copy(kind = kind, iconKey = "material:dumbbell", colorKey = "teal", description = "Leg day", streakGoal = 40)
        }
        env.planner.reorderHabits(listOf(first))
        env.planner.restartHabit(first.also { env.planner.stopHabit(it, LocalDate.of(2026, 10, 5)) }, LocalDate.of(2026, 10, 6))
    }

    private fun assertKeepsLook(a: Activity, seriesId: Long, kind: uz.sakina.planner.HabitKind) {
        assertThat(a.seriesId).isEqualTo(seriesId)
        assertThat(a.kind).isEqualTo(kind)
        assertThat(a.iconKey).isEqualTo("material:dumbbell")
        assertThat(a.colorKey).isEqualTo("teal")
        assertThat(a.description).isEqualTo("Leg day")
        assertThat(a.streakGoal).isEqualTo(40)
        assertThat(a.habitOrder).isEqualTo(0)
    }

    @Test fun editingAHabitInPlaceKeepsItsLookKindAndSeries() = runBlocking {
        val part = styledHabit(uz.sakina.planner.HabitKind.QUIT)
        val series = env.planner.getActivity(part)!!.seriesId!!
        vm.load(activityId = part, date = today.toString(), prefillText = null)
        vm.state.await { it.loaded && it.editing != null }
        vm.update { it.copy(duration = "45") }
        vm.save(EditScope.ALL_FUTURE)
        val a = env.planner.getActivity(part)!!
        assertThat(a.durationMin).isEqualTo(45)
        assertKeepsLook(a, series, uz.sakina.planner.HabitKind.QUIT)
    }

    @Test fun aScheduleChangeFromThisDayOnKeepsTheHabitsLook() = runBlocking {
        val part = styledHabit()
        val series = env.planner.getActivity(part)!!.seriesId!!
        vm.load(activityId = part, date = today.toString(), prefillText = null)
        vm.state.await { it.loaded && it.editing != null }
        vm.update { it.copy(weeklyDays = setOf(2, 4, 6)) }
        vm.save(EditScope.ALL_FUTURE)
        val newest = env.planner.observeActivities().first().maxBy { it.id }
        assertThat(newest.id).isNotEqualTo(part)
        assertThat(newest.rule).isEqualTo(RecurrenceRule.Weekly(setOf(2, 4, 6)))
        assertKeepsLook(newest, series, uz.sakina.planner.HabitKind.BUILD)
    }

    @Test fun aRepeatingActivityCanBeStoppedKeepingItsHistory() = runBlocking {
        val id = existing()
        env.planner.setStatus(id, today.minusDays(5), uz.sakina.planner.OccurrenceStatus.DONE, env.now)
        vm.load(activityId = id, date = today.toString(), prefillText = null)
        assertThat(vm.state.await { it.loaded }.canStop).isTrue()
        vm.stop()
        assertThat(env.planner.getActivity(id)!!.endDate).isEqualTo(today.minusDays(1))
        assertThat(env.planner.observeAllDone().first()).hasSize(1)
    }
}
