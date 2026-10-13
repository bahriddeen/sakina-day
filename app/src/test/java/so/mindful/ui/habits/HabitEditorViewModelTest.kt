package so.mindful.ui.habits

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.planner.Anchor
import so.mindful.planner.Category
import so.mindful.planner.HabitKind
import so.mindful.planner.RecurrenceRule
import so.mindful.prayer.Prayer
import so.mindful.testing.TestEnv
import so.mindful.testing.await

@RunWith(AndroidJUnit4::class)
class HabitEditorViewModelTest {
    private val env = TestEnv()
    private val today = LocalDate.of(2026, 10, 13)
    private val vm = env.vm { HabitEditorViewModel(env.planner, env.dayState, env.clock) }

    @After fun tearDown() = env.close()

    @Test fun aNewBuildHabitIsSavedWithItsLookAndSchedule() = runBlocking {
        vm.load(0)
        vm.draft.await { it != null }
        vm.update {
            it.copy(
                title = "Morning run", description = "5 km", iconKey = "material:run", colorKey = "orange",
                days = setOf(1, 3, 5), prayer = Prayer.FAJR, durationMin = 30, category = Category.PHYSICAL, streakGoal = 21,
            )
        }
        assertThat(vm.save()).isTrue()
        val a = env.planner.observeActivities().first().single()
        assertThat(a.title).isEqualTo("Morning run")
        assertThat(a.rule).isEqualTo(RecurrenceRule.Weekly(setOf(1, 3, 5)))
        assertThat(a.anchor).isEqualTo(Anchor.AfterPrayer(Prayer.FAJR))
        assertThat(listOf(a.iconKey, a.colorKey, a.description, a.streakGoal, a.kind)).containsExactly("material:run", "orange", "5 km", 21, HabitKind.BUILD).inOrder()
        assertThat(a.startDate).isEqualTo(today)
    }

    @Test fun aQuitHabitIsDailyAndNeedsNoTime() = runBlocking {
        vm.load(0)
        vm.draft.await { it != null }
        vm.update { it.copy(title = "No sugar", kind = HabitKind.QUIT) }
        assertThat(vm.save()).isTrue()
        val a = env.planner.observeActivities().first().single()
        assertThat(a.kind).isEqualTo(HabitKind.QUIT)
        assertThat(a.rule).isEqualTo(RecurrenceRule.Daily)
    }

    @Test fun aBlankNameIsNotSaved() = runBlocking {
        vm.load(0)
        vm.draft.await { it != null }
        vm.update { it.copy(title = "  ") }
        assertThat(vm.save()).isFalse()
        assertThat(env.planner.observeActivities().first()).isEmpty()
    }

    @Test fun editingChangesTheLookButNotTheKind() = runBlocking {
        vm.load(0)
        vm.draft.await { it != null }
        vm.update { it.copy(title = "Read") }
        vm.save()
        val id = env.planner.observeActivities().first().single().id
        val edit = env.vm { HabitEditorViewModel(env.planner, env.dayState, env.clock) }
        edit.load(id)
        val d = edit.draft.await { it != null && it.editingId == id }!!
        assertThat(d.title).isEqualTo("Read")
        edit.update { it.copy(title = "Read Quran", colorKey = "teal", kind = HabitKind.QUIT) }
        assertThat(edit.save()).isTrue()
        val a = env.planner.getActivity(id)!!
        assertThat(a.title).isEqualTo("Read Quran")
        assertThat(a.colorKey).isEqualTo("teal")
        assertThat(a.kind).isEqualTo(HabitKind.BUILD) // chosen at creation
    }
}
