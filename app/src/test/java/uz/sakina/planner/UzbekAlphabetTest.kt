package uz.sakina.planner

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class UzbekAlphabetTest {
    @Test fun lettersMoveToThe2026AlphabetInEitherCaseAndWithEitherApostrophe() {
        assertThat(uzbekToNewAlphabet("Shanba CHORSHANBA O‘n Oʻn gʻisht ming sanʼat"))
            .isEqualTo("Şanba ÇORŞANBA Ön Ön ğişt ming sanʼat")
    }
}
