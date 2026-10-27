package uz.sakina.di

import com.google.common.truth.Truth.assertThat
import java.time.ZoneId
import java.util.TimeZone
import org.junit.After
import org.junit.Test

/** The app clock reads the phone's zone each time, so a timezone change applies without a restart (AUD-002). */
class AppClockTest {
    private val original = TimeZone.getDefault()

    @After fun restore() = TimeZone.setDefault(original)

    @Test fun followsThePhonesTimezoneWhenItChanges() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tashkent"))
        val clock = DataModule.clock()
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Istanbul"))
        assertThat(clock.zone).isEqualTo(ZoneId.of("Europe/Istanbul"))
    }
}
