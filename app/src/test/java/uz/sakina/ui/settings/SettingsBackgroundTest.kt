package uz.sakina.ui.settings

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.R
import uz.sakina.data.settings.AppSettings
import uz.sakina.ui.theme.MindfulTheme

/** Someone who uses only the reminders never opens the Alarm page, so Settings says when the phone may hold them back. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h2400dp")
class SettingsBackgroundTest {
    @get:Rule val compose = createComposeRule()
    private val label = ApplicationProvider.getApplicationContext<android.app.Application>().getString(R.string.settings_background_blocked)

    private fun show(blocked: Boolean, open: () -> Unit = {}) = compose.setContent {
        MindfulTheme { SettingsContent(SettingsUi(AppSettings(), 5, canUndo = false), false, false, SettingsCallbacks(openBackground = open), remindersBlocked = blocked) }
    }

    @Test fun whenTheyMayBeHeldBackItLeadsToThePageThatHelps() {
        var opened = 0
        show(blocked = true) { opened++ }
        compose.onNodeWithText(label).performClick()
        assertThat(opened).isEqualTo(1)
    }

    @Test fun otherwiseThereIsNoSuchRow() {
        show(blocked = false)
        compose.onNodeWithText(label).assertDoesNotExist()
    }
}
