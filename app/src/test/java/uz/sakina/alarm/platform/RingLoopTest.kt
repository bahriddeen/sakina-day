package uz.sakina.alarm.platform

import android.app.Application
import android.app.NotificationManager
import android.media.AudioManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import java.io.File
import java.nio.file.Files
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.shadows.util.DataSource
import uz.sakina.R
import uz.sakina.alarm.Alarm
import uz.sakina.alarm.AlarmTask
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.RingEngine
import uz.sakina.alarm.RingSession

/** What the service does twice a second while an alarm is in front. */
@RunWith(AndroidJUnit4::class)
class RingLoopTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val audio = app.getSystemService(AudioManager::class.java)
    private val dir: File = Files.createTempDirectory("ring").toFile()
    private val file = RingFile(File(dir, "ring.json"))
    private val progress = RingProgress()
    private val player = RingPlayer(app)
    private var uptime = 1_000_000L
    private var now: Instant = Instant.parse("2026-10-14T00:00:00Z")
    private val clock = object : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("UTC")
        override fun withZone(zone: ZoneId?) = this
        override fun instant(): Instant = now
    }
    private val shown = mutableListOf<RingSession>()
    private var hushes = 0
    private var wakes = 0
    private var alives = 0
    private val awake = RingAwake(app)
    private val loop = RingLoop(
        app, file, progress, clock, player, RingVolume(audio, app.getSystemService(NotificationManager::class.java), file), audio, awake,
        uptime = { uptime }, show = { shown += it }, hushAdhan = { hushes++ }, wake = { wakes++ }, alive = { alives++ },
    )

    @Before fun setUp() {
        ShadowMediaPlayer.setMediaInfoProvider { _: DataSource -> ShadowMediaPlayer.MediaInfo(3_000, 0) }
        audio.setStreamVolume(AudioManager.STREAM_ALARM, 2, 0)
    }

    @After fun tearDown() { player.stop(); dir.deleteRecursively() }

    private val ordinary = Alarm(id = 1, time = AlarmTime.Fixed(300), sound = "tone:bell", volume = 100, riseSec = 0)
    private val hard = ordinary.copy(id = 2, hard = true, tasks = listOf(AlarmTask.Shake()))
    private val max get() = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
    private fun phone() = audio.getStreamVolume(AudioManager.STREAM_ALARM)
    private fun gain() = shadowOf(player.media!!).leftVolume

    private fun ring(a: Alarm) = runBlocking { file.update { it.copy(state = RingEngine.fire(it.state, a, emptyMap(), now, now)) }; Unit }
    private fun change(step: (uz.sakina.alarm.RingState) -> uz.sakina.alarm.RingState) = runBlocking { file.update { it.copy(state = step(it.state)) }; Unit }
    private fun step(ms: Long = 500): Boolean = runBlocking {
        uptime += ms
        now = now.plusMillis(ms)
        loop.step().also { shadowOf(android.os.Looper.getMainLooper()).idle() }
    }

    @Test fun itPlaysTheAlarmsSoundAtItsVolume() {
        ring(ordinary)
        assertThat(step()).isTrue()
        step()
        assertThat(player.playing).isTrue()
        assertThat(shadowOf(player.media!!).sourceUri.toString()).endsWith("/${R.raw.alarm_bell}")
        assertThat(phone()).isEqualTo(max)
        assertThat(shown.single().alarm.id).isEqualTo(1)
        assertThat(hushes).isEqualTo(1)
    }

    @Test fun whenItIsOverEverythingIsPutBack() {
        ring(ordinary)
        step(); step()
        change { RingEngine.stop(it, 1, now) }
        assertThat(step()).isFalse()
        assertThat(player.playing).isFalse()
        assertThat(phone()).isEqualTo(2)
        assertThat(file.data.value.savedVolume).isNull()
    }

    /** The player keeps the phone awake only while it plays: not before the sound is ready, nor while a call holds it back. */
    @Test fun thePhoneStaysAwakeFromTheFirstMomentToTheLast() {
        ring(ordinary.copy(vibrate = false))
        step()
        assertThat(awake.held).isTrue()
        audio.mode = AudioManager.MODE_IN_CALL
        step()
        assertThat(player.playing).isFalse()
        assertThat(awake.held).isTrue()
        audio.mode = AudioManager.MODE_NORMAL
        change { RingEngine.stop(it, 1, now) }
        step()
        assertThat(awake.held).isFalse()
    }

    /** It is held for a little while at a time, so a service that dies can't keep the phone awake until the morning. */
    @Test fun itIsHeldAgainAndAgainWhileItRings() {
        ring(ordinary.copy(vibrate = false))
        step()
        repeat(10) {
            ShadowSystemClock.advanceBy(Duration.ofSeconds(60))
            step(60_000)
            assertThat(awake.held).isTrue()
        }
        ShadowSystemClock.advanceBy(Duration.ofSeconds(121))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertThat(awake.held).isFalse()
    }

    @Test fun itRises() {
        ring(ordinary.copy(riseSec = 30))
        step(); step()
        val early = gain()
        step(10_000)
        val later = gain()
        step(30_000)
        assertThat(early).isLessThan(0.1f)
        assertThat(later).isGreaterThan(early)
        assertThat(gain()).isEqualTo(1f)
    }

    @Test fun duringATaskItIsQuietAndThenLoudAgain() {
        ring(hard)
        step(); step()
        progress.opened(uptime)
        step()
        assertThat(gain()).isWithin(0.001f).of(0.2f)
        step(25_000)
        assertThat(gain()).isEqualTo(1f)
        progress.made(uptime)
        step()
        assertThat(gain()).isWithin(0.001f).of(0.2f)
    }

    /** The level is held on a hard alarm, not on an ordinary one. */
    @Test fun turningTheVolumeDown() {
        ring(hard)
        step(); step()
        audio.setStreamVolume(AudioManager.STREAM_ALARM, 1, 0)
        step()
        assertThat(phone()).isEqualTo(max)
        change { RingEngine.endTest(it, 2, now) }
        change { uz.sakina.alarm.RingState() }
        step()
        ring(ordinary)
        step(); step()
        audio.setStreamVolume(AudioManager.STREAM_ALARM, 1, 0)
        step()
        assertThat(phone()).isEqualTo(1)
    }

    @Test fun theNextAlarmInLineHasItsOwnSoundAndLevel() {
        ring(ordinary)
        ring(hard.copy(id = 3, sound = "tone:pulse", volume = 10))
        step(); step()
        change { RingEngine.stop(it, 1, now) }
        step(); step()
        assertThat(shadowOf(player.media!!).sourceUri.toString()).endsWith("/${R.raw.alarm_pulse}")
        assertThat(phone()).isEqualTo(1)
        assertThat(shown.map { it.alarm.id }).containsExactly(1L, 3L).inOrder()
        assertThat(file.data.value.savedVolume).isEqualTo(2)
    }

    /** Opening the page at a new ring starts its twenty quiet seconds again. */
    @Test fun aNewRingForgetsTheProgressOfTheLast() {
        ring(hard)
        step(); step()
        progress.opened(uptime)
        change { RingEngine.snooze(it, 2, now) }
        assertThat(step()).isFalse()
        now = now.plus(Duration.ofMinutes(9))
        uptime += 540_000
        change { RingEngine.tick(it, now).state }
        step(); step()
        assertThat(gain()).isEqualTo(1f)
        progress.opened(uptime)
        step()
        assertThat(gain()).isWithin(0.001f).of(0.2f)
    }

    @Test fun areYouUpIsASoftChimeThatDoesNotVibrateOrTouchTheVolume() {
        ring(hard)
        change { RingEngine.finishTask(it, 2, now) }
        now = now.plus(Duration.ofMinutes(5))
        change { RingEngine.tick(it, now).state }
        step(); step()
        assertThat(player.playing).isTrue()
        assertThat(gain()).isWithin(0.001f).of(0.25f)
        assertThat(phone()).isEqualTo(2)
        assertThat(shadowOf(app.getSystemService(android.os.VibratorManager::class.java).defaultVibrator).isVibrating).isFalse()
    }

    @Test fun whenTheTimeIsUpItSaysSoOnce() {
        ring(ordinary)
        step()
        assertThat(wakes).isEqualTo(0)
        step(Duration.ofMinutes(15).toMillis())
        step()
        step()
        assertThat(wakes).isEqualTo(1)
    }

    /** So a clock that is moved can be told from time that passed, and a restart knows when the ringing stopped. */
    @Test fun itSaysItIsAliveEveryHalfMinute() {
        ring(ordinary)
        repeat(10) { step() }
        assertThat(alives).isEqualTo(0)
        repeat(4) { step(15_000) }
        assertThat(alives).isEqualTo(2)
    }

    // --- Calls ------------------------------------------------------------------------------------------------

    private fun inMode(mode: Int) { audio.mode = mode }

    @Test fun duringAPhoneCallItWaits() {
        ring(ordinary)
        step(); step()
        inMode(AudioManager.MODE_IN_CALL)
        step()
        assertThat(player.playing).isFalse()
        step(Duration.ofMinutes(10).toMillis())
        assertThat(player.playing).isFalse()
        inMode(AudioManager.MODE_NORMAL)
        step()
        assertThat(player.playing).isTrue()
    }

    @Test fun whileTheIncomingCallRingsToo() {
        ring(ordinary)
        step(); step()
        inMode(AudioManager.MODE_RINGTONE)
        step()
        assertThat(player.playing).isFalse()
    }

    /** Some apps leave the phone in their call mode for hours. It must not keep an alarm silent until morning. */
    @Test fun anAppLeftInCallModeSilencesItForThreeMinutesAtMost() {
        inMode(AudioManager.MODE_IN_COMMUNICATION)
        ring(ordinary)
        step(); step()
        assertThat(player.playing).isFalse()
        assertThat(phone()).isEqualTo(2) // and its volume waits with it
        step(170_000)
        assertThat(player.playing).isFalse()
        step(20_000)
        assertThat(player.playing).isTrue()
        assertThat(phone()).isEqualTo(max)
    }
}
