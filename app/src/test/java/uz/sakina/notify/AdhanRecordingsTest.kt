package uz.sakina.notify

import android.app.NotificationManager
import android.media.AudioManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.R
import uz.sakina.data.settings.AdhanSound
import uz.sakina.prayer.Prayer

/** The reciters' adhans (from the Sajda app, personal use only), played in full at prayer time. */
@RunWith(AndroidJUnit4::class)
class AdhanRecordingsTest {
    @Test fun fajrTakesTheReciterFajrVersionWhenThereIsOne() {
        assertThat(AdhanRecordings.forPrayer(AdhanSound.MISHARI_RASHID, Prayer.FAJR)).isEqualTo(R.raw.adhan_fajr_mishari_rashid)
        assertThat(AdhanRecordings.forPrayer(AdhanSound.MISHARI_RASHID, Prayer.DHUHR)).isEqualTo(R.raw.adhan_full_mishari_rashid)
        // No Fajr version: the reciter's usual adhan.
        assertThat(AdhanRecordings.forPrayer(AdhanSound.ABDULBASIT_ABDUSSAMAD, Prayer.FAJR)).isEqualTo(R.raw.adhan_full_abdulbasit_abdussamad)
        val withFajr = AdhanSound.entries.filter { AdhanRecordings.forPrayer(it, Prayer.FAJR) != AdhanRecordings.forPrayer(it, Prayer.ISHA) }
        assertThat(withFajr).containsExactly(
            AdhanSound.AKNAZAR_MARATULY, AdhanSound.BAUBEK_BERDIGALIULY, AdhanSound.MANSOOR_ZAHRANI, AdhanSound.MISHARI_RASHID,
        )
    }

    @Test fun everyReciterHasARecordingAndTheOldSoundsStayOnTheirChannels() {
        val recited = AdhanSound.entries.filter(AdhanRecordings::isRecited)
        assertThat(recited).hasSize(13)
        for (s in recited) for (p in Prayer.entries.filter { it.isSalah }) assertThat(AdhanRecordings.forPrayer(s, p)).isNotNull()
        // Qassas and Yarrahi keep playing as their channels' sounds, exactly as before.
        for (s in listOf(AdhanSound.ADHAN1, AdhanSound.ADHAN2, AdhanSound.VIBRATE, AdhanSound.PHONE)) {
            assertThat(AdhanRecordings.isRecited(s)).isFalse()
            assertThat(AdhanRecordings.forPrayer(s, Prayer.FAJR)).isNull()
        }
        assertThat(Channels.prayer(AdhanSound.MISHARI_RASHID)).isEqualTo(Channels.PRAYER_RECITED)
        assertThat(Channels.prayer(AdhanSound.ADHAN1)).isEqualTo("prayer_adhan1_v1")
    }

    @Test fun aReciterPlaysAloudOnlyWithTheRingerOnAndDoNotDisturbOff() {
        assertThat(AdhanRecordings.mayPlayAloud(AudioManager.RINGER_MODE_NORMAL, NotificationManager.INTERRUPTION_FILTER_ALL)).isTrue()
        assertThat(AdhanRecordings.mayPlayAloud(AudioManager.RINGER_MODE_SILENT, NotificationManager.INTERRUPTION_FILTER_ALL)).isFalse()
        assertThat(AdhanRecordings.mayPlayAloud(AudioManager.RINGER_MODE_VIBRATE, NotificationManager.INTERRUPTION_FILTER_ALL)).isFalse()
        assertThat(AdhanRecordings.mayPlayAloud(AudioManager.RINGER_MODE_NORMAL, NotificationManager.INTERRUPTION_FILTER_PRIORITY)).isFalse()
        assertThat(AdhanRecordings.mayPlayAloud(AudioManager.RINGER_MODE_NORMAL, NotificationManager.INTERRUPTION_FILTER_ALARMS)).isFalse()
        assertThat(AdhanRecordings.mayPlayAloud(AudioManager.RINGER_MODE_NORMAL, NotificationManager.INTERRUPTION_FILTER_NONE)).isFalse()
    }
}
