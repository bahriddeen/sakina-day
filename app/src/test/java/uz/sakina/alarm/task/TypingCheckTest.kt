package uz.sakina.alarm.task

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TypingCheckTest {
    private fun same(a: String, b: String) = TypingCheck.matches(a, b)

    @Test fun theSameText() {
        assertThat(same("Prayer is better than sleep", "Prayer is better than sleep")).isTrue()
        assertThat(same("Молитва лучше сна", "молитва лучше сна")).isTrue()
    }

    @Test fun capitalsSpacesAndEndPunctuationDoNotMatter() {
        assertThat(same("Prayer is better than sleep.", "  prayer  IS better than sleep ")).isTrue()
        assertThat(same("Wake up, now!", "wake up now")).isTrue()
    }

    @Test fun uzbekInEitherSpelling() {
        assertThat(same("Namoz uyqudan yaxşiroq", "namoz uyqudan yaxshiroq")).isTrue()
        assertThat(same("Öqiş", "o'qish")).isTrue()
        for (mark in listOf("ʻ", "‘", "’", "'", "`", "ʼ")) assertThat(same("Toğ", "to${mark.let { "g$it" }}")).isTrue()
    }

    @Test fun apostropheShapesAndYoDoNotMatter() {
        assertThat(same("don't", "don’t")).isTrue()
        assertThat(same("Подъём", "подъем")).isTrue()
    }

    @Test fun aMissingOrWrongWordDoes() {
        assertThat(same("Prayer is better than sleep", "Prayer is better sleep")).isFalse()
        assertThat(same("Prayer is better than sleep", "Prayer is better than sheep")).isFalse()
        assertThat(same("Prayer is better than sleep", "")).isFalse()
    }

    /** A phrase of nothing but marks would be matched by an empty field. */
    @Test fun nothingNeverMatches() {
        assertThat(same("...", "")).isFalse()
        assertThat(same("", "")).isFalse()
        assertThat(same("!!!", "!!!")).isTrue()
    }
}
