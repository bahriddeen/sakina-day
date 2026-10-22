package uz.sakina.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import uz.sakina.R
import uz.sakina.ui.settings.APP_LANGUAGES

/** Russian ("ru"): every string translated, the four Russian plural forms, and a place in both language pickers. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "ru-rRU")
class RussianLanguageTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    private fun res(path: String) = listOf(File("src/main/res/$path"), File("app/src/main/res/$path")).first { it.exists() }
    private fun xml(dir: String) = res(dir).listFiles()!!.filter { it.extension == "xml" }.joinToString("\n") { it.readText() }
    private fun keys(dir: String) = Regex("""<(string|plurals) name="([^"]+)"""").findAll(xml(dir)).map { it.groupValues[2] }.toSet()
    private fun arrays(dir: String) = Regex("""<string-array name="([^"]+)">([\s\S]*?)</string-array>""").findAll(xml(dir))
        .associate { it.groupValues[1] to Regex("<item>").findAll(it.groupValues[2]).count() }

    @Test fun everyStringAndListIsTranslated() {
        assertThat(keys("values-ru")).containsExactlyElementsIn(keys("values"))
        assertThat(arrays("values-ru")).containsExactlyEntriesIn(arrays("values"))
    }

    @Test fun countsFollowRussianGrammar() {
        val r = context.resources
        assertThat(r.configuration.locales[0].language).isEqualTo("ru")
        assertThat(listOf(1, 3, 5, 11, 21, 22).map { r.getQuantityString(R.plurals.notes_count, it, it) })
            .containsExactly("1 заметка", "3 заметки", "5 заметок", "11 заметок", "21 заметка", "22 заметки").inOrder()
    }

    @Test fun showsPrayersInRussian() {
        assertThat(context.getString(R.string.prayer_dhuhr)).isEqualTo("Зухр")
        assertThat(context.getString(R.string.quick_add_after_prayer, context.getString(R.string.prayer_isha))).isEqualTo("после намаза Иша")
    }

    @Test fun canBePicked() {
        assertThat(APP_LANGUAGES).contains("ru" to "Русский")
        assertThat(res("xml/locales_config.xml").readText()).contains("""<locale android:name="ru" />""")
    }

    @Config(qualifiers = "ru")
    @Test fun russianWithoutARegionToo() {
        assertThat(context.getString(R.string.nav_habits)).isEqualTo("Привычки")
    }
}
