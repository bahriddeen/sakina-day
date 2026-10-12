package so.mindful.prayer

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import org.junit.Test

class HijriTest {
    @Test
    fun ummAlQuraDateForADayKey() {
        assertThat(Hijri.of(LocalDate.of(2026, 10, 13))).isEqualTo(HijriDate(1448, 5, 2))
    }

    @Test
    fun offsetShiftsForLocalMoonSighting() {
        // The original app showed "1 Jumada al-Awwal" for this day.
        assertThat(Hijri.of(LocalDate.of(2026, 10, 13), offsetDays = -1)).isEqualTo(HijriDate(1448, 5, 1))
    }
}
