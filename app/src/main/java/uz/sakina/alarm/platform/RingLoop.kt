package uz.sakina.alarm.platform

import android.content.Context
import android.media.AudioManager
import java.time.Clock
import java.time.Instant
import uz.sakina.alarm.AlarmTime
import uz.sakina.alarm.RingPhase
import uz.sakina.alarm.RingSession

/**
 * What [RingService] does twice a second: looks at the alarm in front and makes the sound, the vibration and the volume
 * match it. It holds no rules about alarms, so the service can be killed and started again at any moment.
 */
class RingLoop(
    private val context: Context,
    private val file: RingFile,
    private val progress: RingProgress,
    private val clock: Clock,
    private val player: RingPlayer,
    private val volume: RingVolume,
    private val audio: AudioManager,
    private val awake: RingAwake,
    private val uptime: () -> Long,
    private val show: (RingSession) -> Unit,
    private val hushAdhan: () -> Unit,
    private val wake: suspend () -> Unit,
    private val alive: suspend () -> Unit,
) {
    /** The ring being played: which alarm, which phase, since when. */
    private data class Ring(val alarmId: Long, val phase: RingPhase, val since: Instant)

    private var ring: Ring? = null
    private var startedAt = 0L
    private var woken: Instant? = null
    private var aliveAt = 0L

    /** False once nothing is in front: everything is stopped and put back. */
    suspend fun step(): Boolean {
        val s = file.data.value.state.front
        if (s == null) {
            player.stop()
            // While still in the foreground: Android 17 ignores a volume change from an app in the background.
            volume.restore()
            ring = null
            awake.release()
            return false
        }
        val now = uptime()
        val current = Ring(s.alarm.id, s.phase, s.since)
        if (current != ring) begin(s, current, now)
        val call = inCall(now - startedAt)
        player.hush(call)
        if (s.phase == RingPhase.CHECKING) {
            player.setGain(CHECK_GAIN)
        } else {
            player.setGain(RingPlayer.gain(now - startedAt, s.alarm.riseSec, progress.quiet(now)))
            if (!call) volume.hold(s.alarm.volume, s.alarm.isHard)
        }
        if (now - aliveAt >= ALIVE_MS) {
            aliveAt = now
            awake.hold()
            alive()
        }
        // The alarm clock does this too; here it is on the second.
        val until = s.until
        if (until != null && until != woken && !clock.instant().isBefore(until)) {
            woken = until
            wake()
        }
        return true
    }

    private fun begin(s: RingSession, current: Ring, now: Long) {
        ring = current
        startedAt = now
        aliveAt = now
        awake.hold()
        progress.reset()
        volume.next()
        show(s)
        hushAdhan()
        if (s.phase == RingPhase.CHECKING) {
            player.setGain(CHECK_GAIN)
            player.start(AlarmSounds.uris(context, AlarmSounds.tones.first(), null), vibrate = false)
        } else {
            player.setGain(RingPlayer.gain(0, s.alarm.riseSec, quiet = false))
            player.start(AlarmSounds.uris(context, s.alarm.sound, (s.alarm.time as? AlarmTime.AtPrayer)?.anchor), s.alarm.vibrate)
        }
    }

    /**
     * A phone call, ringing or talking, keeps the sound back however long it lasts. An app's call only for three
     * minutes: some leave the phone in that mode for hours, and that must not keep an alarm silent until morning.
     */
    private fun inCall(rungMs: Long): Boolean = when (audio.mode) {
        AudioManager.MODE_IN_CALL, AudioManager.MODE_RINGTONE -> true
        AudioManager.MODE_IN_COMMUNICATION -> rungMs < APP_CALL_MS
        else -> false
    }

    private companion object {
        const val CHECK_GAIN = 0.25f
        const val ALIVE_MS = 30_000L
        const val APP_CALL_MS = 180_000L
    }
}
