package uz.sakina.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.data.settings.Appearance
import uz.sakina.ui.settings.AppIconContent
import uz.sakina.ui.settings.ThemeContent
import uz.sakina.ui.theme.ThemeCatalog
import uz.sakina.ui.theme.MindfulColors
import uz.sakina.ui.theme.MindfulTheme
import uz.sakina.ui.today.TodayScreenshotTest

private fun theme(key: String, dark: Boolean): MindfulColors = ThemeCatalog.colors(ThemeCatalog.byKey(key), dark)

// The same scenes as the light Ink tests, in dark mode and in accent themes, to catch colours that don't follow the theme.

@RunWith(AndroidJUnit4::class)
class TodayDarkScreenshotTest : TodayScreenshotTest() {
    override val colors = theme("ink", dark = true)
    override val prefix = "dark-"
}

@RunWith(AndroidJUnit4::class)
class TodayBlueberryScreenshotTest : TodayScreenshotTest() {
    override val colors = theme("blueberry", dark = false)
    override val prefix = "blueberry-"
}

@RunWith(AndroidJUnit4::class)
class TodayRaspberryDarkScreenshotTest : TodayScreenshotTest() {
    override val colors = theme("raspberry", dark = true)
    override val prefix = "raspberry-dark-"
}

@RunWith(AndroidJUnit4::class)
class ScreensDarkScreenshotTest : ScreensScreenshotTest() {
    override val colors = theme("ink", dark = true)
    override val prefix = "dark-"
}

@RunWith(AndroidJUnit4::class)
class ScreensKaleScreenshotTest : ScreensScreenshotTest() {
    override val colors = theme("kale", dark = false)
    override val prefix = "kale-"
}

@RunWith(AndroidJUnit4::class)
class ScreensLavenderDarkScreenshotTest : ScreensScreenshotTest() {
    override val colors = theme("lavender", dark = true)
    override val prefix = "lavender-dark-"
}

@RunWith(AndroidJUnit4::class)
class RichHabitsBooksDarkScreenshotTest : RichHabitsBooksScreenshotTest() {
    override val colors = theme("ink", dark = true)
    override val prefix = "dark-"
}

@RunWith(AndroidJUnit4::class)
class MiniAppsTangerineScreenshotTest : MiniAppsScreenshotTest() {
    override val colors = theme("tangerine", dark = false)
    override val prefix = "tangerine-"
}

@RunWith(AndroidJUnit4::class)
class MiniAppsMoonstoneDarkScreenshotTest : MiniAppsScreenshotTest() {
    override val colors = theme("moonstone", dark = true)
    override val prefix = "moonstone-dark-"
}

/**
 * Settings › Theme with each theme selected in turn, light and dark. One composition re-themed through state,
 * as the app does when a swatch is tapped, so this also checks that a switch recolours without a restart.
 */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1100dp-xxhdpi")
class ThemePickerScreenshotTest : ScreenshotTestBase() {
    @Test fun everyTheme() {
        var current by mutableStateOf(ThemeCatalog.Ink to false)
        compose.setContent {
            val (spec, dark) = current
            MindfulTheme(ThemeCatalog.colors(spec, dark)) {
                ThemeContent(spec.key, if (dark) Appearance.DARK else Appearance.LIGHT, onTheme = {}, onAppearance = {}, onBack = {})
            }
        }
        for (spec in ThemeCatalog.all) {
            for (dark in listOf(false, true)) {
                current = spec to dark
                compose.waitForIdle()
                compose.onRoot().captureRoboImage("screenshots/theme-picker-${spec.key}${if (dark) "-dark" else ""}.png")
            }
        }
    }
}

/** Settings › App icon: Ink picked in light Ink, and the light Kale icon picked under Lavender in dark mode. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w360dp-h1300dp-xxhdpi")
class AppIconPickerScreenshotTest : ScreenshotTestBase() {
    @Test fun inkLight() = scene("ink", theme("ink", dark = false), "app-icon-picker.png")
    @Test fun kaleLightUnderLavenderDark() = scene("kale_light", theme("lavender", dark = true), "app-icon-picker-kale-dark.png")

    private fun scene(icon: String, colors: MindfulColors, file: String) {
        compose.setContent { MindfulTheme(colors) { AppIconContent(icon, onIcon = {}, onBack = {}) } }
        compose.onRoot().captureRoboImage("screenshots/$file")
    }
}

// Notes keeps its yellow with Ink and takes the accent of any colour theme; both appearances.

@RunWith(AndroidJUnit4::class)
class NotesDarkScreenshotTest : NotesScreenshotTest() {
    override val colors = theme("ink", dark = true)
    override val prefix = "dark-"
}

@RunWith(AndroidJUnit4::class)
class NotesKaleScreenshotTest : NotesScreenshotTest() {
    override val colors = theme("kale", dark = false)
    override val prefix = "kale-"
}

@RunWith(AndroidJUnit4::class)
class NotesBlueberryDarkScreenshotTest : NotesScreenshotTest() {
    override val colors = theme("blueberry", dark = true)
    override val prefix = "blueberry-dark-"
}
