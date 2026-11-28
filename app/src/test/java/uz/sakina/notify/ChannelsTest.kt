package uz.sakina.notify

import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import uz.sakina.data.settings.AdhanSound

@RunWith(RobolectricTestRunner::class)
class ChannelsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun everySoundHasItsOwnChannel() {
        // A channel's sound is fixed, so each channel sound gets its own; the reciters share one silent channel,
        // since AdhanPlayerService plays them.
        val (recited, channelSounds) = AdhanSound.entries.partition(AdhanRecordings::isRecited)
        assertThat(channelSounds.map { Channels.prayer(it) }).containsNoDuplicates()
        assertThat(recited.map { Channels.prayer(it) }.toSet()).containsExactly(Channels.PRAYER_RECITED)
        assertThat(channelSounds.map { Channels.prayer(it) }).doesNotContain(Channels.PRAYER_RECITED)
        Channels.create(context)
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        assertThat(manager.getNotificationChannel(Channels.PRAYER_RECITED).sound).isNull()
    }

    @Test fun theChannelsExistOnceCreated() {
        Channels.create(context)
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        AdhanSound.entries.forEach { assertThat(manager.getNotificationChannel(Channels.prayer(it))).isNotNull() }
    }

    @Test fun naflUsesThePhonesSoundOnItsOwnChannel() {
        Channels.create(context)
        val channel = context.getSystemService(android.app.NotificationManager::class.java).getNotificationChannel(Channels.NAFL)
        assertThat(channel.sound).isEqualTo(Settings.System.DEFAULT_NOTIFICATION_URI)
        assertThat(AdhanSound.entries.map { Channels.prayer(it) }).doesNotContain(Channels.NAFL)
    }

    /** The phone's option links to the default notification sound, so it follows what the phone is set to. */
    @Test fun thePhonesSoundFollowsTheDefault() {
        assertThat(Channels.soundUri(context, AdhanSound.PHONE)).isEqualTo(Settings.System.DEFAULT_NOTIFICATION_URI)
        assertThat(Channels.soundUri(context, AdhanSound.VIBRATE)).isNull()
        assertThat(Channels.soundUri(context, AdhanSound.ADHAN1).toString()).startsWith("android.resource://")
    }
}
