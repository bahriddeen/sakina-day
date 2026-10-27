package uz.sakina.sound

import android.content.Context
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import uz.sakina.data.settings.AdhanSound
import uz.sakina.notify.Channels
import uz.sakina.prayer.Prayer

/**
 * Plays a prayer reminder's sound so it can be heard before it is picked: the adhan, the phone's notification
 * sound, or the vibration. One at a time, through the same channel settings as the reminder (so at the notification
 * volume, and silent when that is off); [stop] ends it, and so does picking another.
 */
class SoundPreview(private val context: Context) {
    /** The sound playing now, if any. */
    var playing by mutableStateOf<AdhanSound?>(null)
        private set

    private var player: MediaPlayer? = null
    private val main = Handler(Looper.getMainLooper())

    /** [prayer]: whose sheet it is, so Fajr's plays a reciter's Fajr version. */
    fun toggle(sound: AdhanSound, prayer: Prayer) = if (playing == sound) stop() else play(sound, prayer)

    fun play(sound: AdhanSound, prayer: Prayer) {
        stop()
        playing = sound
        if (sound == AdhanSound.VIBRATE) {
            vibrate()
            main.postDelayed({ if (playing == AdhanSound.VIBRATE) playing = null }, VIBRATION.sum())
            return
        }
        val uri = Channels.soundUri(context, sound, prayer) ?: return stop()
        player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(Channels.prayerAudio)
                setDataSource(context, uri)
                setOnPreparedListener { it.start(); watch() }
                setOnCompletionListener { stop() }
                setOnErrorListener { _, _, _ -> stop(); true }
                prepareAsync()
            }
        }.getOrElse { stop(); null }
    }

    /**
     * Resets once the sound has ended. The completion callback alone isn't enough: for the phone's default sound
     * (a settings link MediaPlayer resolves itself) it may never come, which left the button showing Stop.
     */
    private fun watch() {
        main.postDelayed({
            val p = player ?: return@postDelayed
            if (runCatching { p.isPlaying }.getOrDefault(false)) watch() else stop()
        }, 500)
    }

    fun stop() {
        main.removeCallbacksAndMessages(null)
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        playing = null
    }

    private fun vibrate() {
        val vibrator = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
        }
        vibrator?.vibrate(VibrationEffect.createWaveform(VIBRATION, -1))
    }

    private companion object {
        /** The vibrate-only reminder's pattern (see Channels). */
        val VIBRATION = longArrayOf(0, 400, 200, 400)
    }
}
