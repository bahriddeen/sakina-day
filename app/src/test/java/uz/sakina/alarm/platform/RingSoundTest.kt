package uz.sakina.alarm.platform

import android.app.Application
import android.app.NotificationManager
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource
import uz.sakina.R
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmAnchor
import uz.sakina.data.settings.AdhanSound

@RunWith(AndroidJUnit4::class)
class RingSoundTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val audio = app.getSystemService(AudioManager::class.java)
    private val notifications = app.getSystemService(NotificationManager::class.java)
    private val dir: File = Files.createTempDirectory("ring").toFile()
    private val file = RingFile(File(dir, "ring.json"))
    private val volume = RingVolume(audio, notifications, file)
    private val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)

    @Before fun setUp() = ShadowMediaPlayer.setMediaInfoProvider { _: DataSource -> ShadowMediaPlayer.MediaInfo(3_000, 0) }

    @After fun tearDown() { dir.deleteRecursively() }

    private fun raw(id: Int) = Uri.parse("android.resource://${app.packageName}/$id")
    private fun uris(key: String, anchor: AlarmAnchor? = null) = AlarmSounds.uris(app, key, anchor)
    private val dawn = raw(R.raw.alarm_dawn)

    // --- Which sound ------------------------------------------------------------------------------------------

    @Test fun tones() {
        assertThat(uris("tone:dawn")).containsExactly(dawn)
        assertThat(uris("tone:bell")).containsExactly(raw(R.raw.alarm_bell), dawn).inOrder()
        assertThat(uris("tone:pulse")).containsExactly(raw(R.raw.alarm_pulse), dawn).inOrder()
    }

    @Test fun theStandardSoundIsOneOfThem() {
        assertThat(uris(Alarm.DEFAULT_SOUND)).containsExactly(dawn)
    }

    @Test fun adhans() {
        assertThat(uris("adhan:ADHAN1").first()).isEqualTo(raw(R.raw.adhan1))
        assertThat(uris("adhan:MISHARI_RASHID").first()).isEqualTo(raw(R.raw.adhan_full_mishari_rashid))
        assertThat(uris("adhan:MISHARI_RASHID", AlarmAnchor.ISHA).first()).isEqualTo(raw(R.raw.adhan_full_mishari_rashid))
        // "Prayer is better than sleep" belongs in the Fajr adhan only.
        assertThat(uris("adhan:MISHARI_RASHID", AlarmAnchor.FAJR).first()).isEqualTo(raw(R.raw.adhan_fajr_mishari_rashid))
        assertThat(AlarmSounds.adhans).containsNoneOf(AdhanSound.VIBRATE, AdhanSound.PHONE)
        assertThat(AlarmSounds.adhans).hasSize(AdhanSound.entries.size - 2)
    }

    @Test fun thePhonesSounds() {
        assertThat(uris("phone:default")).containsExactly(Settings.System.DEFAULT_ALARM_ALERT_URI, dawn).inOrder()
        assertThat(uris("phone:content://media/internal/audio/media/12")).containsExactly(Uri.parse("content://media/internal/audio/media/12"), dawn).inOrder()
    }

    @Test fun noneIsSilent() = assertThat(uris("none")).isEmpty()

    /** A sound from a newer version, a renamed one, or nonsense: it must still ring. */
    @Test fun anythingUnknownIsDawn() {
        for (key in listOf("", "tone:gong", "adhan:SOMEONE", "adhan:VIBRATE", "phone:", "x", "tone")) assertWithMessage(key).that(uris(key)).containsExactly(dawn)
    }

    // --- How loud ---------------------------------------------------------------------------------------------

    @Test fun theSoundRisesOverItsTime() {
        assertThat(RingPlayer.gain(0, 30, quiet = false)).isWithin(0.001f).of(0.08f)
        assertThat(RingPlayer.gain(15_000, 30, quiet = false)).isIn(com.google.common.collect.Range.open(0.1f, 0.6f))
        assertThat(RingPlayer.gain(30_000, 30, quiet = false)).isEqualTo(1f)
        assertThat(RingPlayer.gain(90_000, 30, quiet = false)).isEqualTo(1f)
        assertThat(RingPlayer.gain(0, 0, quiet = false)).isEqualTo(1f)
        val steps = (0..300).map { RingPlayer.gain(it * 1_000L, 300, quiet = false) }
        assertThat(steps).isInOrder()
    }

    @Test fun duringATaskItIsAFifth() {
        assertThat(RingPlayer.gain(90_000, 30, quiet = true)).isWithin(0.001f).of(0.2f)
        assertThat(RingPlayer.gain(0, 30, quiet = true)).isLessThan(0.08f)
    }

    @Test fun quietLastsTwentySecondsWithoutProgress() {
        val p = RingProgress()
        assertThat(p.quiet(1_000)).isFalse()
        p.opened(1_000)
        assertThat(p.quiet(20_999)).isTrue()
        assertThat(p.quiet(21_000)).isFalse()
        p.made(30_000)
        assertThat(p.quiet(49_999)).isTrue()
        p.closed()
        assertThat(p.quiet(30_001)).isFalse()
        p.made(60_000) // late news from a page that has gone
        assertThat(p.quiet(60_001)).isFalse()
        p.opened(75_000)
        assertThat(p.quiet(75_001)).isFalse() // its last progress was at 30 s
    }

    /** Opening the page again and again must not keep it quiet for ever. */
    @Test fun reopeningThePageIsNotProgress() {
        val p = RingProgress()
        p.opened(0)
        p.closed()
        p.opened(15_000)
        assertThat(p.quiet(19_000)).isTrue()
        assertThat(p.quiet(20_000)).isFalse()
        p.reset()
        p.opened(50_000)
        assertThat(p.quiet(60_000)).isTrue()
    }

    // --- The phone's alarm volume -----------------------------------------------------------------------------

    private fun phone() = audio.getStreamVolume(AudioManager.STREAM_ALARM)
    private fun set(v: Int) = audio.setStreamVolume(AudioManager.STREAM_ALARM, v, 0)
    private fun test(block: suspend () -> Unit): Unit = runBlocking { block() }

    @Test fun theLevelIsTheAlarmsAndComesBackAfterwards() = test {
        set(2)
        volume.hold(level = 100, hard = false)
        assertThat(phone()).isEqualTo(max)
        assertThat(file.data.value.savedVolume).isEqualTo(2)
        volume.restore()
        assertThat(phone()).isEqualTo(2)
        assertThat(file.data.value.savedVolume).isNull()
    }

    @Test fun aLowLevelIsNeverSilent() = test {
        shadowOf(audio).setStreamMaxVolume(4) // a tenth of four rounds to nothing
        volume.hold(level = 10, hard = false)
        assertThat(phone()).isEqualTo(1)
    }

    /** The process may die and come back while ringing: what was saved first is what the phone had. */
    @Test fun theSavedVolumeIsNotReplacedByTheRingingOne() = test {
        set(2)
        volume.hold(100, hard = true)
        RingVolume(audio, notifications, file).hold(100, hard = true)
        assertThat(file.data.value.savedVolume).isEqualTo(2)
    }

    @Test fun onAHardAlarmTurningItDownDoesNotHelp() = test {
        volume.hold(80, hard = true)
        val level = phone()
        set(1)
        volume.hold(80, hard = true)
        assertThat(phone()).isEqualTo(level)
    }

    @Test fun onAnOrdinaryAlarmItDoes() = test {
        volume.hold(80, hard = false)
        set(1)
        volume.hold(80, hard = false)
        assertThat(phone()).isEqualTo(1)
    }

    @Test fun turningItUpIsAlwaysFine() = test {
        volume.hold(50, hard = true)
        set(max)
        volume.hold(50, hard = true)
        assertThat(phone()).isEqualTo(max)
    }

    /** Total silence reports the alarm volume as 0. Saving that would leave the phone with a muted alarm clock. */
    @Test fun underTotalSilenceTheVolumeIsNotTouched() = test {
        set(3)
        shadowOf(notifications).setNotificationPolicyAccessGranted(true)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
        volume.hold(100, hard = true)
        assertThat(phone()).isEqualTo(3)
        assertThat(file.data.value.savedVolume).isNull()
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        volume.hold(100, hard = true)
        assertThat(phone()).isEqualTo(max)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
        volume.restore()
        assertThat(file.data.value.savedVolume).isEqualTo(3) // kept for later
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        volume.restore()
        assertThat(phone()).isEqualTo(3)
    }

    @Test fun nothingSavedNothingRestored() = test {
        set(4)
        volume.restore()
        assertThat(phone()).isEqualTo(4)
    }

    // --- Playing ----------------------------------------------------------------------------------------------

    private fun idle() = shadowOf(android.os.Looper.getMainLooper()).idle()
    private val player = RingPlayer(app)

    @Test fun itLoopsOnTheAlarmStream() {
        player.start(uris("tone:bell"), vibrate = true)
        idle()
        assertThat(player.playing).isTrue()
        val p = player.media!!
        assertThat(p.isLooping).isTrue()
        assertThat(shadowOf(p).sourceUri).isEqualTo(raw(R.raw.alarm_bell))
        player.stop()
        assertThat(player.playing).isFalse()
    }

    @Test fun aSoundThatCannotBeOpenedFallsBackToDawn() {
        ShadowMediaPlayer.addException(DataSource.toDataSource(app, Uri.parse("content://gone/1")), java.io.IOException("gone"))
        player.start(uris("phone:content://gone/1"), vibrate = false)
        idle()
        assertThat(player.playing).isTrue()
        assertThat(shadowOf(player.media!!).sourceUri).isEqualTo(dawn)
    }

    /** The file opens and then fails (a deleted ringtone, a card pulled out). */
    @Test fun aSoundThatBreaksWhilePlayingFallsBackToDawn() {
        player.start(uris("tone:bell"), vibrate = false)
        idle()
        shadowOf(player.media!!).invokeErrorListener(android.media.MediaPlayer.MEDIA_ERROR_UNKNOWN, 0)
        idle()
        assertThat(player.playing).isTrue()
        assertThat(shadowOf(player.media!!).sourceUri).isEqualTo(dawn)
    }

    @Test fun duringACallTheSoundWaits() {
        player.start(uris("tone:dawn"), vibrate = true)
        idle()
        player.hush(true)
        assertThat(player.playing).isFalse()
        player.hush(false)
        assertThat(player.playing).isTrue()
    }

    @Test fun withNoSoundItOnlyVibrates() {
        player.start(uris("none"), vibrate = false)
        idle()
        assertThat(player.playing).isFalse()
        // "None" with vibration off would be an alarm nobody could notice.
        assertThat(shadowOf(app.getSystemService(android.os.VibratorManager::class.java).defaultVibrator).isVibrating).isTrue()
        player.stop()
        assertThat(shadowOf(app.getSystemService(android.os.VibratorManager::class.java).defaultVibrator).isVibrating).isFalse()
    }
}
