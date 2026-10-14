package so.mindful.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import so.mindful.ui.theme.MindfulColors
import so.mindful.ui.theme.MindfulTheme
import so.mindful.ui.theme.ThemeCatalog

/** Renders composables on the JVM and writes PNGs to app/screenshots for comparison with docs/reference. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xxhdpi")
abstract class ScreenshotTestBase {
    @get:Rule val compose = createComposeRule()

    /** The theme scenes render in; themed subclasses (ThemedScreenshotTests.kt) override it and [prefix]. */
    open val colors: MindfulColors = ThemeCatalog.colors(ThemeCatalog.Ink, dark = false)
    open val prefix: String = ""

    fun snap(name: String, content: @Composable () -> Unit) {
        compose.setContent { MindfulTheme(colors) { content() } }
        compose.onRoot().captureRoboImage("screenshots/$prefix$name.png")
    }
}
