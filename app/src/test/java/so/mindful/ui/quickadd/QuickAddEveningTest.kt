package so.mindful.ui.quickadd

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import so.mindful.planner.CategoryClassifier
import so.mindful.planner.RecurrenceRule
import so.mindful.testing.TestEnv
import so.mindful.testing.await

/** Monday 2026-10-12 at 20:00 is after Maghrib, so the Islamic day key is already Tuesday the 13th. */
@RunWith(AndroidJUnit4::class)
class QuickAddEveningTest {
    private val env = TestEnv(now = "2026-10-12T20:00")
    private val vm = QuickAddViewModel(env.planner, env.dayState, CategoryClassifier.load(), env.clock)
    private val tue = LocalDate.of(2026, 10, 13)

    @After fun tearDown() = env.close()

    private fun ruleFor(text: String): RecurrenceRule? {
        vm.open(prayer = null, date = null)
        vm.onTextChange(text)
        return vm.state.await { it.draft != null && it.text == text }.draft!!.rule
    }

    @Test fun tomorrowMorningIsTheNextCivilMorning() {
        assertThat(ruleFor("Gym tomorrow at 8:00")).isEqualTo(RecurrenceRule.Once(tue))
        assertThat(ruleFor("Read tomorrow after fajr")).isEqualTo(RecurrenceRule.Once(tue))
    }

    @Test fun tomorrowEveningPrayerBelongsToTheFollowingIslamicDay() {
        assertThat(ruleFor("Read tomorrow after isha")).isEqualTo(RecurrenceRule.Once(tue.plusDays(1)))
        assertThat(ruleFor("Call tomorrow at 21:00")).isEqualTo(RecurrenceRule.Once(tue.plusDays(1)))
    }

    @Test fun noDateStaysOnTheCurrentIslamicDay() {
        assertThat(ruleFor("Quran after isha")).isEqualTo(RecurrenceRule.Once(tue))
    }
}
