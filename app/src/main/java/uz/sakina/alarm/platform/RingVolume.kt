package uz.sakina.alarm.platform

import android.app.NotificationManager
import android.media.AudioManager
import kotlin.math.roundToInt

/**
 * The phone's alarm volume: raised to the alarm's level while it rings and put back afterwards. What the phone had is
 * kept in [RingFile], so a process that dies while ringing doesn't leave it loud. Under total silence Android reports
 * the volume as 0, so it is neither read nor set then.
 */
class RingVolume(private val audio: AudioManager, private val notifications: NotificationManager, private val file: RingFile) {
    private val silenced get() = notifications.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_NONE

    private var raised = false

    /** Sets [level] (percent) once, and on a [hard] alarm again whenever it has been turned down. */
    suspend fun hold(level: Int, hard: Boolean) {
        if (silenced) return
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val target = (max * level / 100f).roundToInt().coerceIn(1, max)
        val now = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        if (file.data.value.savedVolume == null) file.update { it.copy(savedVolume = now) }
        if (!raised || (hard && now < target)) {
            raised = true
            runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, target, 0) }
        }
    }

    /** For the next alarm in line, which has a level of its own. */
    fun next() { raised = false }

    suspend fun restore() {
        val saved = file.data.value.savedVolume ?: return
        raised = false
        if (silenced) return // later: it would be put back to the wrong level
        runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, saved, 0) }
        file.update { it.copy(savedVolume = null) }
    }
}
