package uz.sakina.data.settings

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.testing.TestEnv

/** Settings saved while the app had the old Uzbek alphabet (or imported from a backup made then) read in the new one. */
@RunWith(AndroidJUnit4::class)
class UzbekSettingsTest {
    private val env = TestEnv()

    @After fun tearDown() = env.close()

    @Test fun anOldBackupsLanguageAndCityReadInTheNewAlphabet(): Unit = runBlocking {
        env.settings.replace(AppSettings(language = "uz-XN", city = "Fargʻona"))
        assertThat(env.settings.current().language).isEqualTo("uz")
        assertThat(env.settings.current().city).isEqualTo("Farğona")
    }

    @Test fun everyRenamedBuiltInCityIsRead(): Unit = runBlocking {
        val renamed = mapOf(
            "Toshkent" to "Toşkent", "Fargʻona" to "Farğona", "Qoʻqon" to "Qöqon", "Margʻilon" to "Marğilon",
            "Qarshi" to "Qarşi", "Urganch" to "Urganç", "Chirchiq" to "Çirçiq",
        )
        for ((old, new) in renamed) {
            env.settings.replace(AppSettings(city = old))
            assertThat(env.settings.current().city).isEqualTo(new)
        }
    }

    @Test fun otherPlaceNamesAreLeftAlone(): Unit = runBlocking {
        for (name in listOf("Yangi Toshkent", "toshkent", "Санкт-Петербург")) {
            env.settings.replace(AppSettings(city = name))
            assertThat(env.settings.current().city).isEqualTo(name)
        }
    }
}
