package so.mindful.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import so.mindful.ui.theme.MindfulTheme

/** Renders composables on the JVM and writes PNGs to app/screenshots for comparison with docs/reference. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xxhdpi")
abstract class ScreenshotTestBase {
    @get:Rule val compose = createComposeRule()

    fun snap(name: String, content: @Composable () -> Unit) {
        compose.setContent { MindfulTheme { content() } }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }
}
