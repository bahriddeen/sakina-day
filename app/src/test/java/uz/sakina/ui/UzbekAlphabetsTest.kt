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

/**
 * One Uzbek, written in the 2026 Latin alphabet (ş, ç, ö, ğ), in values-uz. An app still set to the old "uz-XN"
 * choice resolves to it too.
 */
@RunWith(AndroidJUnit4::class)
class UzbekAlphabetsTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Test @Config(qualifiers = "uz") fun uzbekUsesTheNewAlphabet() {
        assertThat(context.getString(R.string.prayer_dhuhr)).isEqualTo("Peşin")
        assertThat(context.getString(R.string.delete)).isEqualTo("Öçiriş")
    }

    @Test @Config(qualifiers = "uz-rUZ") fun aPhoneSetToUzbekGetsIt() {
        assertThat(context.getString(R.string.prayer_dhuhr)).isEqualTo("Peşin")
    }

    @Test @Config(qualifiers = "uz-rXN") fun theOldNewAlphabetChoiceStillResolves() {
        assertThat(context.getString(R.string.prayer_dhuhr)).isEqualTo("Peşin")
    }

    private fun res(dir: String) = listOf(File("src/main/res/$dir"), File("app/src/main/res/$dir")).first { it.exists() }

    /** Every string, plural and list in [dir], by name. */
    private fun texts(dir: String): Map<String, String> = res(dir).listFiles()!!.filter { it.extension == "xml" }.flatMap { f ->
        Regex("""<(string|plurals|string-array) name="([^"]+)"[^>]*>([\s\S]*?)</\1>""").findAll(f.readText()).map { it.groupValues[2] to it.groupValues[3] }.toList()
    }.toMap()

    @Test fun everyLanguageHasTheSameStrings() {
        assertThat(texts("values-uz").keys).containsExactlyElementsIn(texts("values").keys)
    }

    @Test fun noOldSpellingIsLeft() {
        val old = Regex("""[OoGg]\\?[ʻ‘’']|[Ss][Hh]|[Cc][Hh]""")
        assertThat(texts("values-uz").filterValues { old.containsMatchIn(it) }.keys).isEmpty()
    }
}
