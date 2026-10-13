package so.mindful.prayer

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

class NightLabelTest {
    @Test fun thursdayEveningIsFridayNight() {
        assertThat(NightLabel.forEvening(LocalDate.of(2026, 10, 15), HijriDate(1448, 5, 4))).isEqualTo(NightLabel.FridayNight)
        assertThat(NightLabel.forEvening(LocalDate.of(2026, 10, 14), HijriDate(1448, 5, 3))).isNull()
    }

    @Test fun oddNightsOfTheLastTenOfRamadan() {
        // The evening of 20 Ramadan opens the 21st night.
        assertThat(NightLabel.forEvening(LocalDate.of(2027, 3, 1), HijriDate(1448, 9, 20))).isEqualTo(NightLabel.QadrNight(21))
        assertThat(NightLabel.forEvening(LocalDate.of(2027, 3, 3), HijriDate(1448, 9, 26))).isEqualTo(NightLabel.QadrNight(27))
        assertThat(NightLabel.forEvening(LocalDate.of(2027, 3, 2), HijriDate(1448, 9, 21))).isNull()
        assertThat(NightLabel.forEvening(LocalDate.of(2027, 3, 2), HijriDate(1448, 8, 20))).isNull()
    }

    @Test fun qadrNightWinsOverFridayNight() {
        assertThat(NightLabel.forEvening(LocalDate.of(2026, 10, 15), HijriDate(1448, 9, 22))).isEqualTo(NightLabel.QadrNight(23))
    }
}
