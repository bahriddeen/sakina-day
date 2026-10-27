package uz.sakina.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.planner.IntervalUnit
import uz.sakina.planner.RecurrenceRule
import uz.sakina.R

/** Counts that can be 1 read right: "every day", not "every 1 days". */
@RunWith(AndroidJUnit4::class)
class PluralWordingTest {
    @get:Rule val compose = createComposeRule()

    private fun repeat(vararg rules: RecurrenceRule): List<String?> {
        var texts: List<String?> = emptyList()
        compose.setContent { texts = rules.map { repeatText(it) } }
        compose.waitForIdle()
        return texts
    }

    private val res get() = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>().resources

    @Test fun everyNDaysOrWeeks() {
        // The editor's Custom stepper and Quick Add ("every 1 week") both allow 1.
        val texts = repeat(RecurrenceRule.EveryN(1, IntervalUnit.DAYS), RecurrenceRule.EveryN(1, IntervalUnit.WEEKS), RecurrenceRule.EveryN(3, IntervalUnit.DAYS))
        assertThat(texts).containsExactly("every day", "every week", "every 3 days").inOrder()
    }

    @Test fun pagesAndPomodoros() {
        assertThat(res.getQuantityString(R.plurals.book_avg_pages, 1, 1)).isEqualTo("1 page a day")
        assertThat(res.getQuantityString(R.plurals.book_avg_pages, 12, 12)).isEqualTo("12 pages a day")
        // A daily goal of 1 is allowed (Pomodoro settings go from 1 to 24).
        assertThat(res.getQuantityString(R.plurals.focus_notif_goal_reached, 1, 1)).isEqualTo("Daily goal reached: 1 pomodoro")
        assertThat(res.getQuantityString(R.plurals.focus_today_line, 1, 0, 1, "0 min")).isEqualTo("0 of 1 pomodoro · 0 min of focus")
        assertThat(res.getQuantityString(R.plurals.focus_today_line, 8, 3, 8, "1h 15m")).isEqualTo("3 of 8 pomodoros · 1h 15m of focus")
    }

    @org.robolectric.annotation.Config(qualifiers = "ru")
    @Test fun russianFormsFollowTheNumber() {
        assertThat(res.getQuantityString(R.plurals.repeat_every_n_days, 1, 1)).isEqualTo("каждый 1 день")
        assertThat(res.getQuantityString(R.plurals.repeat_every_n_days, 21, 21)).isEqualTo("каждый 21 день")
        assertThat(res.getQuantityString(R.plurals.repeat_every_n_days, 3, 3)).isEqualTo("каждые 3 дня")
        assertThat(res.getQuantityString(R.plurals.repeat_every_n_weeks, 5, 5)).isEqualTo("каждые 5 недель")
        assertThat(res.getQuantityString(R.plurals.focus_notif_goal_reached, 2, 2)).isEqualTo("Цель дня достигнута: 2 помидора")
        assertThat(res.getQuantityString(R.plurals.focus_today_line, 8, 3, 8, "1 ч")).isEqualTo("3 из 8 помидоров · 1 ч фокуса")
    }
}
