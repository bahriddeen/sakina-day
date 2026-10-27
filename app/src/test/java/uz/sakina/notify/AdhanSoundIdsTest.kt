package uz.sakina.notify

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import uz.sakina.R
import uz.sakina.data.settings.AdhanSound

/**
 * A notification channel keeps the sound it was created with, and the adhan channels hold it as
 * `android.resource://<package>/<resource id>`. Phones that installed the app have these numbers, so they must never
 * change (`res/values/public.xml` pins them); a new resource that renumbered them would silence the adhan there.
 */
@RunWith(AndroidJUnit4::class)
class AdhanSoundIdsTest {
    @Test fun theAdhanSoundsKeepTheResourceIdsInstalledChannelsHold() {
        assertThat(R.raw.adhan1).isEqualTo(0x7f100000)
        assertThat(R.raw.adhan2).isEqualTo(0x7f100001)
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        assertThat(Channels.soundUri(context, AdhanSound.ADHAN1).toString()).isEqualTo("android.resource://uz.sakina.app/2131755008")
        assertThat(Channels.soundUri(context, AdhanSound.ADHAN2).toString()).isEqualTo("android.resource://uz.sakina.app/2131755009")
    }
}
