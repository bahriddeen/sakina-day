package uz.sakina.ui.today

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.data.settings.AppSettings
import uz.sakina.prayer.CalcMethod
import uz.sakina.ui.theme.MindfulTheme

/** The dial's footer: Qazo and Notes, one tap from Today; and the date at the top opens the calendar. */
@RunWith(AndroidJUnit4::class)
class TodayShortcutsTest {
    @get:Rule val compose = createComposeRule()

    private val settings = AppSettings(city = "Andijon", latitude = 41.31, longitude = 69.28, timezone = "Asia/Tashkent", method = CalcMethod.ISNA)
    private val ui = TodayScreenshotTest().ui(settings)

    @Test fun qazoAndNotesOpenTheirMiniAppsAndQazoShowsNoCount() {
        var qazo = 0
        var note = 0
        compose.setContent { MindfulTheme { TodayContent(ui, TodayActions(onOpenQazo = { qazo++ }, onOpenNotes = { note++ })) } }
        compose.onNode(hasText("Qazo") and hasClickAction()).assertHeightIsAtLeast(48.dp).performClick()
        compose.onNode(hasText("Notes") and hasClickAction()).assertHeightIsAtLeast(48.dp).performClick()
        assertThat(qazo).isEqualTo(1)
        assertThat(note).isEqualTo(1)
        compose.onAllNodes(hasText("left", substring = true) and hasText("Qazo", substring = true)).assertCountEquals(0)
    }

    @Test fun theDateAtTheTopOpensUpcoming() {
        var upcoming = 0
        compose.setContent { MindfulTheme { TodayContent(ui, TodayActions(onOpenUpcoming = { upcoming++ })) } }
        compose.onNode(hasText("Monday, 12 Oct") and hasClickAction()).performClick()
        assertThat(upcoming).isEqualTo(1)
    }

    @Test fun tasksShowTheirTimeAndLengthButNoArea() {
        compose.setContent { MindfulTheme { TodayContent(ui, TodayActions()) } }
        compose.onAllNodes(hasText("Spiritual", substring = true)).assertCountEquals(0)
        compose.onAllNodes(hasText("Physical", substring = true)).assertCountEquals(0)
    }

    @Test fun turnedOffInSettingsTheDialStandsAlone() {
        assertThat(AppSettings().todayShortcuts).isTrue() // on unless turned off
        val off = TodayScreenshotTest().ui(settings.copy(todayShortcuts = false))
        compose.setContent { MindfulTheme { TodayContent(off, TodayActions()) } }
        compose.onAllNodes(hasText("Qazo") and hasClickAction()).assertCountEquals(0)
        compose.onAllNodes(hasText("Notes") and hasClickAction()).assertCountEquals(0)
    }
}
