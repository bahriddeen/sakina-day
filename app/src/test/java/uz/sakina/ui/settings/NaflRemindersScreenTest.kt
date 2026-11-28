package uz.sakina.ui.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.prayer.DuhaReminder
import uz.sakina.prayer.TahajjudReminder
import uz.sakina.ui.theme.MindfulTheme
import uz.sakina.ui.theme.ThemeCatalog

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h800dp-xxhdpi")
class NaflRemindersScreenTest {
    @get:Rule val compose = createComposeRule()

    private var duhaPicked: DuhaReminder? = null
    private var tahajjudPicked: TahajjudReminder? = null

    private fun show(duha: DuhaReminder, tahajjud: TahajjudReminder) = compose.setContent {
        MindfulTheme(ThemeCatalog.colors(ThemeCatalog.Ink, dark = false)) {
            NaflRemindersContent(duha, tahajjud, {}, { duhaPicked = it }, { tahajjudPicked = it })
        }
    }

    @Test fun pickingATahajjudChoiceReportsIt() {
        show(DuhaReminder.OFF, TahajjudReminder.OFF)
        compose.onNodeWithText("Tahajjud").performClick()
        compose.onNodeWithText("Last third of the night").performScrollTo().performClick()
        assertThat(tahajjudPicked).isEqualTo(TahajjudReminder.LAST_THIRD)
        assertThat(duhaPicked).isNull()
    }

    @Test fun pickingADuhaChoiceReportsIt() {
        show(DuhaReminder.OFF, TahajjudReminder.OFF)
        compose.onNodeWithText("Duha").performClick()
        compose.onNodeWithText("Halfway to Dhuhr").performScrollTo().performClick()
        assertThat(duhaPicked).isEqualTo(DuhaReminder.HALFWAY)
        assertThat(tahajjudPicked).isNull()
    }

    @Test fun eachRowShowsItsChoice() {
        show(DuhaReminder.AFTER_SUNRISE_20, TahajjudReminder.BEFORE_FAJR_90)
        compose.onNodeWithText("20 min after sunrise").assertIsDisplayed()
        compose.onNodeWithText("90 min before Fajr").assertIsDisplayed()
    }
}
