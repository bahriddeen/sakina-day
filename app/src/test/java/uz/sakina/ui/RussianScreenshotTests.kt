package uz.sakina.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.Locale
import org.junit.runner.RunWith

// The main screens in Russian, to check that the longer text fits.

private val RUSSIAN = Locale.forLanguageTag("ru")

@RunWith(AndroidJUnit4::class)
class ScreensRussianScreenshotTest : ScreensScreenshotTest() {
    override val locale = RUSSIAN
    override val prefix = "ru-"
}

@RunWith(AndroidJUnit4::class)
class MiniAppsRussianScreenshotTest : MiniAppsScreenshotTest() {
    override val locale = RUSSIAN
    override val prefix = "ru-"
}

@RunWith(AndroidJUnit4::class)
class RichHabitsBooksRussianScreenshotTest : RichHabitsBooksScreenshotTest() {
    override val locale = RUSSIAN
    override val prefix = "ru-"
}

@RunWith(AndroidJUnit4::class)
class NotesRussianScreenshotTest : NotesScreenshotTest() {
    override val locale = RUSSIAN
    override val prefix = "ru-"
}
