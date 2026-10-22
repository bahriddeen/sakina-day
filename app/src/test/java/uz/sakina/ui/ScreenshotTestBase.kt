package uz.sakina.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import java.util.Locale
import org.junit.Rule
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import uz.sakina.ui.theme.MindfulColors
import uz.sakina.ui.theme.MindfulTheme
import uz.sakina.ui.theme.ThemeCatalog

/** Renders composables on the JVM and writes PNGs to app/screenshots for comparison with docs/reference. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h800dp-xxhdpi")
abstract class ScreenshotTestBase {
    @get:Rule val compose = createComposeRule()

    /** The theme scenes render in; themed subclasses (ThemedScreenshotTests.kt) override it and [prefix]. */
    open val colors: MindfulColors = ThemeCatalog.colors(ThemeCatalog.Ink, dark = false)
    open val prefix: String = ""

    /** The language scenes are drawn in, whatever a scene's qualifiers say (RussianScreenshotTests.kt). */
    open val locale: Locale? = null

    fun snap(name: String, content: @Composable () -> Unit) {
        compose.setContent { InLocale { MindfulTheme(colors) { content() } } }
        compose.onRoot().captureRoboImage("screenshots/$prefix$name.png")
    }

    @Composable
    private fun InLocale(content: @Composable () -> Unit) {
        val locale = locale
        if (locale == null) {
            content()
        } else {
            val base = LocalContext.current
            val current = LocalConfiguration.current
            val config = remember(locale, current) { Configuration(current).apply { setLocale(locale) } }
            val context = remember(config) { base.createConfigurationContext(config) }
            CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides config, content = content)
        }
    }
}
