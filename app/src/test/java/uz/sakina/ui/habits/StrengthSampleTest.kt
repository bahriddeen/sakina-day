package uz.sakina.ui.habits

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** The strength curve runs through a few evenly spaced days, the first and the last always among them. */
class StrengthSampleTest {
    @Test fun keepsTheEndsAndSpreadsTheRest() {
        val days = List(91) { it.toDouble() }
        val s = sampleEvenly(days, 16)
        assertThat(s).hasSize(16)
        assertThat(s.first()).isEqualTo(0.0)
        assertThat(s.last()).isEqualTo(90.0)
        assertThat(s).isInStrictOrder()
        assertThat(sampleEvenly(listOf(0.2, 0.4), 16)).containsExactly(0.2, 0.4).inOrder()
    }
}
