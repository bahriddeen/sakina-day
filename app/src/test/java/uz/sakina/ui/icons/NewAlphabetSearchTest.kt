package uz.sakina.ui.icons

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import uz.sakina.ui.settings.Cities

/** Searches accept Uzbek in both alphabets: today's sh/ch/oʻ/gʻ and the 2026 ş/ç/ö/ğ. */
class NewAlphabetSearchTest {
    @Test fun iconSearchFindsUzbekWordsTypedInTheNewAlphabet() {
        assertThat(IconCatalog.search("duş").map { it.key }).contains("material:shower")
        assertThat(IconCatalog.search("dush").map { it.key }).contains("material:shower")
    }

    @Test fun citySearchFindsUzbekCitiesTypedInTheNewAlphabet() {
        for (typed in listOf("Farğona", "Fargʻona", "Fargona")) assertThat(Cities.search(typed).map { it.city }).containsExactly("Farğona")
        assertThat(Cities.search("Qöqon").map { it.city }).containsExactly("Qöqon")
        assertThat(Cities.search("Qarshi").map { it.city }).containsExactly("Qarşi")
        assertThat(Cities.search("Chirchiq").map { it.city }).containsExactly("Çirçiq")
    }

    @Test fun searchesFindRussianWords() {
        assertThat(IconCatalog.search("бег").map { it.key }).contains("material:run")
        assertThat(IconCatalog.search("Коран").map { it.key }).contains("material:quran")
        assertThat(IconCatalog.searchEmoji("коран").map { it.first }).contains("📖")
        // A city typed in Russian is shown in Russian; typed in Latin, by its usual name.
        assertThat(Cities.search("Таш").map { it.city }).containsExactly("Ташкент")
        assertThat(Cities.search("андиж").map { it.city }).containsExactly("Андижан")
        assertThat(Cities.search("Tash").map { it.city }).containsExactly("Toşkent")
        assertThat(Cities.search("Tosh").map { it.city }).containsExactly("Toşkent")
    }
}
