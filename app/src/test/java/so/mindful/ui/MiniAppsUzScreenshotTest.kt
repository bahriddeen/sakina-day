package so.mindful.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The same screens in Uzbek, to check that the longer text fits. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "uz-w360dp-h1500dp-xxhdpi")
class MiniAppsUzScreenshotTest : ScreenshotTestBase() {
    private val en = MiniAppsScreenshotTest()

    @Test fun more() = snap("uz-more") { en.moreContent() }
    @Test fun qazo() = snap("uz-qazo") { en.qazoContent() }
    @Test fun focus() = snap("uz-focus") { en.focusRunningContent() }
}
