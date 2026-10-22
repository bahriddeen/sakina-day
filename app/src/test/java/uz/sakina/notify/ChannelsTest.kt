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
        val ids = AdhanSound.entries.map { Channels.prayer(it) }
        assertThat(ids).containsNoDuplicates()
    }

    @Test fun theChannelsExistOnceCreated() {
        Channels.create(context)
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        AdhanSound.entries.forEach { assertThat(manager.getNotificationChannel(Channels.prayer(it))).isNotNull() }
    }

    /** The phone's option links to the default notification sound, so it follows what the phone is set to. */
    @Test fun thePhonesSoundFollowsTheDefault() {
        assertThat(Channels.soundUri(context, AdhanSound.PHONE)).isEqualTo(Settings.System.DEFAULT_NOTIFICATION_URI)
        assertThat(Channels.soundUri(context, AdhanSound.VIBRATE)).isNull()
        assertThat(Channels.soundUri(context, AdhanSound.ADHAN1).toString()).startsWith("android.resource://")
    }
}
