package uz.sakina.ui.today

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
import org.robolectric.annotation.Config
import uz.sakina.data.settings.AppSettings
import uz.sakina.prayer.CalcMethod
import uz.sakina.ui.theme.MindfulTheme

/** The dial's footer: Qazo (with what is left) and a new note, one tap from Today. */
@RunWith(AndroidJUnit4::class)
class TodayShortcutsTest {
    @get:Rule val compose = createComposeRule()

    private val settings = AppSettings(city = "Andijon", latitude = 41.31, longitude = 69.28, timezone = "Asia/Tashkent", method = CalcMethod.ISNA)
    private val ui = TodayScreenshotTest().ui(settings)

    @Config(qualifiers = "w411dp-h900dp")
    @Test fun qazoSaysWhatIsLeftAndBothShortcutsOpenTheirMiniApp() {
        var qazo = 0
        var note = 0
        compose.setContent { MindfulTheme { TodayContent(ui, TodayActions(onOpenQazo = { qazo++ }, onNewNote = { note++ }), qazoLeft = 12) } }
        compose.onNode(hasText("Qazo") and hasText(" · 12 left") and hasClickAction()).assertHeightIsAtLeast(48.dp).performClick()
        compose.onNode(hasText("Note") and hasClickAction()).assertHeightIsAtLeast(48.dp).performClick()
        assertThat(qazo).isEqualTo(1)
        assertThat(note).isEqualTo(1)
    }

    @Config(qualifiers = "w320dp-h900dp")
    @Test fun onANarrowPhoneALongCountDropsLeftRatherThanBeingCutOff() {
        compose.setContent { MindfulTheme { TodayContent(ui, TodayActions(), qazoLeft = 1204) } }
        compose.onNode(hasText("Qazo") and hasText(" · 1,204") and hasClickAction()).assertExists()
    }

    @Test fun qazoShowsNoCountBeforeItIsSetUpOrOnceAllIsMadeUp() {
        var left by mutableStateOf<Int?>(null)
        compose.setContent { MindfulTheme { TodayContent(ui, TodayActions(), qazoLeft = left) } }
        for (value in listOf(null, 0)) {
            left = value
            compose.onAllNodes(hasText("left", substring = true)).assertCountEquals(0)
            compose.onAllNodes(hasText("Qazo") and hasClickAction()).assertCountEquals(1)
        }
    }

    @Test fun theDateAtTheTopOpensTheCalendar() {
        compose.setContent { MindfulTheme { TodayContent(ui, TodayActions()) } }
        compose.onNode(hasText("Monday, 12 Oct") and hasClickAction()).performClick()
        compose.onNode(hasText("Choose a day")).assertExists()
    }
}
