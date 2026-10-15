package uz.sakina.data.settings

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Test
import uz.sakina.prayer.HighLatRule
import uz.sakina.prayer.Prayer
import uz.sakina.ui.state.DayState

/** Above about 48° the night rule defaults to one-seventh, so summer Isha doesn't land on Fajr; a user's pick always wins. */
class HighLatitudeDefaultTest {
    private val moscow = AppSettings(city = "Moscow", latitude = 55.7558, longitude = 37.6173, timezone = "Europe/Moscow")
    private val tashkent = AppSettings(city = "Tashkent", latitude = 41.2995, longitude = 69.2401, timezone = "Asia/Tashkent")

    @Test fun belowTheLineNothingChanges() {
        assertThat(tashkent.prayerSettings()!!.highLatRule).isEqualTo(HighLatRule.MIDDLE_OF_NIGHT)
        assertThat(tashkent.copy(latitude = 47.9).prayerSettings()!!.highLatRule).isEqualTo(HighLatRule.MIDDLE_OF_NIGHT)
    }

    @Test fun aboveTheLineTheDefaultIsOneSeventhNorthOrSouth() {
        assertThat(moscow.prayerSettings()!!.highLatRule).isEqualTo(HighLatRule.SEVENTH_OF_NIGHT)
        assertThat(moscow.copy(latitude = 48.0).prayerSettings()!!.highLatRule).isEqualTo(HighLatRule.SEVENTH_OF_NIGHT)
        assertThat(moscow.copy(latitude = -51.6).prayerSettings()!!.highLatRule).isEqualTo(HighLatRule.SEVENTH_OF_NIGHT)
    }

    @Test fun inMoscowInJuneIshaIsNoLongerAtFajr() {
        val day = LocalDate.of(2026, 6, 21)
        val state = DayState.from(moscow, day.atTime(12, 0).atZone(moscow.zone).toInstant())
        val isha = state.schedule(day)!!.timeOf(Prayer.ISHA).atZone(moscow.zone)
        assertThat(isha.toLocalDate()).isEqualTo(day)
        assertThat(isha.toLocalTime()).isLessThan(LocalTime.of(23, 0))
    }

    @Test fun aRulePickedInSettingsIsNeverOverridden() {
        val picked = moscow.choosingHighLatRule(HighLatRule.MIDDLE_OF_NIGHT)
        assertThat(picked.highLatRuleChosen).isTrue()
        assertThat(picked.prayerSettings()!!.highLatRule).isEqualTo(HighLatRule.MIDDLE_OF_NIGHT)
        assertThat(tashkent.choosingHighLatRule(HighLatRule.ANGLE_BASED).prayerSettings()!!.highLatRule).isEqualTo(HighLatRule.ANGLE_BASED)
    }

    @Test fun aRulePickedBeforeThisSettingExistedIsKept() {
        // Settings saved by 1.0.1 have no "chosen" flag, but anything other than the old default was picked by hand.
        val old = moscow.copy(highLatRule = HighLatRule.ANGLE_BASED)
        assertThat(old.prayerSettings()!!.highLatRule).isEqualTo(HighLatRule.ANGLE_BASED)
        assertThat(old.effectiveHighLatRule).isEqualTo(HighLatRule.ANGLE_BASED)
    }
}
