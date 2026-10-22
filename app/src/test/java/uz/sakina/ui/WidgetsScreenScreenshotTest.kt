package uz.sakina.ui

import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import uz.sakina.ui.settings.WidgetsContent
import uz.sakina.ui.theme.MindfulTheme

/** Settings › Widgets, with the widgets drawn by their own code (Robolectric leaves the Today widget's list empty). */
@RunWith(RobolectricTestRunner::class)
class WidgetsScreenScreenshotTest : ScreenshotTestBase() {

    /** The previews are drawn off the main thread; give them a moment before the capture. */
    private fun snapWithPreviews(name: String, canPin: Boolean) {
        compose.setContent { MindfulTheme(colors) { WidgetsContent(canPin = canPin, onAdd = {}, onBack = {}) } }
        repeat(40) {
            Thread.sleep(50)
            compose.waitForIdle()
        }
        compose.onRoot().captureRoboImage("screenshots/$name.png")
    }

    @Test fun widgets() = snapWithPreviews("settings-widgets", canPin = true)

    @Test fun widgetsWithoutPinning() = snapWithPreviews("settings-widgets-manual", canPin = false)
}
