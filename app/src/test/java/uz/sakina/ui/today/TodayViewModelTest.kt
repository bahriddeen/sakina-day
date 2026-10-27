package uz.sakina.ui.today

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
import uz.sakina.planner.OccurrenceStatus
import uz.sakina.planner.RecurrenceRule
import uz.sakina.prayer.Prayer
import uz.sakina.sound.UiSound
import uz.sakina.testing.TestEnv
import uz.sakina.testing.await

@RunWith(AndroidJUnit4::class)
class TodayViewModelTest {
    private val env = TestEnv()
    private val day = LocalDate.of(2026, 10, 13)
    private fun activity(title: String, sort: Int = 0) = Activity(
        0, title, Category.SPIRITUAL, Anchor.AfterPrayer(Prayer.ISHA), 30, RecurrenceRule.Daily,
        LocalDate.of(2026, 10, 1), null, sort, env.now,
    )
    private val ids = runBlocking { listOf(env.planner.saveActivity(activity("Night Dhikr", 0)), env.planner.saveActivity(activity("Gym", 1))) }
    private val undo = uz.sakina.ui.state.UndoBus()
    private var phoneZone = java.time.ZoneId.of("Asia/Tashkent")
    private val chimes = java.util.concurrent.atomic.AtomicInteger()
    private val played = java.util.concurrent.CopyOnWriteArrayList<UiSound>()
    private val vm = env.vm {
        TodayViewModel(env.planner, env.dayState, env.clock, undo, uz.sakina.ui.settings.ZoneSource { phoneZone }) {
            played += it
            if (it == UiSound.DONE) chimes.incrementAndGet()
        }
    }

    @After fun tearDown() = env.close()

    private fun isha() = vm.ui.await { it != null }!!.plan.blocks.single { it.prayer == Prayer.ISHA }

    @Test fun buildsTodaysPlanWithTheCurrentPeriod() {
        val ui = vm.ui.await { it != null }!!
        assertThat(ui.day).isEqualTo(day)
        assertThat(ui.isToday).isTrue()
        assertThat(ui.state.currentPeriod).isEqualTo(Prayer.ISHA)
        assertThat(isha().tasks.map { it.activity.title }).containsExactly("Night Dhikr", "Gym").inOrder()
    }

    @Test fun togglingAPrayerWritesThePrayerLog() {
        vm.togglePrayer(Prayer.ISHA)
        assertThat(vm.ui.await { it?.prayed?.contains(Prayer.ISHA) == true }).isNotNull()
        vm.togglePrayer(Prayer.ISHA)
        assertThat(vm.ui.await { it != null && Prayer.ISHA !in it.prayed }).isNotNull()
    }

    @Test fun doneAndSkipAreWrittenForTheShownDay() {
        val gym = isha().tasks.single { it.activity.title == "Gym" }
        vm.setDone(gym, true)
        vm.ui.await { ui -> ui != null && ui.plan.blocks.single { it.prayer == Prayer.ISHA }.tasks.single { it.activity.id == gym.activity.id }.isDone }
        vm.skip(gym)
        vm.ui.await { ui -> ui != null && ui.plan.blocks.single { it.prayer == Prayer.ISHA }.tasks.none { it.activity.id == gym.activity.id } }
        vm.setStatus(gym, null)
        vm.ui.await { ui -> ui != null && ui.plan.blocks.single { it.prayer == Prayer.ISHA }.tasks.any { it.activity.id == gym.activity.id && it.status == null } }
    }

    @Test fun markingDoneOrPrayedPlaysTheDoneSound() {
        val gym = isha().tasks.single { it.activity.title == "Gym" }
        vm.setDone(gym, true)
        vm.setDone(gym, false)
        assertThat(chimes.get()).isEqualTo(1)
        vm.togglePrayer(Prayer.ISHA)
        vm.ui.await { it?.prayed?.contains(Prayer.ISHA) == true }
        vm.togglePrayer(Prayer.ISHA)
        vm.ui.await { it != null && Prayer.ISHA !in it.prayed }
        assertThat(chimes.get()).isEqualTo(2)
    }

    @Test fun aSuggestionIsAddedAsAOneTimeTaskOnTheShownDay() {
        vm.selectDate(day.plusDays(1))
        vm.ui.await { it != null && it.day == day.plusDays(1) }
        vm.addSuggestion(TodaySuggestion.PLAN_TOMORROW, "Plan tomorrow")
        val task = vm.ui.await { it != null && it.plan.blocks.any { b -> b.tasks.any { t -> t.activity.title == "Plan tomorrow" } } }!!
            .plan.blocks.single { it.prayer == Prayer.ISHA }.tasks.single { it.activity.title == "Plan tomorrow" }.activity
        assertThat(task.rule).isEqualTo(uz.sakina.planner.RecurrenceRule.Once(day.plusDays(1)))
        assertThat(task.durationMin to task.category).isEqualTo(5 to uz.sakina.planner.Category.FINANCIAL)
        // Only that day.
        vm.selectDate(day.plusDays(2))
        vm.ui.await { it != null && it.day == day.plusDays(2) && it.plan.blocks.none { b -> b.tasks.any { t -> t.activity.title == "Plan tomorrow" } } }
    }

    @Test fun deleteCanBeUndone() {
        vm.delete(ids[0])
        vm.ui.await { it != null && it.plan.blocks.flatMap { b -> b.tasks }.size == 1 }
        assertThat(played).isEmpty() // only marking done makes a sound
        vm.undoDelete()
        vm.ui.await { it != null && it.plan.blocks.flatMap { b -> b.tasks }.size == 2 }
    }

    @Test fun otherDaysAreNotToday() {
        vm.selectDate(day.minusDays(2))
        val ui = vm.ui.await { it?.day == day.minusDays(2) }!!
        assertThat(ui.isToday).isFalse()
        assertThat(ui.plan.blocks.single { it.prayer == Prayer.ISHA }.tasks).hasSize(2)
        assertThat(OccurrenceStatus.DONE).isNotNull()
    }

    @Test fun undoImmediatelyAfterDeleteStillRestores() {
        vm.ui.await { it != null && it.plan.blocks.flatMap { b -> b.tasks }.size == 2 }
        vm.delete(ids[0])
        val job = vm.undoDelete() // tapped before the delete has finished writing
        runBlocking { job.join() }
        assertThat(runBlocking { env.planner.getActivity(ids[0]) }).isNotNull()
    }

    @Test fun deleteFromElsewhereOffersUndoHere() {
        runBlocking { undo.post(env.planner.deleteWithSnapshot(ids[1])!!) }
        assertThat(vm.pendingUndo.await { it != null }!!.activity.title).isEqualTo("Gym")
        vm.undoDelete()
        vm.ui.await { it != null && it.plan.blocks.flatMap { b -> b.tasks }.size == 2 }
        assertThat(vm.pendingUndo.value).isNull()
    }

    @Test fun aSamarkandCityOnAnUzbekPhoneShowsNoTimezoneNotice() {
        runBlocking { env.settings.update { it.copy(city = "Buxoro", timezone = "Asia/Samarkand") } }
        assertThat(vm.ui.await { it?.state?.settings?.timezone == "Asia/Samarkand" }!!.phoneZoneDiffers).isNull()
    }

    @Test fun travellingShowsATimezoneNotice() {
        assertThat(vm.ui.await { it != null }!!.phoneZoneDiffers).isNull()
        phoneZone = java.time.ZoneId.of("Europe/London")
        vm.selectDate(day.plusDays(1)) // any new emission re-reads the phone zone
        assertThat(vm.ui.await { it?.phoneZoneDiffers != null }!!.phoneZoneDiffers).isEqualTo("Europe/London")
    }
}
