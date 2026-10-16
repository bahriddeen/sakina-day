package uz.sakina.planner

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CategoryClassifierTest {
    private val classifier = CategoryClassifier.load()

    @Test
    fun englishKeywordsFromTheOriginalApp() {
        assertThat(classifier.classify("Gym/Workout")).isEqualTo(Category.PHYSICAL)
        assertThat(classifier.classify("Night Dhikr")).isEqualTo(Category.SPIRITUAL)
        assertThat(classifier.classify("Call mom")).isEqualTo(Category.SOCIAL)
        assertThat(classifier.classify("Pay bills")).isEqualTo(Category.FINANCIAL)
        assertThat(classifier.classify("Study Arabic")).isEqualTo(Category.EDUCATIONAL)
    }

    @Test
    fun prefixMatchingHandlesWordForms() {
        assertThat(classifier.classify("Morning walking")).isEqualTo(Category.PHYSICAL)
        assertThat(classifier.classify("Reading session")).isEqualTo(Category.EDUCATIONAL)
    }

    @Test
    fun uzbekKeywordsIncludingApostropheVariants() {
        assertThat(classifier.classify("Kitob o'qish")).isEqualTo(Category.EDUCATIONAL)
        assertThat(classifier.classify("Kitob oʻqish")).isEqualTo(Category.EDUCATIONAL)
        assertThat(classifier.classify("Öqiş")).isEqualTo(Category.EDUCATIONAL) // new alphabet
        assertThat(classifier.classify("Tölov")).isEqualTo(Category.FINANCIAL)
        assertThat(classifier.classify("Bomdod zikri")).isEqualTo(Category.SPIRITUAL)
        assertThat(classifier.classify("Yugurish")).isEqualTo(Category.PHYSICAL)
        assertThat(classifier.classify("Onam bilan suhbat")).isEqualTo(Category.SOCIAL)
    }

    @Test
    fun majorityWinsAndUnknownIsNull() {
        assertThat(classifier.classify("Read Quran and dua")).isEqualTo(Category.SPIRITUAL)
        assertThat(classifier.classify("Xyzzy")).isNull()
    }
}
