package uz.sakina.ui

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Test

/** Names Android supplies for dates read in the app's Uzbek alphabet; other languages are left as they are. */
class UiDateTest {
    private val wednesday = LocalDate.of(2026, 10, 14)
    private val day = DateTimeFormatter.ofPattern("EEEE")

    @Test fun uzbekDatesUseTheNewAlphabet() {
        assertThat(day.formatUi(wednesday, Locale.forLanguageTag("uz")).lowercase()).isEqualTo("çorşanba")
    }

    @Test fun otherLanguagesAreNotAltered() {
        assertThat(inAppAlphabet("March, Shah", Locale.ENGLISH)).isEqualTo("March, Shah")
        assertThat(day.formatUi(wednesday, Locale.forLanguageTag("ru"))).isEqualTo("среда")
    }
}
