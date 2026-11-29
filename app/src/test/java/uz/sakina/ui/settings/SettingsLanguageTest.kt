package uz.sakina.ui.settings

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.data.settings.AppSettings
import uz.sakina.ui.theme.MindfulTheme

/** Settings › Language shows the language the app is in, whatever the settings' copy of it says. */
@RunWith(AndroidJUnit4::class)
class SettingsLanguageTest {
    @get:Rule val compose = createComposeRule()

    @Config(qualifiers = "ru-w360dp-h2400dp")
    @Test fun aPhoneInRussianShowsRussianThoughNoLanguageWasPicked() {
        // The setup and Settings write `language` only when one is picked; a Russian phone gets Russian without that.
        compose.setContent {
            MindfulTheme { SettingsContent(SettingsUi(AppSettings(language = "en"), 5, canUndo = false), false, false, SettingsCallbacks()) }
        }
        compose.onNodeWithText("Русский").assertExists()
        compose.onNodeWithText("English").assertDoesNotExist()
    }

    @Test fun theLanguagePickedInTheAppWinsOverThePhonesAndTheStoredCopy() {
        // As after importing a backup made in Uzbek on a phone where Russian was picked.
        assertThat(appLanguage(appLocales = "ru", phone = "en")).isEqualTo("ru")
        assertThat(appLanguage(appLocales = "uz-XN", phone = "ru")).isEqualTo("uz")
        assertThat(appLanguage(appLocales = "uz", phone = "ru")).isEqualTo("uz")
        assertThat(appLanguage(appLocales = "en-GB", phone = "ru")).isEqualTo("en")
        // Nothing picked: the phone's language when the app has it, else English.
        assertThat(appLanguage(appLocales = "", phone = "uz")).isEqualTo("uz")
        assertThat(appLanguage(appLocales = "", phone = "de")).isEqualTo("en")
    }

    @Test fun thereIsOneUzbek() {
        assertThat(APP_LANGUAGES).containsExactly("en" to "English", "uz" to "Özbekça", "ru" to "Русский").inOrder()
    }
}
