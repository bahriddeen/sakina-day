package uz.sakina.notify

import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import java.time.Instant
import java.time.LocalDate
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import uz.sakina.prayer.Nafl

@RunWith(RobolectricTestRunner::class)
class NaflNotificationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val tap = PendingIntent.getActivity(context, 0, Intent(), PendingIntent.FLAG_IMMUTABLE)

    @Test fun saysWhichPrayerAndHasNoButtons() {
        val n = naflNotification(context, Nafl.DUHA, 0, tap)
        assertThat(n.extras.getCharSequence(Notification.EXTRA_TITLE).toString()).isEqualTo("Duha")
        assertThat(n.extras.getCharSequence(Notification.EXTRA_TEXT).toString()).isEqualTo("It is time for the Duha prayer.")
        assertThat(n.channelId).isEqualTo(Channels.NAFL)
        assertThat(n.contentIntent).isEqualTo(tap)
        assertThat(n.actions).isNull()
        assertThat(naflNotification(context, Nafl.TAHAJJUD, 0, tap).extras.getCharSequence(Notification.EXTRA_TITLE).toString()).isEqualTo("Tahajjud")
    }

    @Test fun theAlarmCarriesWhichPrayerItIs() {
        val event = AlarmEvent.NaflAlarm(Instant.EPOCH, Nafl.TAHAJJUD, LocalDate.of(2026, 10, 13))
        val intent = AlarmReceiver.intentFor(context, event)
        assertThat(intent.action).isEqualTo(AlarmReceiver.ACTION_NAFL)
        assertThat(intent.getStringExtra(AlarmReceiver.EXTRA_NAFL)).isEqualTo("TAHAJJUD")
    }
}
