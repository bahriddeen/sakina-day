package uz.sakina.alarm.platform

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.VisibleForTesting

/** Plays an alarm's sound in a loop on the alarm stream, and vibrates. Used from the main thread. */
class RingPlayer(private val context: Context) {
    @VisibleForTesting
    var media: MediaPlayer? = null
        private set
    private var left: List<Uri> = emptyList()
    private var gain = 1f
    private var hushed = false
    private var started = false
    private val main = Handler(Looper.getMainLooper())

    val playing: Boolean get() = media != null && started && !hushed

    /** Tries [uris] in order until one plays. With none it only vibrates, whatever [vibrate] says: it must be noticed. */
    fun start(uris: List<Uri>, vibrate: Boolean) {
        stop()
        left = uris
        if (vibrate || uris.isEmpty()) vibrator()?.let(::buzz)
        next()
    }

    private fun next() {
        media?.let { runCatching { it.release() } }
        media = null
        started = false
        val uri = left.firstOrNull() ?: return
        left = left.drop(1)
        val player = MediaPlayer()
        media = player
        try {
            player.setAudioAttributes(AUDIO)
            player.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
            player.setDataSource(context, uri)
            player.isLooping = true
            player.setOnErrorListener { p, _, _ -> if (p === media) main.post { if (p === media) next() }; true }
            player.setOnPreparedListener { p ->
                if (p !== media) return@setOnPreparedListener
                started = true
                p.setVolume(gain, gain)
                if (!hushed) p.start()
            }
            player.prepareAsync()
        } catch (_: Exception) { // any of a dozen kinds: a missing file, no permission, a format the phone can't play
            next()
        }
    }

    fun setGain(value: Float) {
        if (value == gain) return
        gain = value
        if (started) runCatching { media?.setVolume(value, value) }
    }

    /** During a call the sound waits; the vibration goes on. */
    fun hush(on: Boolean) {
        if (on == hushed) return
        hushed = on
        if (started) runCatching { if (on) media?.pause() else media?.start() }
    }

    fun stop() {
        left = emptyList()
        started = false
        media?.let { runCatching { it.stop() }; runCatching { it.release() } }
        media = null
        vibrator()?.cancel()
    }

    private fun buzz(vibrator: Vibrator) {
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 700, 700), 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION") vibrator.vibrate(effect, AUDIO)
        }
    }

    private fun vibrator(): Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
    }

    companion object {
        /** An alarm's sound: it ignores silent mode, and Android 17 lets it play from the background. */
        val AUDIO: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        private const val SOFTEST = 0.08f
        private const val QUIET = 0.2f

        /** How loud the sound is [elapsedMs] into a ring that rises over [riseSec]; a fifth of that during a task ([quiet]). */
        fun gain(elapsedMs: Long, riseSec: Int, quiet: Boolean): Float {
            val t = if (riseSec == 0) 1f else (elapsedMs / (riseSec * 1_000f)).coerceIn(0f, 1f)
            val loud = if (t >= 1f) 1f else SOFTEST + (1f - SOFTEST) * t * t // squared, as ears hear it
            return if (quiet) loud * QUIET else loud
        }
    }
}
